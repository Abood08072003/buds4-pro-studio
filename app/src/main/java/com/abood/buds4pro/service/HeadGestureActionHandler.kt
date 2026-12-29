package com.abood.buds4pro.service

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.TelecomManager
import android.util.Log
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.data.GestureSlot

/**
 * Handles verified RFCOMM 0xE7 Head Gesture hardware events:
 *   positive = true  (Nod Up/Down — Yes)
 *   positive = false (Shake Left/Right — No)
 *
 * Supports:
 * 1. Incoming cellular calls via TelecomManager
 * 2. Incoming VoIP calls (WhatsApp, Telegram, etc.) & Clock alarms via BudsNotificationListenerService
 * 3. User-configured custom Head Gesture actions (HEAD_NOD_YES / HEAD_SHAKE_NO)
 */
class HeadGestureActionHandler(
    private val context: Context,
    private val prefs: BudsPreferencesRepository,
    private val actionExecutor: BudsActionExecutor
) {
    companion object {
        private const val TAG = "HeadGestureHandler"
    }

    @SuppressLint("MissingPermission")
    fun onHeadGesture(positive: Boolean) {
        Log.i(TAG, "Received Buds4 Pro hardware Head Gesture: ${if (positive) "NOD_YES" else "SHAKE_NO"}")
        val cfg = prefs.settings.value

        // 1. Check incoming cellular call
        if (cfg.headGestureAnswerCalls) {
            try {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                if (tm != null && tm.isInCall) {
                    if (positive) {
                        tm.acceptRingingCall()
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        tm.endCall()
                    }
                    return
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "TelecomManager permission missing: ${e.message}")
            }
        }

        // 2. Check VoIP calls (WhatsApp/Telegram) & Clock alarms via NotificationListener
        if (cfg.headGestureVoipAndAlarms) {
            if (BudsNotificationListenerService.triggerIncomingCallAction(accept = positive)) {
                return
            }
            if (!positive && BudsNotificationListenerService.dismissActiveAlarm()) {
                return
            }
        }

        // 3. Fallback to user's custom Head Gesture slot mapping
        val slot = if (positive) GestureSlot.HEAD_NOD_YES else GestureSlot.HEAD_SHAKE_NO
        val action = prefs.getActionForSlot(slot)
        if (action !is BudsAction.Default) {
            actionExecutor.execute(action)
        }
    }
}
