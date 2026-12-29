package com.abood.buds4pro

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.service.AntiLossMonitor
import com.abood.buds4pro.service.BudsActionExecutor
import com.abood.buds4pro.service.PerAppVolumeController
import com.abood.buds4pro.service.SmartBatteryAlerts
import com.abood.buds4pro.service.SmartVoiceCommandEngine
import com.abood.buds4pro.service.WearAudioRouter
import com.abood.buds4pro.telemetry.BudsSmepMonitor

class BudsApplication : Application() {
    companion object {
        const val CHANNEL_CONNECTION = "buds4_companion_status"
        const val CHANNEL_ALERTS = "buds4_companion_alerts"

        lateinit var instance: BudsApplication
            private set
    }

    lateinit var preferences: BudsPreferencesRepository
        private set
    lateinit var smepMonitor: BudsSmepMonitor
        private set
    lateinit var audioRouter: WearAudioRouter
        private set
    lateinit var actionExecutor: BudsActionExecutor
        private set
    lateinit var voiceEngine: SmartVoiceCommandEngine
        private set
    lateinit var batteryAlerts: SmartBatteryAlerts
        private set
    lateinit var perAppVolume: PerAppVolumeController
        private set
    lateinit var antiLossMonitor: AntiLossMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()

        preferences = BudsPreferencesRepository(this)
        smepMonitor = BudsSmepMonitor(this, preferences)
        audioRouter = WearAudioRouter(this, preferences)
        actionExecutor = BudsActionExecutor(this, smepMonitor, audioRouter, preferences)
        voiceEngine = SmartVoiceCommandEngine(this, preferences, actionExecutor)
        batteryAlerts = SmartBatteryAlerts(this, preferences) { text ->
            actionExecutor.speak(text)
        }
        perAppVolume = PerAppVolumeController(this, preferences)
        antiLossMonitor = AntiLossMonitor(this, preferences)
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val conn = NotificationChannel(
            CHANNEL_CONNECTION,
            "Buds4 Pro+ Companion",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Tracks battery usage, wear-based audio routing, and smart controls alongside the official Buds app"
            setShowBadge(false)
        }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            "Buds4 Pro+ Smart Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Low battery, full charge, imbalance, and anti-loss disconnect alerts"
        }
        nm.createNotificationChannel(conn)
        nm.createNotificationChannel(alerts)
    }
}
