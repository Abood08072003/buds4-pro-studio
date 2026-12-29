package com.abood.buds4pro.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Enables Head Gestures (0xE7) to answer/decline VoIP calls (WhatsApp, Telegram, Messenger)
 * and dismiss Samsung/Android Clock alarms by firing notification action PendingIntents.
 */
class BudsNotificationListenerService : NotificationListenerService() {
    companion object {
        private const val TAG = "BudsNotifListener"
        @Volatile
        private var activeInstance: BudsNotificationListenerService? = null

        fun isConnected(): Boolean = activeInstance != null

        fun triggerIncomingCallAction(accept: Boolean): Boolean {
            val svc = activeInstance ?: return false
            val keywords = if (accept) {
                listOf("answer", "accept", "رد", "قبول", "إجابة")
            } else {
                listOf("decline", "reject", "hang up", "end", "رفض", "إنهاء")
            }
            return try {
                val list: Array<StatusBarNotification> = svc.activeNotifications ?: return false
                for (sbn in list) {
                    val notif = sbn.notification ?: continue
                    val isCall = notif.category == Notification.CATEGORY_CALL
                    if (!isCall) continue
                    val actions = notif.actions ?: continue
                    for (act in actions) {
                        val title = act.title?.toString()?.lowercase().orEmpty()
                        if (keywords.any { title.contains(it) }) {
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
            val keywords = listOf("dismiss", "stop", "إيقاف", "تجاهل", "غفوة")
            return try {
                val list: Array<StatusBarNotification> = svc.activeNotifications ?: return false
                for (sbn in list) {
                    val notif = sbn.notification ?: continue
                    if (notif.category != Notification.CATEGORY_ALARM) continue
                    val actions = notif.actions ?: continue
                    for (act in actions) {
                        val title = act.title?.toString()?.lowercase().orEmpty()
                        if (keywords.any { title.contains(it) }) {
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
