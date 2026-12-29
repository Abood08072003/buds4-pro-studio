package com.abood.buds4pro.service

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.data.WearAudioRoutePolicy
import com.abood.buds4pro.telemetry.BudsTelemetryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Toggleable Auto Wear-Based Audio Router.
 *
 * When enabled:
 *   - Earbuds worn in-ear -> audio plays through Buds4 Pro immediately.
 *   - Both earbuds removed from ears (debounced 1500ms to prevent accidental flapping) ->
 *     switches call & media output to Phone Speaker using safe Android AudioManager APIs.
 * Also supports manual 1-tap override from Home, Widget, or Quick Settings Tile.
 */
class WearAudioRouter(
    private val context: Context,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val TAG = "WearAudioRouter"
        private const val REMOVAL_DEBOUNCE_MS = 1500L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pendingSpeakerJob: Job? = null
    private var lastAppliedTarget: AudioRouteTarget = AudioRouteTarget.NO_CHANGE

    private val _activeRoute = MutableStateFlow(AudioRouteTarget.EARBUDS)
    val activeRoute: StateFlow<AudioRouteTarget> = _activeRoute.asStateFlow()

    fun onTelemetryUpdated(state: BudsTelemetryState) {
        val cfg = prefs.settings.value
        if (!cfg.autoRouteAudioByWear || !state.isConnected || !state.hasValidWearState) {
            pendingSpeakerJob?.cancel()
            pendingSpeakerJob = null
            if (!state.isConnected && lastAppliedTarget == AudioRouteTarget.PHONE_SPEAKER) {
                applyRoute(AudioRouteTarget.EARBUDS, routeMedia = true, routeCalls = true)
            }
            return
        }

        val desired = WearAudioRoutePolicy.decide(
            autoRouteEnabled = cfg.autoRouteAudioByWear,
            leftInEar = state.wearLeft.wireValue == 1,
            rightInEar = state.wearRight.wireValue == 1,
            isConnected = state.isConnected
        )

        when (desired) {
            AudioRouteTarget.EARBUDS -> {
                pendingSpeakerJob?.cancel()
                pendingSpeakerJob = null
                if (lastAppliedTarget != AudioRouteTarget.EARBUDS) {
                    applyRoute(AudioRouteTarget.EARBUDS, cfg.routeMediaAudioByWear, cfg.routeCallAudioByWear)
                }
            }
            AudioRouteTarget.PHONE_SPEAKER -> {
                if (lastAppliedTarget != AudioRouteTarget.PHONE_SPEAKER && pendingSpeakerJob?.isActive != true) {
                    pendingSpeakerJob = scope.launch {
                        delay(REMOVAL_DEBOUNCE_MS)
                        applyRoute(AudioRouteTarget.PHONE_SPEAKER, cfg.routeMediaAudioByWear, cfg.routeCallAudioByWear)
                    }
                }
            }
            AudioRouteTarget.NO_CHANGE -> Unit
        }
    }

    fun toggleManualRoute(): AudioRouteTarget {
        pendingSpeakerJob?.cancel()
        pendingSpeakerJob = null
        val next = if (_activeRoute.value == AudioRouteTarget.PHONE_SPEAKER) {
            AudioRouteTarget.EARBUDS
        } else {
            AudioRouteTarget.PHONE_SPEAKER
        }
        val cfg = prefs.settings.value
        applyRoute(next, cfg.routeMediaAudioByWear, cfg.routeCallAudioByWear)
        return next
    }

    fun applyRoute(
        target: AudioRouteTarget,
        routeMedia: Boolean,
        routeCalls: Boolean
    ): Boolean {
        if (target == AudioRouteTarget.NO_CHANGE) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false

        return try {
            // 1. Media routing (safe AudioManager A2DP toggle on Samsung One UI)
            if (routeMedia) {
                @Suppress("DEPRECATION")
                am.isBluetoothA2dpOn = (target == AudioRouteTarget.EARBUDS)
                // Also try Samsung AudioManager.semSetDeviceForced if present (safe no-op otherwise)
                runCatching {
                    val m = AudioManager::class.java.getMethod(
                        "setBluetoothA2dpOn",
                        Boolean::class.javaPrimitiveType
                    )
                    m.invoke(am, target == AudioRouteTarget.EARBUDS)
                }
            }

            // 2. Call / communication routing (modern Android 12+ public API)
            if (routeCalls) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val devices = am.availableCommunicationDevices
                    if (target == AudioRouteTarget.PHONE_SPEAKER) {
                        devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                            ?.let { am.setCommunicationDevice(it) }
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = true
                    } else {
                        am.clearCommunicationDevice()
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = false
                        devices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                        }?.let { am.setCommunicationDevice(it) }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = (target == AudioRouteTarget.PHONE_SPEAKER)
                }
            }

            lastAppliedTarget = target
            _activeRoute.value = target
            Log.i(TAG, "Audio route switched -> $target (media=$routeMedia, calls=$routeCalls)")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to switch audio route: ${e.message}")
            false
        }
    }
}
