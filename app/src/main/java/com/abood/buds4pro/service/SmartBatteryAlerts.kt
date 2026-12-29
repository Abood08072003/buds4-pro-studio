package com.abood.buds4pro.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.R
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.telemetry.BudsTelemetryState
import java.util.Locale

enum class BatteryAlertKind {
    LOW_BATTERY,
    FULL_CHARGE,
    IMBALANCE
}

data class BatteryAlertEvent(
    val kind: BatteryAlertKind,
    val titleEn: String,
    val bodyEn: String,
    val titleAr: String,
    val bodyAr: String
)

/**
 * Pure policy + Android notification/TTS trigger for Smart Battery Alerts & Health.
 * Respects independent ON/OFF toggle and prevents duplicate alert spam per charge cycle.
 */
class SmartBatteryAlerts(
    private val context: Context,
    private val prefs: BudsPreferencesRepository,
    private val speakCallback: (String) -> Unit
) {
    companion object {
        private const val NOTIF_ID_LOW = 4201
        private const val NOTIF_ID_FULL = 4202
        private const val NOTIF_ID_IMBALANCE = 4203
        const val IMBALANCE_DELTA_THRESHOLD = 15

        fun evaluate(
            enabled: Boolean,
            lowThreshold: Int,
            fullAlertEnabled: Boolean,
            imbalanceAlertEnabled: Boolean,
            state: BudsTelemetryState,
            lowAlreadyNotified: Boolean,
            fullAlreadyNotified: Boolean,
            imbalanceAlreadyNotified: Boolean
        ): BatteryAlertEvent? {
            if (!enabled || !state.isConnected) return null
            val pct = state.combinedBatteryPercent
            if (pct !in 0..100) return null

            if (pct <= lowThreshold && !lowAlreadyNotified) {
                return BatteryAlertEvent(
                    kind = BatteryAlertKind.LOW_BATTERY,
                    titleEn = "Buds4 Pro battery low ($pct%)",
                    bodyEn = "Left ${state.batteryLeft}% • Right ${state.batteryRight}%. Place buds in the case soon.",
                    titleAr = "بطارية Buds4 Pro منخفضة ($pct%)",
                    bodyAr = "اليسار ${state.batteryLeft}% • اليمين ${state.batteryRight}%. ضع السماعة في العلبة قريباً."
                )
            }

            if (fullAlertEnabled && pct >= 100 && !fullAlreadyNotified) {
                return BatteryAlertEvent(
                    kind = BatteryAlertKind.FULL_CHARGE,
                    titleEn = "Buds4 Pro fully charged (100%)",
                    bodyEn = "Your earbuds are ready to use.",
                    titleAr = "اكتمل شحن Buds4 Pro (100%)",
                    bodyAr = "سماعتك مشحونة بالكامل وجاهزة للاستخدام."
                )
            }

            if (imbalanceAlertEnabled &&
                state.leftRightDelta >= IMBALANCE_DELTA_THRESHOLD &&
                !imbalanceAlreadyNotified
            ) {
                return BatteryAlertEvent(
                    kind = BatteryAlertKind.IMBALANCE,
                    titleEn = "Left/Right battery imbalance (${state.leftRightDelta}%)",
                    bodyEn = "Left ${state.batteryLeft}% vs Right ${state.batteryRight}%. Clean charging pins if this persists.",
                    titleAr = "فرق شحن بين السماعتين (${state.leftRightDelta}%)",
                    bodyAr = "اليسار ${state.batteryLeft}% مقابل اليمين ${state.batteryRight}%. تأكد من نظافة نقاط الشحن."
                )
            }
            return null
        }
    }

    private var lowNotified = false
    private var fullNotified = false
    private var imbalanceNotified = false

    fun onTelemetryUpdated(state: BudsTelemetryState) {
        val cfg = prefs.settings.value
        val pct = state.combinedBatteryPercent

        // Reset latches cleanly once conditions clear
        if (pct > cfg.lowBatteryThreshold + 5) lowNotified = false
        if (pct in 0..95) fullNotified = false
        if (state.leftRightDelta < IMBALANCE_DELTA_THRESHOLD - 5) imbalanceNotified = false

        val event = evaluate(
            enabled = cfg.batteryAlertsEnabled,
            lowThreshold = cfg.lowBatteryThreshold,
            fullAlertEnabled = cfg.fullChargeAlertEnabled,
            imbalanceAlertEnabled = cfg.imbalanceAlertEnabled,
            state = state,
            lowAlreadyNotified = lowNotified,
            fullAlreadyNotified = fullNotified,
            imbalanceAlreadyNotified = imbalanceNotified
        ) ?: return

        when (event.kind) {
            BatteryAlertKind.LOW_BATTERY -> lowNotified = true
            BatteryAlertKind.FULL_CHARGE -> fullNotified = true
            BatteryAlertKind.IMBALANCE -> imbalanceNotified = true
        }

        val isArabic = Locale.getDefault().language == "ar"
        val title = if (isArabic) event.titleAr else event.titleEn
        val body = if (isArabic) event.bodyAr else event.bodyEn
        postAlertNotification(event.kind, title, body)

        if (cfg.speakBatteryAlerts && state.isAnyInEar) {
            speakCallback(title)
        }
    }

    @SuppressLint("MissingPermission")
    private fun postAlertNotification(kind: BatteryAlertKind, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notifId = when (kind) {
            BatteryAlertKind.LOW_BATTERY -> NOTIF_ID_LOW
            BatteryAlertKind.FULL_CHARGE -> NOTIF_ID_FULL
            BatteryAlertKind.IMBALANCE -> NOTIF_ID_IMBALANCE
        }
        val notif = NotificationCompat.Builder(context, BudsApplication.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_tile_buds4)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        nm.notify(notifId, notif)
    }
}
