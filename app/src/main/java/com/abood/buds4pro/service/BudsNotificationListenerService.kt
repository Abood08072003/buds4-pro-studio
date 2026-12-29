package com.abood.buds4pro.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import android.util.Log
import com.abood.buds4pro.BudsApplication
import java.util.Locale

/**
 * Companion NotificationListenerService providing:
 *   1. Toggleable Smart Arabic/English Notification Reader (speaks sender + message ONLY while
 *      wearing at least one earbud in-ear and not in a phone call, suppressing group summaries & spam).
 *   2. VoIP call answer/decline & alarm dismiss actions triggered from Touch Remapping / Voice Commands.
 */
class BudsNotificationListenerService : NotificationListenerService() {
    companion object {
        private const val TAG = "BudsNotifListener"
        private const val DUPLICATE_COOLDOWN_MS = 3500L
        private const val MAX_SPOKEN_CHARS = 140

        @Volatile
        var instance: BudsNotificationListenerService? = null
            private set

        private val CALL_PACKAGES = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
            "com.viber.voip", "com.facebook.orca", "com.discord",
            "com.google.android.apps.tachyon", "com.samsung.android.incallui",
            "com.android.incallui"
        )

        private val ALARM_PACKAGES = setOf(
            "com.sec.android.app.clockpackage",
            "com.google.android.deskclock",
            "com.android.deskclock"
        )

        private val ACCEPT_REGEX = Regex(
            "(^|\\s)(answer|accept|رد|قبول|إجابة)(\\s|$)",
            RegexOption.IGNORE_CASE
        )
        private val DECLINE_REGEX = Regex(
            "(^|\\s)(decline|reject|hang up|رفض|إنهاء)(\\s|$)",
            RegexOption.IGNORE_CASE
        )
        private val DISMISS_REGEX = Regex(
            "(^|\\s)(dismiss|stop|إيقاف|تجاهل)(\\s|$)",
            RegexOption.IGNORE_CASE
        )

        fun shouldReadNotification(
            readerEnabled: Boolean,
            allowedPackages: Set<String>,
            packageName: String,
            isConnected: Boolean,
            isAnyInEar: Boolean,
            hasValidWearState: Boolean,
            inCall: Boolean,
            isGroupSummary: Boolean,
            isOngoing: Boolean
        ): Boolean {
            if (!readerEnabled || !isConnected || inCall || isGroupSummary || isOngoing) return false
            if (hasValidWearState && !isAnyInEar) return false
            return packageName in allowedPackages
        }

        fun formatSpokenMessage(
            appLabel: String,
            title: String,
            body: String,
            isArabic: Boolean
        ): String {
            val cleanTitle = title.trim().take(48)
            val cleanBody = body.trim().take(MAX_SPOKEN_CHARS)
            return if (isArabic) {
                if (cleanBody.isNotBlank()) "رسالة من $cleanTitle على $appLabel: $cleanBody"
                else "إشعار من $cleanTitle على $appLabel"
            } else {
                if (cleanBody.isNotBlank()) "Message from $cleanTitle on $appLabel: $cleanBody"
                else "Notification from $cleanTitle on $appLabel"
            }
        }

        fun triggerIncomingCallAction(accept: Boolean): Boolean {
            val service = instance ?: return false
            val notifs = runCatching { service.activeNotifications }.getOrNull() ?: return false
            for (sbn in notifs) {
                val isCall = sbn.notification.category == Notification.CATEGORY_CALL ||
                    sbn.packageName in CALL_PACKAGES
                if (!isCall) continue
                val actions = sbn.notification.actions ?: continue
                for (action in actions) {
                    val label = action.title?.toString()?.trim() ?: continue
                    val match = if (accept) ACCEPT_REGEX.containsMatchIn(label) else DECLINE_REGEX.containsMatchIn(label)
                    if (match) {
                        runCatching { action.actionIntent.send() }
                        return true
                    }
                }
            }
            return false
        }

        fun dismissActiveAlarm(): Boolean {
            val service = instance ?: return false
            val notifs = runCatching { service.activeNotifications }.getOrNull() ?: return false
            for (sbn in notifs) {
                val isAlarm = sbn.notification.category == Notification.CATEGORY_ALARM ||
                    sbn.packageName in ALARM_PACKAGES
                if (!isAlarm) continue
                val actions = sbn.notification.actions ?: continue
                for (action in actions) {
                    val label = action.title?.toString()?.trim() ?: continue
                    if (DISMISS_REGEX.containsMatchIn(label)) {
                        runCatching { action.actionIntent.send() }
                        return true
                    }
                }
            }
            return false
        }
    }

    private var lastSpokenKey: String = ""
    private var lastSpokenMs: Long = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return
        val cfg = app.preferences.settings.value
        val telemetry = app.smepMonitor.state.value

        val flags = sbn.notification.flags
        val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val inCall = isInPhoneCall()

        if (!shouldReadNotification(
                readerEnabled = cfg.notificationReaderEnabled,
                allowedPackages = cfg.notificationReaderPackages,
                packageName = sbn.packageName,
                isConnected = telemetry.isConnected,
                isAnyInEar = telemetry.isAnyInEar,
                hasValidWearState = telemetry.hasValidWearState,
                inCall = inCall,
                isGroupSummary = isGroupSummary,
                isOngoing = isOngoing
            )
        ) {
            return
        }

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val dedupKey = "${sbn.packageName}|$title|$text"
        val now = System.currentTimeMillis()
        if (dedupKey == lastSpokenKey && (now - lastSpokenMs) < DUPLICATE_COOLDOWN_MS) return
        lastSpokenKey = dedupKey
        lastSpokenMs = now

        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))

        val isArabic = Locale.getDefault().language == "ar" ||
            text.any { it in '\u0600'..'\u06FF' } ||
            title.any { it in '\u0600'..'\u06FF' }

        val spoken = formatSpokenMessage(appLabel, title, text, isArabic)
        Log.i(TAG, "Reading notification in-ear: ${sbn.packageName}")
        app.actionExecutor.speak(spoken)
    }

    private fun isInPhoneCall(): Boolean {
        val tm = getSystemService(TelephonyManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return runCatching { tm.callState != TelephonyManager.CALL_STATE_IDLE }.getOrDefault(false)
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
}
