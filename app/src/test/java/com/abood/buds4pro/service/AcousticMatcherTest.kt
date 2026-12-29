package com.abood.buds4pro.service

import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.CustomVoiceCommand
import com.abood.buds4pro.protocol.NoiseControlMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AcousticMatcherTest {

    private fun synthChirp(
        sampleRate: Int = 16000,
        durationSec: Double = 0.8,
        fStart: Double,
        fEnd: Double,
        amplitude: Double = 12000.0
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            // Envelope ramp to mimic spoken syllable contour
            val env = sin(PI * t)
            pcm[i] = (amplitude * env * (sin(phase) + 0.5 * sin(phase * 2.0))).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }

    @Test
    fun testSilenceRejectedByVadAndMatcher() {
        val silence = ShortArray(16000) { 0 }
        assertFalse(AcousticMatcher.hasSpeechEnergy(silence))

        val template = AcousticMatcher.extractFeatures(synthChirp(fStart = 350.0, fEnd = 900.0))
        val cmd = CustomVoiceCommand(
            id = "c1",
            phrase = "شغل العزل",
            languageTag = "ar",
            action = BudsAction.SetNoiseControl(NoiseControlMode.ANC),
            enabled = true,
            voiceTemplates = listOf(template)
        )
        assertNull(AcousticMatcher.match(silence, listOf(cmd)))
    }

    @Test
    fun testIdenticalAndSlightlyTimeStretchedSignalMatches() {
        val enrolled = synthChirp(durationSec = 0.8, fStart = 300.0, fEnd = 1100.0)
        val stretched = synthChirp(durationSec = 0.92, fStart = 310.0, fEnd = 1080.0)
        val template = AcousticMatcher.extractFeatures(enrolled)
        assertTrue(template.isNotEmpty())

        val cmd = CustomVoiceCommand(
            id = "c1",
            phrase = "شغل العزل",
            languageTag = "ar",
            action = BudsAction.SetNoiseControl(NoiseControlMode.ANC),
            enabled = true,
            voiceTemplates = listOf(template)
        )

        val matched = AcousticMatcher.match(stretched, listOf(cmd))
        assertNotNull(matched)
        assertEquals("c1", matched!!.id)
    }

    @Test
    fun testDistinctSpectralPatternRejected() {
        val enrolled = synthChirp(durationSec = 0.8, fStart = 280.0, fEnd = 600.0)
        val unrelated = synthChirp(durationSec = 0.8, fStart = 2800.0, fEnd = 4200.0)

        val cmd = CustomVoiceCommand(
            id = "c1",
            phrase = "شغل العزل",
            languageTag = "ar",
            action = BudsAction.SetNoiseControl(NoiseControlMode.ANC),
            enabled = true,
            voiceTemplates = listOf(AcousticMatcher.extractFeatures(enrolled))
        )

        val matched = AcousticMatcher.match(unrelated, listOf(cmd))
        assertNull(matched)
    }

    @Test
    fun testWearAndCallGatingEligibility() {
        assertTrue(SmartVoiceCommandEngine.shouldListen(enabled = true, isConnected = true, leftInEar = true, rightInEar = false, inCall = false))
        assertTrue(SmartVoiceCommandEngine.shouldListen(enabled = true, isConnected = true, leftInEar = false, rightInEar = true, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(enabled = true, isConnected = false, leftInEar = true, rightInEar = true, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(enabled = false, isConnected = true, leftInEar = true, rightInEar = true, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(enabled = true, isConnected = true, leftInEar = false, rightInEar = false, inCall = false))
        assertFalse(SmartVoiceCommandEngine.shouldListen(enabled = true, isConnected = true, leftInEar = true, rightInEar = true, inCall = true))
    }
}
