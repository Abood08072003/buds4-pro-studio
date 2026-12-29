package com.abood.buds4pro.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.R
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.telemetry.BudsTelemetryState
import com.abood.buds4pro.telemetry.WearPlacement
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Toggleable Anti-Loss Disconnect Alert.
 *
 * Fires a high-priority notification + vibration if Buds4 Pro disconnect unexpectedly
 * while they were NOT tucked inside the charging case, and saves the last-seen time & state.
 */
class AntiLossMonitor(
    private val context: Context,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val NOTIF_ID_ANTILOSS = 4301

        fun shouldTriggerDisconnectAlert(
            enabled: Boolean,
            wasConnected: Boolean,
            isNowConnected: Boolean,
            lastWearLeft: WearPlacement,
            lastWearRight: WearPlacement
        ): Boolean {
            if (!enabled || !wasConnected || isNowConnected) return false
            val bothInCase = lastWearLeft == WearPlacement.IN_CASE && lastWearRight == WearPlacement.IN_CASE
            return !bothInCase
        }
    }

    private var lastState: BudsTelemetryState? = null

    fun onTelemetryUpdated(current: BudsTelemetryState) {
        val prev = lastState
        lastState = current
        if (prev == null) return

        val cfg = prefs.settings.value
        val trigger = shouldTriggerDisconnectAlert(
            enabled = cfg.antiLossAlertEnabled,
            wasConnected = prev.isConnected,
            isNowConnected = current.isConnected,
            lastWearLeft = prev.wearLeft,
            lastWearRight = prev.wearRight
        )
        if (!trigger) return

        val now = System.currentTimeMillis()
        val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(now))
        val isArabic = Locale.getDefault().language == "ar"
        val batInfo = if (prev.combinedBatteryPercent >= 0) "${prev.combinedBatteryPercent}%" else "--"
        val summary = if (isArabic) {
            "انفصلت عند $timeText (البطارية $batInfo)"
        } else {
            "Disconnected at $timeText (Battery $batInfo)"
        }
        prefs.recordDisconnectEvent(now, summary)

        val title = if (isArabic) "تنبيه: انفصلت سماعة Buds4 Pro!" else "Alert: Buds4 Pro disconnected!"
        val body = if (isArabic) {
            "انفصلت السماعة خارج العلبة الساعة $timeText (البطارية $batInfo). تأكد من وجودها معك."
        } else {
            "Earbuds disconnected outside the case at $timeText (Battery $batInfo). Check that you didn't leave them behind."
        }
        notifyAndVibrate(title, body)
    }

    @SuppressLint("MissingPermission")
    private fun notifyAndVibrate(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(context, BudsApplication.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_tile_buds4)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID_ANTILOSS, notif)

        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 280), -1))
        }
    }
}
