package com.abood.buds4pro.data

import com.abood.buds4pro.protocol.NoiseControlMode
import com.abood.buds4pro.service.DeviceCapabilityDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomModelsAndCapabilitiesTest {

    @Test
    fun testArabicNormalizationHandlesHamzaTaMarbutaDiacritics() {
        val a = ArabicNormalizer.normalize("أَوْقِف الموسيقى")
        val b = ArabicNormalizer.normalize("اوقف الموسيقي")
        assertEquals(a, b)

        val c = ArabicNormalizer.normalize("شغّل العزل النشط!")
        val d = ArabicNormalizer.normalize("شغل العزل النشط")
        assertEquals(c, d)

        val e = ArabicNormalizer.normalize("الإضاءة")
        val f = ArabicNormalizer.normalize("الاضاءه")
        assertEquals(e, f)
    }

    @Test
    fun testCustomTouchAndVoiceJsonRoundTrip() {
        val touchMap = mapOf(
            GestureSlot.SINGLE_PINCH to BudsAction.CycleNoiseControl,
            GestureSlot.DOUBLE_PINCH to BudsAction.SetNoiseControl(NoiseControlMode.ANC),
            GestureSlot.PINCH_HOLD_LEFT to BudsAction.LaunchApp("com.google.android.youtube", "YouTube"),
            GestureSlot.PINCH_HOLD_RIGHT to BudsAction.SpeakBattery
        )
        val encodedTouch = CustomModelsSerializer.encodeTouchMap(touchMap)
        val decodedTouch = CustomModelsSerializer.decodeTouchMap(encodedTouch)
        assertEquals(touchMap, decodedTouch)

        val commands = listOf(
            CustomVoiceCommand(
                id = "cmd-1",
                phrase = "شغل العزل",
                languageTag = "ar",
                action = BudsAction.SetNoiseControl(NoiseControlMode.ANC),
                enabled = true,
                voiceTemplates = listOf(listOf(floatArrayOf(0.1f, 0.2f, 0.3f), floatArrayOf(0.4f, 0.5f, 0.6f)))
            ),
            CustomVoiceCommand(
                id = "cmd-2",
                phrase = "Gaming mode",
                languageTag = "en",
                action = BudsAction.ToggleGamingMode,
                enabled = false,
                voiceTemplates = emptyList()
            )
        )
        val encodedCmds = CustomModelsSerializer.encodeVoiceCommands(commands)
        val decodedCmds = CustomModelsSerializer.decodeVoiceCommands(encodedCmds)
        assertEquals(2, decodedCmds.size)
        assertEquals("شغل العزل", decodedCmds[0].phrase)
        assertEquals(BudsAction.SetNoiseControl(NoiseControlMode.ANC), decodedCmds[0].action)
        assertEquals(1, decodedCmds[0].voiceTemplates.size)
        assertEquals(2, decodedCmds[0].voiceTemplates[0].size)
        assertEquals(0.4f, decodedCmds[0].voiceTemplates[0][1][0], 0.001f)
        assertEquals(false, decodedCmds[1].enabled)
    }

    @Test
    fun testDynamicCapabilityGatingS21UltraVsS23Plus() {
        val s21Caps = DeviceCapabilityDetector.evaluate(
            model = "SM-G998U",
            oneUiVersion = 70000,
            leAudioSupported = false
        )
        assertFalse(s21Caps.supportsUhq96k)
        assertFalse(s21Caps.supportsLeAudioAuracast)
        assertTrue(s21Caps.uhqReason.isNotBlank())
        assertTrue(s21Caps.leAudioReason.isNotBlank())

        val s23Caps = DeviceCapabilityDetector.evaluate(
            model = "SM-S918B",
            oneUiVersion = 70000,
            leAudioSupported = true
        )
        assertTrue(s23Caps.supportsUhq96k)
        assertTrue(s23Caps.supportsLeAudioAuracast)
        assertTrue(s23Caps.supportsSuperWideband)

        val s25Caps = DeviceCapabilityDetector.evaluate(
            model = "SM-S938B",
            oneUiVersion = 80500,
            leAudioSupported = true
        )
        assertTrue(s25Caps.supportsUhq96k)
        assertTrue(s25Caps.supportsLeAudioAuracast)
    }

    @Test
    fun testWearBasedAudioRouteEligibility() {
        assertEquals(
            AudioRouteTarget.EARBUDS,
            WearAudioRoutePolicy.decide(autoRouteEnabled = true, leftInEar = true, rightInEar = false, isConnected = true)
        )
        assertEquals(
            AudioRouteTarget.PHONE_SPEAKER,
            WearAudioRoutePolicy.decide(autoRouteEnabled = true, leftInEar = false, rightInEar = false, isConnected = true)
        )
        assertEquals(
            AudioRouteTarget.NO_CHANGE,
            WearAudioRoutePolicy.decide(autoRouteEnabled = false, leftInEar = false, rightInEar = false, isConnected = true)
        )
        assertEquals(
            AudioRouteTarget.NO_CHANGE,
            WearAudioRoutePolicy.decide(autoRouteEnabled = true, leftInEar = false, rightInEar = false, isConnected = false)
        )
    }

    @Test
    fun testMalformedVoiceCommandEntryDoesNotWipeValidEntries() {
        val brokenJson = """
            [
              {"id":"good-1","phrase":"شغل العزل","lang":"ar","enabled":true,"action":{"type":"cycle_nc"}},
              {"bad_entry_missing_id": 123},
              {"id":"good-2","phrase":"Gaming","lang":"en","enabled":true,"action":{"type":"gaming_mode"}}
            ]
        """.trimIndent()
        val decoded = CustomModelsSerializer.decodeVoiceCommands(brokenJson)
        assertEquals(2, decoded.size)
        assertEquals("good-1", decoded[0].id)
        assertEquals("good-2", decoded[1].id)
    }

    @Test
    fun testNotificationActionKeywordMatchingPreventsFalsePositives() {
        // Must NOT match "Send message" on decline or "غفوة" (Snooze) on dismiss alarm
        assertFalse(com.abood.buds4pro.service.BudsNotificationListenerService.matchesCallAction("Send message", accept = false))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesCallAction("Decline", accept = false))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesCallAction("End call", accept = false))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesCallAction("رفض المكالمة", accept = false))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesCallAction("Answer", accept = true))
        assertFalse(com.abood.buds4pro.service.BudsNotificationListenerService.matchesDismissAlarmAction("غفوة"))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesDismissAlarmAction("إيقاف المنبه"))
        assertTrue(com.abood.buds4pro.service.BudsNotificationListenerService.matchesDismissAlarmAction("Dismiss"))
    }

    @Test
    fun testShizukuStatusFormattingCoversAllStates() {
        val authEn = com.abood.buds4pro.service.OfficialAppCoexistence.formatShizukuStatus(
            com.abood.buds4pro.service.ShizukuStatus.AUTHORIZED, isArabic = false
        )
        val reqAr = com.abood.buds4pro.service.OfficialAppCoexistence.formatShizukuStatus(
            com.abood.buds4pro.service.ShizukuStatus.PERMISSION_REQUIRED, isArabic = true
        )
        val downEn = com.abood.buds4pro.service.OfficialAppCoexistence.formatShizukuStatus(
            com.abood.buds4pro.service.ShizukuStatus.NOT_RUNNING, isArabic = false
        )
        assertTrue(authEn.contains("authorized", ignoreCase = true))
        assertTrue(reqAr.contains("Shizuku"))
        assertTrue(downEn.contains("Start Shizuku", ignoreCase = true))
    }
}
