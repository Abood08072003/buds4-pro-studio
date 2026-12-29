package com.abood.buds4pro.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.GestureSlot
import com.abood.buds4pro.data.WearAudioRoutePolicy
import com.abood.buds4pro.protocol.BudsEvent
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.ui.MainActivity
import com.abood.buds4pro.ui.screens.PopupOverlayActivity
import com.abood.buds4pro.widget.BudsControlWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Persistent foreground service coordinating:
 * 1. Direct Buds4 Pro RFCOMM link & auto-reconnect
 * 2. Hardware Head Gestures (0xE7) & Custom Pinch & Hold (0x93) dispatch
 * 3. Zero-ducking Smart In-Ear Custom Voice Commands
 * 4. Auto Wear-Based Audio Routing (Earbuds when worn <-> Phone Speaker when removed)
 * 5. Low-power hardware-filtered Samsung BLE (0x0075) Case-Open & Connect Pop-up
 * 6. Live Quick Settings Tile & Home Screen Widget updates
 */
class BudsForegroundService : Service() {
    companion object {
        private const val TAG = "BudsForegroundService"
        private const val NOTIF_ID = 4001
        private const val SAMSUNG_MANUFACTURER_ID = 0x0075
        private const val POPUP_COOLDOWN_MS = 18_000L

        const val ACTION_CONNECT = "com.abood.buds4pro.ACTION_CONNECT"
        const val ACTION_DISCONNECT = "com.abood.buds4pro.ACTION_DISCONNECT"
        const val EXTRA_MAC = "extra_mac"
        const val EXTRA_SHOW_POPUP = "extra_show_popup"

        fun startAndConnect(context: Context, mac: String? = null, showPopup: Boolean = false) {
            val intent = Intent(context, BudsForegroundService::class.java).apply {
                action = ACTION_CONNECT
                if (!mac.isNullOrBlank()) putExtra(EXTRA_MAC, mac)
                putExtra(EXTRA_SHOW_POPUP, showPopup)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastPopupMs = 0L
    private var lastRouteTarget: AudioRouteTarget = AudioRouteTarget.NO_CHANGE
    private var bleScanning = false

    private val bleScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val prefs = BudsApplication.instance.preferences.settings.value
            if (!prefs.popupOverlayEnabled || !prefs.bleCaseOpenScanEnabled) return
            val mfg = result.scanRecord?.getManufacturerSpecificData(SAMSUNG_MANUFACTURER_ID) ?: return
            // Samsung Buds advertisement beacons carry type byte 0x01 / 0x02 with battery/lid state
            if (mfg.size >= 6) {
                val now = System.currentTimeMillis()
                if (now - lastPopupMs >= POPUP_COOLDOWN_MS) {
                    val deviceName = try { result.device?.name.orEmpty() } catch (_: SecurityException) { "" }
                    if (deviceName.contains("Buds4", ignoreCase = true) ||
                        result.device?.address.equals(prefs.lastPairedMac, ignoreCase = true)
                    ) {
                        lastPopupMs = now
                        triggerPopupOverlay()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        observeBudsStreams()
        startLowPowerBleWatcherIfEnabled()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                BudsApplication.instance.rfcomm.disconnect()
                BudsApplication.instance.voiceEngine.stop()
            }
            else -> {
                val mac = intent?.getStringExtra(EXTRA_MAC)
                val showPopup = intent?.getBooleanExtra(EXTRA_SHOW_POPUP, false) ?: false
                connectToBestPairedBuds(mac)
                if (showPopup && BudsApplication.instance.preferences.settings.value.popupOverlayEnabled) {
                    val now = System.currentTimeMillis()
                    if (now - lastPopupMs >= POPUP_COOLDOWN_MS) {
                        lastPopupMs = now
                        triggerPopupOverlay()
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val st = BudsApplication.instance.rfcomm.state.value
        val hasMicPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val wantsMic = BudsApplication.instance.preferences.settings.value.smartInEarVoiceEnabled && hasMicPerm

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val subtitle = if (st.isConnected && st.batteryLeft >= 0) {
            "L ${st.batteryLeft}% • R ${st.batteryRight}% • ${st.noiseControlMode.name}"
        } else if (st.isConnected) {
            "Connected • ${st.noiseControlMode.name}"
        } else {
            "Ready for Galaxy Buds4 Pro"
        }

        val notif: Notification = NotificationCompat.Builder(this, BudsApplication.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_tile_buds4)
            .setContentTitle(st.deviceName)
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val type = if (wantsMic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                }
                startForeground(NOTIF_ID, notif, type)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Foreground service type fallback: ${e.message}")
            runCatching { startForeground(NOTIF_ID, notif) }
        }
    }

    private fun observeBudsStreams() {
        val app = BudsApplication.instance

        // Observe live RFCOMM state -> wear-based audio routing + smart voice + tile/widget sync
        scope.launch {
            app.rfcomm.state.collectLatest { st ->
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val inCall = audioManager?.mode == AudioManager.MODE_IN_CALL ||
                    audioManager?.mode == AudioManager.MODE_IN_COMMUNICATION ||
                    audioManager?.mode == AudioManager.MODE_RINGTONE

                // 1. Smart In-Ear Zero-Ducking Voice Engine
                app.voiceEngine.updateEligibility(st, inCall)

                // 2. Auto Wear-Based Audio Routing (Earbuds when worn <-> Phone Speaker when removed)
                val settings = app.preferences.settings.value
                val target = WearAudioRoutePolicy.decide(
                    autoRouteEnabled = settings.autoRouteAudioByWear,
                    leftInEar = st.wearLeft.wireValue == 1,
                    rightInEar = st.wearRight.wireValue == 1,
                    isConnected = st.isConnected
                )
                if (target != AudioRouteTarget.NO_CHANGE && target != lastRouteTarget) {
                    lastRouteTarget = target
                    OfficialAppCoexistence.applyWearAudioRoute(this@BudsForegroundService, target, st.macAddress)
                }

                // 3. Refresh notification, QS Tile & Home Widget
                startAsForeground()
                BudsControlWidgetProvider.requestUpdate(this@BudsForegroundService)
                BudsQuickSettingsTile.requestTileRefresh(this@BudsForegroundService)
            }
        }

        // Observe hardware RFCOMM events (Head Gestures 0xE7 & Custom Pinch & Hold 0x93)
        scope.launch {
            app.rfcomm.events.collect { event ->
                when (event) {
                    is BudsEvent.HeadGesture -> app.headGestureHandler.onHeadGesture(event.positive)
                    is BudsEvent.TouchAndHoldCustom -> {
                        val slot = if (event.side == 0 || event.side == 1) {
                            GestureSlot.PINCH_HOLD_LEFT
                        } else {
                            GestureSlot.PINCH_HOLD_RIGHT
                        }
                        val action = app.preferences.getActionForSlot(slot)
                        if (action !is BudsAction.Default) {
                            app.actionExecutor.execute(action)
                        }
                    }
                    BudsEvent.ExtendedStatusNeedsAck -> Unit
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToBestPairedBuds(explicitMac: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val adapter: BluetoothAdapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter ?: return
        val bonded = try { adapter.bondedDevices } catch (_: SecurityException) { emptySet() }

        val target: BluetoothDevice? = when {
            !explicitMac.isNullOrBlank() -> bonded.firstOrNull { it.address.equals(explicitMac, ignoreCase = true) }
            else -> bonded.firstOrNull { it.name?.contains("Buds4", ignoreCase = true) == true }
                ?: bonded.firstOrNull { it.name?.contains("Buds", ignoreCase = true) == true }
                ?: bonded.firstOrNull { it.address.equals(BudsApplication.instance.preferences.settings.value.lastPairedMac, ignoreCase = true) }
        }

        if (target != null) {
            val name = try { target.name ?: "Galaxy Buds4 Pro" } catch (_: SecurityException) { "Galaxy Buds4 Pro" }
            BudsApplication.instance.preferences.saveLastDevice(target.address, name)
            BudsApplication.instance.rfcomm.connect(target)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLowPowerBleWatcherIfEnabled() {
        val prefs = BudsApplication.instance.preferences.settings.value
        if (!prefs.bleCaseOpenScanEnabled || !prefs.popupOverlayEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val scanner = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.bluetoothLeScanner ?: return
            val filter = ScanFilter.Builder()
                .setManufacturerData(SAMSUNG_MANUFACTURER_ID, byteArrayOf())
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
                .build()
            scanner.startScan(listOf(filter), settings, bleScanCallback)
            bleScanning = true
        } catch (e: Exception) {
            Log.w(TAG, "BLE case-open scan unavailable: ${e.message}")
        }
    }

    private fun triggerPopupOverlay() {
        if (!Settings.canDrawOverlays(this)) return
        try {
            val intent = Intent(this, PopupOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Popup overlay launch skipped: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        if (bleScanning) {
            runCatching {
                (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
                    ?.adapter?.bluetoothLeScanner?.stopScan(bleScanCallback)
            }
        }
        BudsApplication.instance.voiceEngine.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
