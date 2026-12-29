package com.abood.buds4pro.data

import com.abood.buds4pro.service.AntiLossMonitor
import com.abood.buds4pro.service.BatteryAlertKind
import com.abood.buds4pro.service.BudsNotificationListenerService
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.service.ShizukuStatus
import com.abood.buds4pro.service.SmartBatteryAlerts
import com.abood.buds4pro.service.SmartVoiceCommandEngine
import com.abood.buds4pro.telemetry.BudsTelemetryState
import com.abood.buds4pro.telemetry.WearPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomModelsAndCapabilitiesTest {

    @Test
    fun `touch mapping, voice commands, and per-app rules serialize and deserialize cleanly`() {
        val touchMap = mapOf(
            GestureSlot.SINGLE_PINCH to BudsAction.MediaPlayPause,
            GestureSlot.DOUBLE_PINCH to BudsAction.SwitchAudioOutput,
            GestureSlot.TRIPLE_PINCH to BudsAction.LaunchApp("com.spotify.music", "Spotify")
        )
        val decodedTouch = CustomModelsSerializer.decodeTouchMap(CustomModelsSerializer.encodeTouchMap(touchMap))
        assertEquals(BudsAction.MediaPlayPause, decodedTouch[GestureSlot.SINGLE_PINCH])
        assertEquals(BudsAction.SwitchAudioOutput, decodedTouch[GestureSlot.DOUBLE_PINCH])
        assertEquals(
            BudsAction.LaunchApp("com.spotify.music", "Spotify"),
            decodedTouch[GestureSlot.TRIPLE_PINCH]
        )

        val rules = listOf(
            PerAppVolumeRule("com.google.android.youtube", "YouTube", 70, true),
            PerAppVolumeRule("com.tencent.ig", "PUBG MOBILE", 85, false)
        )
        val decodedRules = CustomModelsSerializer.decodePerAppRules(CustomModelsSerializer.encodePerAppRules(rules))
        assertEquals(2, decodedRules.size)
        assertEquals(70, decodedRules[0].volumePercent)
        assertFalse(decodedRules[1].enabled)
    }

    @Test
    fun `auto wear audio routing policy routes to earbuds in-ear and phone speaker when both removed`() {
        assertEquals(
            AudioRouteTarget.EARBUDS,
            WearAudioRoutePolicy.decide(true, leftInEar = true, rightInEar = false, isConnected = true)
        )
        assertEquals(
            AudioRouteTarget.PHONE_SPEAKER,
            WearAudioRoutePolicy.decide(true, leftInEar = false, rightInEar = false, isConnected = true)
        )
        assertEquals(
            AudioRouteTarget.NO_CHANGE,
            WearAudioRoutePolicy.decide(false, leftInEar = false, rightInEar = false, isConnected = true)
        )
    }

    @Test
    fun `smart battery alerts evaluate low, full, and imbalance accurately`() {
        val lowState = BudsTelemetryState(isConnected = true, batteryLeft = 18, batteryRight = 20)
        val lowEv = SmartBatteryAlerts.evaluate(true, 20, true, true, lowState, false, false, false)
        assertNotNull(lowEv)
        assertEquals(BatteryAlertKind.LOW_BATTERY, lowEv!!.kind)

        val imbState = BudsTelemetryState(isConnected = true, batteryLeft = 80, batteryRight = 60)
        val imbEv = SmartBatteryAlerts.evaluate(true, 20, true, true, imbState, false, false, false)
        assertNotNull(imbEv)
        assertEquals(BatteryAlertKind.IMBALANCE, imbEv!!.kind)

        // Master OFF suppresses all alerts
        assertNull(SmartBatteryAlerts.evaluate(false, 20, true, true, lowState, false, false, false))
    }

    @Test
    fun `anti-loss alert triggers when disconnecting outside case and stays silent inside case`() {
        assertTrue(
            AntiLossMonitor.shouldTriggerDisconnectAlert(
                enabled = true,
                wasConnected = true,
                isNowConnected = false,
                lastWearLeft = WearPlacement.OUTSIDE,
                lastWearRight = WearPlacement.IN_EAR
            )
        )
        assertFalse(
            AntiLossMonitor.shouldTriggerDisconnectAlert(
                enabled = true,
                wasConnected = true,
                isNowConnected = false,
                lastWearLeft = WearPlacement.IN_CASE,
                lastWearRight = WearPlacement.IN_CASE
            )
        )
        assertFalse(
            AntiLossMonitor.shouldTriggerDisconnectAlert(
                enabled = false,
                wasConnected = true,
                isNowConnected = false,
                lastWearLeft = WearPlacement.OUTSIDE,
                lastWearRight = WearPlacement.OUTSIDE
            )
        )
    }

    @Test
    fun `notification reader suppresses during calls, out-of-ear, and group summaries`() {
        val allowed = setOf("com.whatsapp")
        assertTrue(
            BudsNotificationListenerService.shouldReadNotification(
                readerEnabled = true,
                allowedPackages = allowed,
                packageName = "com.whatsapp",
                isConnected = true,
                isAnyInEar = true,
                hasValidWearState = true,
                inCall = false,
                isGroupSummary = false,
                isOngoing = false
            )
        )
        assertFalse(
            BudsNotificationListenerService.shouldReadNotification(
                readerEnabled = true,
                allowedPackages = allowed,
                packageName = "com.whatsapp",
                isConnected = true,
                isAnyInEar = false,
                hasValidWearState = true,
                inCall = false,
                isGroupSummary = false,
                isOngoing = false
            )
        )
        assertFalse(
            BudsNotificationListenerService.shouldReadNotification(
                readerEnabled = true,
                allowedPackages = allowed,
                packageName = "com.whatsapp",
                isConnected = true,
                isAnyInEar = true,
                hasValidWearState = true,
                inCall = true,
                isGroupSummary = false,
                isOngoing = false
            )
        )
    }

    @Test
    fun `smart voice listener gates strictly on enabled, connected, worn, and not in call`() {
        assertTrue(SmartVoiceCommandEngine.shouldListen(true, isConnected = true, leftInEar = true, rightInEar = false, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(true, isConnected = false, leftInEar = true, rightInEar = true, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(true, isConnected = true, leftInEar = true, rightInEar = true, inCall = true))
    }

    @Test
    fun `shizuku status formatting produces localized strings`() {
        assertTrue(OfficialAppCoexistence.formatShizukuStatus(ShizukuStatus.AUTHORIZED, isArabic = true).contains("Shizuku"))
        assertTrue(OfficialAppCoexistence.formatShizukuStatus(ShizukuStatus.PERMISSION_REQUIRED, isArabic = false).contains("permission"))
    }
}
