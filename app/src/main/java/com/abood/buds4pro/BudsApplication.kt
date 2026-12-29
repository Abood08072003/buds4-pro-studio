package com.abood.buds4pro

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.service.BudsActionExecutor
import com.abood.buds4pro.service.HeadGestureActionHandler
import com.abood.buds4pro.service.SmartVoiceCommandEngine

class BudsApplication : Application() {
    companion object {
        const val CHANNEL_CONNECTION = "buds4_connection"
        const val CHANNEL_ALERTS = "buds4_alerts"

        lateinit var instance: BudsApplication
            private set
    }

    lateinit var preferences: BudsPreferencesRepository
        private set
    lateinit var rfcomm: BudsRfcommClient
        private set
    lateinit var actionExecutor: BudsActionExecutor
        private set
    lateinit var voiceEngine: SmartVoiceCommandEngine
        private set
    lateinit var headGestureHandler: HeadGestureActionHandler
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()

        preferences = BudsPreferencesRepository(this)
        rfcomm = BudsRfcommClient()
        actionExecutor = BudsActionExecutor(this, rfcomm, preferences)
        voiceEngine = SmartVoiceCommandEngine(this, preferences, actionExecutor)
        headGestureHandler = HeadGestureActionHandler(this, preferences, actionExecutor)
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val conn = NotificationChannel(
            CHANNEL_CONNECTION,
            "Buds4 Pro Connection",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Maintains RFCOMM link, Head Gestures, and Smart In-Ear controls"
            setShowBadge(false)
        }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            "Buds4 Pro Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(conn)
        nm.createNotificationChannel(alerts)
    }
}
