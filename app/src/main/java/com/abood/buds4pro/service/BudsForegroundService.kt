package com.abood.buds4pro.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.R
import com.abood.buds4pro.telemetry.BudsTelemetryState
import com.abood.buds4pro.ui.MainActivity
import com.abood.buds4pro.widget.BudsControlWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight zero-RFCOMM Companion ForegroundService.
 * Runs peacefully alongside Samsung's official Buds4 Pro plugin, feeding live SMEP telemetry
 * into BatteryUsageTracker, WearAudioRouter, SmartBatteryAlerts, AntiLossMonitor,
 * SmartVoiceCommandEngine, and the One UI 7 Home Widget.
 */
class BudsForegroundService : Service() {
    companion object {
        private const val TAG = "BudsCompanionSvc"
        private const val NOTIF_ID = 4102
        const val ACTION_START = "com.abood.buds4pro.action.COMPANION_START"
        const val ACTION_TOGGLE_ROUTE = "com.abood.buds4pro.action.TOGGLE_ROUTE"
        const val EXTRA_FROM_FOREGROUND_UI = "from_fg_ui"

        fun start(context: Context, fromForegroundUi: Boolean = false) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "BLUETOOTH_CONNECT missing; deferring companion service start")
                return
            }
            val intent = Intent(context, BudsForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_FROM_FOREGROUND_UI, fromForegroundUi)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService rejected: ${e.message}")
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startedForeground = false

    override fun onCreate() {
        super.onCreate()
        val app = BudsApplication.instance

        // Observe live SMEP telemetry changes -> drive all companion features cleanly
        scope.launch {
            app.smepMonitor.state
                .map { s ->
                    listOf(
                        s.isConnected,
                        s.batteryLeft,
                        s.batteryRight,
                        s.batteryCase,
                        s.wearLeft,
                        s.wearRight,
                        s.noiseMode,
                        s.currentRoute
                    )
                }
                .distinctUntilChanged()
                .collect {
                    val state = app.smepMonitor.state.value
                    updateNotification(state)
                    app.audioRouter.onTelemetryUpdated(state)
                    app.batteryAlerts.onTelemetryUpdated(state)
                    app.antiLossMonitor.onTelemetryUpdated(state)
                    app.voiceEngine.updateEligibility(state, isInPhoneCall())
                    BudsControlWidgetProvider.requestUpdate(this@BudsForegroundService)
                }
        }

        // Observe audio playback state for accurate per-app battery attribution
        scope.launch(Dispatchers.Default) {
            val am = getSystemService(AudioManager::class.java)
            while (isActive) {
                val playing = runCatching { am?.isMusicActive == true }.getOrDefault(false)
                app.smepMonitor.isAudioPlayingOnBuds = playing && app.smepMonitor.state.value.isConnected
                delay(3000L)
            }
        }

        // Sync WearAudioRouter active route back into telemetry state
        scope.launch {
            app.audioRouter.activeRoute.collect { route ->
                app.smepMonitor.updateCurrentRoute(route)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fromFgUi = intent?.getBooleanExtra(EXTRA_FROM_FOREGROUND_UI, false) ?: false
        if (!ensureForeground(fromFgUi)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val app = BudsApplication.instance
        app.smepMonitor.start()

        if (intent?.action == ACTION_TOGGLE_ROUTE) {
            val next = app.audioRouter.toggleManualRoute()
            app.smepMonitor.updateCurrentRoute(next)
            BudsControlWidgetProvider.requestUpdate(this)
        }
        return START_STICKY
    }

    private fun ensureForeground(allowMicrophoneType: Boolean): Boolean {
        if (startedForeground && !allowMicrophoneType) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val notif = buildNotification(BudsApplication.instance.smepMonitor.state.value)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val fgType = if (allowMicrophoneType && hasMic && BudsApplication.instance.preferences.settings.value.smartInEarVoiceEnabled) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                }
                startForeground(NOTIF_ID, notif, fgType)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            startedForeground = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed: ${e.message}")
            false
        }
    }

    private fun updateNotification(state: BudsTelemetryState) {
        if (!startedForeground) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIF_ID, buildNotification(state))
    }

    private fun buildNotification(state: BudsTelemetryState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val subtitle = if (state.isConnected) {
            val l = if (state.batteryLeft >= 0) "L ${state.batteryLeft}%" else "L --"
            val r = if (state.batteryRight >= 0) "R ${state.batteryRight}%" else "R --"
            val c = if (state.batteryCase >= 0) " • Case ${state.batteryCase}%" else ""
            val wear = if (state.isAnyInEar) " • In ear" else if (state.hasValidWearState) " • Out of ear" else ""
            "$l  $r$c$wear"
        } else {
            "Waiting for Galaxy Buds4 Pro..."
        }

        return NotificationCompat.Builder(this, BudsApplication.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_tile_buds4)
            .setContentTitle("${state.deviceName} Companion")
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun isInPhoneCall(): Boolean {
        val tm = getSystemService(TelephonyManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return runCatching { tm.callState != TelephonyManager.CALL_STATE_IDLE }.getOrDefault(false)
    }

    override fun onDestroy() {
        BudsApplication.instance.voiceEngine.stop()
        BudsApplication.instance.smepMonitor.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
