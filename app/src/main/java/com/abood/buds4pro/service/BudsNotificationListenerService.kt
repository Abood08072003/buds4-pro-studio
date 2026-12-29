package com.abood.buds4pro.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Enables Head Gestures (0xE7) to answer/decline VoIP calls (WhatsApp, Telegram, Messenger)
 * and dismiss Samsung/Android Clock alarms using strict word-boundary matching.
 */
class BudsNotificationListenerService : NotificationListenerService() {
    companion object {
        private const val TAG = "BudsNotifListener"
        @Volatile
        private var activeInstance: BudsNotificationListenerService? = null

        private val ACCEPT_CALL_REGEX = Regex("\\b(answer|accept)\\b|(رد|قبول|إجابة|اجابة)", RegexOption.IGNORE_CASE)
        private val DECLINE_CALL_REGEX = Regex("\\b(decline|reject|hang up|end|end call)\\b|(رفض|إنهاء|انهاء)", RegexOption.IGNORE_CASE)
        private val DISMISS_ALARM_REGEX = Regex("\\b(dismiss|stop)\\b|(إيقاف|ايقاف|تجاهل)", RegexOption.IGNORE_CASE)

        fun isConnected(): Boolean = activeInstance != null

        fun matchesCallAction(title: String, accept: Boolean): Boolean {
            return if (accept) ACCEPT_CALL_REGEX.containsMatchIn(title)
            else DECLINE_CALL_REGEX.containsMatchIn(title)
        }

        fun matchesDismissAlarmAction(title: String): Boolean =
            DISMISS_ALARM_REGEX.containsMatchIn(title)

        fun triggerIncomingCallAction(accept: Boolean): Boolean {
            val svc = activeInstance ?: return false
            return try {
                val list: Array<StatusBarNotification> = svc.activeNotifications ?: return false
                for (sbn in list) {
                    val notif = sbn.notification ?: continue
                    if (notif.category != Notification.CATEGORY_CALL) continue
                    val actions = notif.actions ?: continue
                    for (act in actions) {
                        val title = act.title?.toString().orEmpty()
                        if (matchesCallAction(title, accept)) {
                            act.actionIntent?.send()
                            Log.i(TAG, "Triggered VoIP call action '$title' via Head Gesture")
                            return true
                        }
                    }
                }
                false
            } catch (e: Exception) {
                Log.w(TAG, "triggerIncomingCallAction failed: ${e.message}")
                false
            }
        }

        fun dismissActiveAlarm(): Boolean {
            val svc = activeInstance ?: return false
            return try {
                val list: Array<StatusBarNotification> = svc.activeNotifications ?: return false
                for (sbn in list) {
                    val notif = sbn.notification ?: continue
                    if (notif.category != Notification.CATEGORY_ALARM) continue
                    val actions = notif.actions ?: continue
                    for (act in actions) {
                        val title = act.title?.toString().orEmpty()
                        if (matchesDismissAlarmAction(title)) {
                            act.actionIntent?.send()
                            Log.i(TAG, "Dismissed active alarm '$title' via Head Gesture")
                            return true
                        }
                    }
                }
                false
            } catch (e: Exception) {
                Log.w(TAG, "dismissActiveAlarm failed: ${e.message}")
                false
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
    }

    override fun onListenerDisconnected() {
        activeInstance = null
        super.onListenerDisconnected()
    }
}
