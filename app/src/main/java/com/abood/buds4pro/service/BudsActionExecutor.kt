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
import com.abood.buds4pro.telemetry.BudsSmepMonitor
import java.util.Locale

/**
 * Unified zero-conflict action dispatcher for Touch Remapping, Custom Voice Commands,
 * Smart Battery Alerts, Quick Settings Tile, and Home Screen Widget.
 */
class BudsActionExecutor(
    private val context: Context,
    private val monitor: BudsSmepMonitor,
    private val audioRouter: WearAudioRouter,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val TAG = "BudsActionExecutor"
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var flashlightOn = false

    fun execute(action: BudsAction) {
        Log.i(TAG, "Executing Companion BudsAction: ${action.key}")
        when (action) {
            BudsAction.Default -> Unit
            BudsAction.SpeakBattery -> speakBatteryStatus()
            BudsAction.SwitchAudioOutput -> {
                val target = audioRouter.toggleManualRoute()
                monitor.updateCurrentRoute(target)
            }
            BudsAction.ToggleAutoWearAudio -> {
                val next = !prefs.settings.value.autoRouteAudioByWear
                prefs.setAutoRouteAudioByWear(next)
                audioRouter.onTelemetryUpdated(monitor.state.value)
            }
            BudsAction.OpenOfficialBudsApp -> OfficialAppCoexistence.openOfficialBudsApp(context)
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

    fun speak(text: String) {
        if (text.isBlank()) return
        val isArabic = Locale.getDefault().language == "ar" || text.any { it in '\u0600'..'\u06FF' }
        val locale = if (isArabic) Locale("ar") else Locale.US
        if (tts == null) {
            pendingSpeech = text
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = locale
                    pendingSpeech?.let {
                        tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "buds4_tts")
                        pendingSpeech = null
                    }
                }
            }
        } else if (ttsReady) {
            tts?.language = locale
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "buds4_tts")
        } else {
            pendingSpeech = text
        }
    }

    private fun speakBatteryStatus() {
        val st = monitor.state.value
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
        speak(text)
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

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
