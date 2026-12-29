package com.abood.buds4pro.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.telecom.TelecomManager
import android.util.Log
import android.view.KeyEvent
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.NoiseControlMode
import java.util.Locale

/**
 * Unified action dispatcher triggered by Touch Remapping, Pinch & Hold (0x93),
 * Head Gestures (0xE7), Custom Voice Commands, QS Tile, or Home Widget.
 */
class BudsActionExecutor(
    private val context: Context,
    private val rfcomm: BudsRfcommClient,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val TAG = "BudsActionExecutor"
    }

    private var tts: TextToSpeech? = null
    private var flashlightOn = false

    fun execute(action: BudsAction) {
        Log.i(TAG, "Executing BudsAction: ${action.key}")
        when (action) {
            BudsAction.Default -> Unit
            BudsAction.CycleNoiseControl -> {
                val cur = rfcomm.state.value.noiseControlMode
                val next = when (cur) {
                    NoiseControlMode.OFF -> NoiseControlMode.ANC
                    NoiseControlMode.ANC -> NoiseControlMode.AMBIENT
                    NoiseControlMode.AMBIENT -> NoiseControlMode.ADAPTIVE
                    NoiseControlMode.ADAPTIVE -> NoiseControlMode.OFF
                }
                rfcomm.sendAsync(BudsProtocolEncoder.setNoiseControl(next)) {
                    it.copy(noiseControlMode = next)
                }
            }
            is BudsAction.SetNoiseControl -> {
                rfcomm.sendAsync(BudsProtocolEncoder.setNoiseControl(action.mode)) {
                    it.copy(noiseControlMode = action.mode)
                }
            }
            BudsAction.ToggleGamingMode -> {
                val next = !rfcomm.state.value.gamingModeEnabled
                rfcomm.sendAsync(BudsProtocolEncoder.setGamingMode(next)) {
                    it.copy(gamingModeEnabled = next)
                }
            }
            BudsAction.ToggleVoiceDetect -> {
                val next = !rfcomm.state.value.voiceDetectEnabled
                rfcomm.sendAsync(BudsProtocolEncoder.setVoiceDetect(next)) {
                    it.copy(voiceDetectEnabled = next)
                }
            }
            BudsAction.ToggleHeadGestures -> {
                val next = !rfcomm.state.value.headGestureEnabled
                rfcomm.sendAsync(BudsProtocolEncoder.setHeadGesture(active = next, mode = 0, registered = true)) {
                    it.copy(headGestureEnabled = next)
                }
            }
            BudsAction.ToggleAutoWearAudio -> {
                val next = !prefs.settings.value.autoRouteAudioByWear
                prefs.setAutoRouteAudioByWear(next)
            }
            BudsAction.SpeakBattery -> speakBatteryStatus()
            BudsAction.MediaPlayPause -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            BudsAction.MediaNext -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            BudsAction.MediaPrevious -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            BudsAction.VolumeUp -> adjustVolume(AudioManager.ADJUST_RAISE)
            BudsAction.VolumeDown -> adjustVolume(AudioManager.ADJUST_LOWER)
            BudsAction.ToggleFlashlight -> toggleFlashlight()
            BudsAction.AnswerOrEndCall -> handleAnswerOrEndCall()
            BudsAction.DeclineCall -> handleDeclineCall()
            BudsAction.DismissAlarm -> BudsNotificationListenerService.dismissActiveAlarm()
            is BudsAction.LaunchApp -> launchApp(action.packageName)
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun adjustVolume(direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun toggleFlashlight() {
        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            flashlightOn = !flashlightOn
            cm.setTorchMode(camId, flashlightOn)
        } catch (e: Exception) {
            Log.w(TAG, "Flashlight toggle failed: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleAnswerOrEndCall() {
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
            @Suppress("DEPRECATION")
            val callState = telephony?.callState ?: android.telephony.TelephonyManager.CALL_STATE_IDLE
            if (tm != null) {
                when (callState) {
                    android.telephony.TelephonyManager.CALL_STATE_RINGING -> {
                        tm.acceptRingingCall()
                        return
                    }
                    android.telephony.TelephonyManager.CALL_STATE_OFFHOOK -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) tm.endCall()
                        return
                    }
                }
            }
        } catch (_: SecurityException) {
        }
        // Fallback to notification action for VoIP calls
        BudsNotificationListenerService.triggerIncomingCallAction(accept = true)
    }

    @SuppressLint("MissingPermission")
    private fun handleDeclineCall() {
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (tm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (tm.endCall()) return
            }
        } catch (_: SecurityException) {
        }
        BudsNotificationListenerService.triggerIncomingCallAction(accept = false)
    }

    private fun launchApp(packageName: String) {
        if (packageName.isBlank()) return
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch $packageName: ${e.message}")
        }
    }

    private fun speakBatteryStatus() {
        val st = rfcomm.state.value
        val isArabic = Locale.getDefault().language == "ar"
        val text = if (isArabic) {
            val l = if (st.batteryLeft >= 0) "${st.batteryLeft} بالمئة" else "غير متصلة"
            val r = if (st.batteryRight >= 0) "${st.batteryRight} بالمئة" else "غير متصلة"
            val c = if (st.batteryCase >= 0) "والعلبة ${st.batteryCase} بالمئة" else ""
            "بطارية السماعة اليسرى $l، اليمنى $r $c"
        } else {
            val l = if (st.batteryLeft >= 0) "${st.batteryLeft}%" else "disconnected"
            val r = if (st.batteryRight >= 0) "${st.batteryRight}%" else "disconnected"
            val c = if (st.batteryCase >= 0) ", case ${st.batteryCase}%" else ""
            "Left bud $l, right bud $r$c"
        }
        if (tts == null) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = if (isArabic) Locale("ar") else Locale.US
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "buds_battery")
                }
            }
        } else {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "buds_battery")
        }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
