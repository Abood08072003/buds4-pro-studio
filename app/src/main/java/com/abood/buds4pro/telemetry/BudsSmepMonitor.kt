package com.abood.buds4pro.telemetry

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.service.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Zero-conflict live Galaxy Buds4 Pro telemetry monitor.
 *
 * NEVER opens a Bluetooth RFCOMM socket — Samsung's official `com.samsung.accessory.budsunitemgr`
 * stays 100% active and untouched. Instead reads live wear state, L/R/Case battery, and ANC mode
 * via Samsung SMEP (`BluetoothDevice.semGetMetadata` + `META_DATA_CHANGED` broadcast + Shizuku
 * `dumpsys bluetooth_manager` fallback + compressed SMEP history backfill).
 */
class BudsSmepMonitor(
    private val context: Context,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val TAG = "BudsSmepMonitor"
        const val ACTION_SAMSUNG_METADATA_CHANGED = "com.samsung.bluetooth.device.action.META_DATA_CHANGED"
        private const val USAGE_STORE_FILE = "battery_usage_v2.json"
        private const val POLL_INTERVAL_MS = 4000L
        private const val SHIZUKU_HISTORY_INTERVAL_MS = 60_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tracker = BatteryUsageTracker()
    private val usageFile = File(context.filesDir, USAGE_STORE_FILE)

    private val _state = MutableStateFlow(
        BudsTelemetryState(
            deviceName = prefs.settings.value.lastDeviceName,
            macAddress = prefs.settings.value.lastPairedMac
        )
    )
    val state: StateFlow<BudsTelemetryState> = _state.asStateFlow()

    private val _usageSummary = MutableStateFlow(BatteryUsageSummary())
    val usageSummary: StateFlow<BatteryUsageSummary> = _usageSummary.asStateFlow()

    private var pollJob: Job? = null
    private var receiverRegistered = false
    private var lastShizukuHistorySyncMs = 0L
    private var lastSavedJsonMs = 0L

    @Volatile
    var currentForegroundAppPkg: String? = null
    @Volatile
    var currentForegroundAppLabel: String? = null
    @Volatile
    var isAudioPlayingOnBuds: Boolean = false

    private val metadataReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_SAMSUNG_METADATA_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED,
                BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED -> {
                    scope.launch { refreshNow(includeHistory = false) }
                }
            }
        }
    }

    init {
        if (usageFile.exists()) {
            runCatching { tracker.loadFromJson(usageFile.readText()) }
            _usageSummary.value = tracker.snapshotSummary()
        }
    }

    fun start() {
        registerReceiverIfNeeded()
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            refreshNow(includeHistory = true)
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val needHistory = (System.currentTimeMillis() - lastShizukuHistorySyncMs) > SHIZUKU_HISTORY_INTERVAL_MS
                refreshNow(includeHistory = needHistory)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        unregisterReceiverIfNeeded()
        persistUsageNow()
    }

    fun updateCurrentRoute(route: AudioRouteTarget) {
        _state.update { it.copy(currentRoute = route) }
    }

    fun resetBatterySession() {
        val summary = tracker.resetSession(System.currentTimeMillis(), _state.value)
        _usageSummary.value = summary
        persistUsageNow()
    }

    fun refreshAsync(includeHistory: Boolean = false) {
        scope.launch { refreshNow(includeHistory = includeHistory) }
    }

    @SuppressLint("MissingPermission")
    suspend fun refreshNow(includeHistory: Boolean = false) = withContext(Dispatchers.IO) {
        val btDevice = findPairedBuds4Device()
        val now = System.currentTimeMillis()

        if (btDevice == null) {
            _state.update {
                it.copy(
                    isConnected = false,
                    source = TelemetrySource.NONE,
                    wearLeft = WearPlacement.UNKNOWN,
                    wearRight = WearPlacement.UNKNOWN,
                    lastUpdatedMs = now
                )
            }
            return@withContext
        }

        val mac = btDevice.address
        val bondedName = runCatching { btDevice.name }.getOrNull()
        val connected = isBluetoothDeviceConnected(btDevice)

        if (!connected) {
            _state.update {
                it.copy(
                    isConnected = false,
                    deviceName = bondedName ?: it.deviceName,
                    macAddress = mac,
                    wearLeft = WearPlacement.UNKNOWN,
                    wearRight = WearPlacement.UNKNOWN,
                    source = TelemetrySource.NONE,
                    lastUpdatedMs = now
                )
            }
            return@withContext
        }

        // Layer 1: Direct Samsung BluetoothDevice.semGetMetadata() (zero RFCOMM, zero Shizuku!)
        var snap = readViaSemGetMetadata(btDevice)
        var source = if (snap != null) TelemetrySource.SMEP_METADATA else TelemetrySource.HFP_FALLBACK

        // Layer 2: Shizuku dumpsys bluetooth_manager SMEP (fills missing wear/case/ANC + history log)
        val needShizukuLive = snap == null ||
            (snap.wearLeft == WearPlacement.UNKNOWN && snap.wearRight == WearPlacement.UNKNOWN) ||
            (snap.batteryLeft < 0 && snap.batteryRight < 0)

        if ((needShizukuLive || includeHistory) && OfficialAppCoexistence.getShizukuStatus() == ShizukuStatus.AUTHORIZED) {
            val dumpsys = readSmepFromShizuku(mac, includeHistory)
            if (dumpsys.liveSnapshot != null) {
                snap = mergeSnapshots(snap, dumpsys.liveSnapshot)
                source = if (source == TelemetrySource.SMEP_METADATA) {
                    TelemetrySource.SMEP_METADATA
                } else {
                    TelemetrySource.SMEP_SHIZUKU
                }
            }
            if (includeHistory && dumpsys.historyEvents.isNotEmpty()) {
                lastShizukuHistorySyncMs = now
                if (prefs.settings.value.batteryTrackingEnabled) {
                    val imported = tracker.importSmepHistory(dumpsys.historyEvents, now)
                    _usageSummary.value = imported
                }
            }
        }

        // Layer 3: Standard HFP battery level fallback if both L & R are still unknown
        val hfpBat = readHfpBatteryLevel(btDevice)
        val finalLeft = snap?.batteryLeft?.takeIf { it in 0..100 } ?: hfpBat
        val finalRight = snap?.batteryRight?.takeIf { it in 0..100 } ?: hfpBat
        val finalCase = snap?.batteryCase?.takeIf { it in 0..100 } ?: -1
        val finalName = snap?.deviceName ?: bondedName ?: prefs.settings.value.lastDeviceName

        if (mac.isNotBlank() && (prefs.settings.value.lastPairedMac != mac || prefs.settings.value.lastDeviceName != finalName)) {
            prefs.saveLastDevice(mac, finalName)
        }

        val updatedState = _state.value.copy(
            isConnected = true,
            deviceName = finalName,
            macAddress = mac,
            modelName = snap?.modelName ?: _state.value.modelName,
            firmwareVersion = snap?.firmwareVersion ?: _state.value.firmwareVersion,
            batteryLeft = finalLeft,
            batteryRight = finalRight,
            batteryCase = finalCase,
            wearLeft = snap?.wearLeft ?: WearPlacement.UNKNOWN,
            wearRight = snap?.wearRight ?: WearPlacement.UNKNOWN,
            noiseMode = snap?.noiseMode ?: _state.value.noiseMode,
            source = source,
            lastUpdatedMs = now
        )
        _state.value = updatedState

        if (prefs.settings.value.batteryTrackingEnabled) {
            val summary = tracker.recordSnapshot(
                nowMs = now,
                telemetry = updatedState,
                activeAppPkg = currentForegroundAppPkg,
                activeAppLabel = currentForegroundAppLabel,
                isPlayingAudio = isAudioPlayingOnBuds
            )
            _usageSummary.value = summary
            if (now - lastSavedJsonMs >= 15_000L) {
                persistUsageNow()
                lastSavedJsonMs = now
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun findPairedBuds4Device(): BluetoothDevice? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return null
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val savedMac = prefs.settings.value.lastPairedMac

        return bonded.firstOrNull { d ->
            val n = runCatching { d.name }.getOrNull().orEmpty()
            n.contains("Buds4", ignoreCase = true) || n.contains("Buds 4", ignoreCase = true)
        } ?: bonded.firstOrNull { d ->
            savedMac.isNotBlank() && d.address.equals(savedMac, ignoreCase = true)
        } ?: bonded.firstOrNull { d ->
            val n = runCatching { d.name }.getOrNull().orEmpty()
            n.contains("Galaxy Buds", ignoreCase = true)
        }
    }

    private fun isBluetoothDeviceConnected(device: BluetoothDevice): Boolean {
        // 1. Reflection on BluetoothDevice.isConnected() (fast, exact per-device ACL check)
        val aclConnected = runCatching {
            val m = BluetoothDevice::class.java.getMethod("isConnected")
            (m.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
        if (aclConnected) return true

        // 2. Fallback: BluetoothManager profile state check
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
        return runCatching {
            bm.getConnectionState(device, BluetoothProfile.GATT) == BluetoothProfile.STATE_CONNECTED
        }.getOrDefault(false)
    }

    private fun readViaSemGetMetadata(device: BluetoothDevice): SmepSnapshot? {
        val method = runCatching {
            BluetoothDevice::class.java.getMethod("semGetMetadata", ByteArray::class.java)
        }.getOrNull() ?: return null

        fun getByte(tag: Byte): Int {
            val raw = runCatching { method.invoke(device, SmepParser.makeMetadataKey(tag)) as? ByteArray }
                .getOrNull()
            return SmepParser.decodeSemMetadataInt(raw, tag)
        }

        fun getStr(tag: Byte): String? {
            val raw = runCatching { method.invoke(device, SmepParser.makeMetadataKey(tag)) as? ByteArray }
                .getOrNull()
            return SmepParser.decodeSemMetadataString(raw, tag)
        }

        val wearL = WearPlacement.fromSmep(getByte(SmepParser.TAG_WEAR_LEFT))
        val wearR = WearPlacement.fromSmep(getByte(SmepParser.TAG_WEAR_RIGHT))
        val batL = getByte(SmepParser.TAG_BATTERY_LEFT).let { if (it in 0..100) it else -1 }
        val batR = getByte(SmepParser.TAG_BATTERY_RIGHT).let { if (it in 0..100) it else -1 }
        val batC = getByte(SmepParser.TAG_BATTERY_CASE).let { if (it in 0..100) it else -1 }
        val noise = NoiseModeSnapshot.fromSmep(getByte(SmepParser.TAG_NOISE_MODE))
        val fw = getStr(SmepParser.TAG_FIRMWARE)
        val model = getStr(SmepParser.TAG_MODEL)
        val name = getStr(SmepParser.TAG_CUSTOM_NAME)

        val gotAnything = batL >= 0 || batR >= 0 ||
            wearL != WearPlacement.UNKNOWN || wearR != WearPlacement.UNKNOWN
        if (!gotAnything) return null

        return SmepSnapshot(
            batteryLeft = batL,
            batteryRight = batR,
            batteryCase = batC,
            wearLeft = wearL,
            wearRight = wearR,
            noiseMode = noise,
            firmwareVersion = fw,
            modelName = model,
            deviceName = name
        )
    }

    private fun readSmepFromShizuku(mac: String, includeHistory: Boolean): SmepDumpsysResult {
        val cmd = if (includeHistory) {
            "dumpsys bluetooth_manager | grep -E 'Data\\(|BEGIN:SMEP|END:SMEP|Device :|Name changed|^[A-Za-z0-9+/=]{20,}$' | tail -n 350"
        } else {
            "dumpsys bluetooth_manager | grep -F 'Data(' | head -n 5"
        }
        val (ok, output) = OfficialAppCoexistence.runShellReadOnly(cmd)
        if (!ok || output.isBlank()) return SmepDumpsysResult()
        return SmepParser.parseDumpsysSmepBlock(output, targetMac = mac)
    }

    private fun readHfpBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val m = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val v = (m.invoke(device) as? Int) ?: -1
            if (v in 0..100) v else -1
        }.getOrDefault(-1)
    }

    private fun mergeSnapshots(primary: SmepSnapshot?, secondary: SmepSnapshot): SmepSnapshot {
        if (primary == null) return secondary
        return SmepSnapshot(
            batteryLeft = if (primary.batteryLeft in 0..100) primary.batteryLeft else secondary.batteryLeft,
            batteryRight = if (primary.batteryRight in 0..100) primary.batteryRight else secondary.batteryRight,
            batteryCase = if (primary.batteryCase in 0..100) primary.batteryCase else secondary.batteryCase,
            wearLeft = if (primary.wearLeft != WearPlacement.UNKNOWN) primary.wearLeft else secondary.wearLeft,
            wearRight = if (primary.wearRight != WearPlacement.UNKNOWN) primary.wearRight else secondary.wearRight,
            noiseMode = if (primary.noiseMode != NoiseModeSnapshot.UNKNOWN) primary.noiseMode else secondary.noiseMode,
            firmwareVersion = primary.firmwareVersion ?: secondary.firmwareVersion,
            modelName = primary.modelName ?: secondary.modelName,
            deviceName = primary.deviceName ?: secondary.deviceName
        )
    }

    private fun persistUsageNow() {
        runCatching { usageFile.writeText(tracker.toJson()) }
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_SAMSUNG_METADATA_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(metadataReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(metadataReceiver, filter)
            }
            receiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register SMEP receiver: ${e.message}")
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(metadataReceiver) }
        receiverRegistered = false
    }
}
