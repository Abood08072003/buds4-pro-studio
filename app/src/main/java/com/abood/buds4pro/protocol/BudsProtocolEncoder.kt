package com.abood.buds4pro.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Encodes verified Samsung Galaxy Buds4 Pro RFCOMM command packets.
 */
object BudsProtocolEncoder {

    fun extendedStatusAck(oneUi8Plus: Boolean = true): BudsPacket {
        val payload = if (oneUi8Plus) {
            // Matches Ler4 extended ACK when One UI >= 8.0 (0x13880)
            ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                .put(0x00.toByte())
                .put(0x01.toByte())
                .putShort(0)
                .put(0x00.toByte())
                .putShort(1)
                .put(0x01.toByte())
                .array()
        } else {
            byteArrayOf(0x00)
        }
        return BudsPacket(BudsMsgIds.EXTENDED_STATUS_UPDATED, payload, isResponse = true)
    }

    fun requestVersion(): BudsPacket = BudsPacket(BudsMsgIds.DEBUG_VERSION)
    fun requestSerialNumbers(): BudsPacket = BudsPacket(BudsMsgIds.DEBUG_SERIAL_NUMBER)
    fun requestCradleSerial(): BudsPacket = BudsPacket(BudsMsgIds.CRADLE_SERIAL_NUMBER)
    fun requestFeatureInfo(): BudsPacket = BudsPacket(BudsMsgIds.FEATURE_INFO)
    fun requestMultipointInfo(): BudsPacket = BudsPacket(BudsMsgIds.MULTIPOINT_INFO)

    fun setManagerInfo(sdkInt: Int, isSamsungDevice: Boolean = true): BudsPacket {
        val clientType: Byte = if (isSamsungDevice) 0x01 else 0x02
        return BudsPacket(
            BudsMsgIds.MANAGER_INFO,
            byteArrayOf(0x01, clientType, sdkInt.toByte())
        )
    }

    fun setNoiseControl(mode: NoiseControlMode): BudsPacket =
        BudsPacket(BudsMsgIds.NOISE_CONTROLS, byteArrayOf(mode.wireValue))

    fun setAncLevel(level: Int): BudsPacket =
        BudsPacket(BudsMsgIds.NOISE_REDUCTION_LEVEL, byteArrayOf(level.coerceIn(0, 4).toByte()))

    fun setAmbientLevel(level: Int): BudsPacket =
        BudsPacket(BudsMsgIds.AMBIENT_SOUND_LEVEL, byteArrayOf(level.coerceIn(0, 4).toByte()))

    fun setAdaptiveResponseLevel(level: Int): BudsPacket =
        BudsPacket(BudsMsgIds.ADAPTIVE_RESPONSE_LEVEL, byteArrayOf(0x01, level.coerceIn(0, 4).toByte()))

    fun setVoiceDetect(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.DETECT_CONVERSATIONS, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setVoiceDetectTimeout(seconds: Int): BudsPacket {
        val code: Byte = when {
            seconds <= 5 -> 0x00
            seconds <= 10 -> 0x01
            else -> 0x02
        }
        return BudsPacket(BudsMsgIds.DETECT_CONVERSATIONS_DURATION, byteArrayOf(code))
    }

    fun setSirenDetect(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.SET_SIREN_DETECT, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setAncWithOneEarbud(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.SET_ANC_WITH_ONE_EARBUD, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setLockTouchpad(locked: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.LOCK_TOUCHPAD, byteArrayOf(if (locked) 0x01 else 0x00))

    fun setTouchpadOption(left: PinchHoldPreset, right: PinchHoldPreset): BudsPacket =
        BudsPacket(BudsMsgIds.SET_TOUCHPAD_OPTION, byteArrayOf(left.wireValue, right.wireValue))

    /**
     * Verified against Lir4;-><init>(IZZ)V:
     * msgId = 0xE7, 1-byte bitfield:
     *   bit 0 (0x01) = active
     *   bit 1 (0x02) = (mode == 1)
     *   bit 2 (0x04) = registered
     */
    fun setHeadGesture(active: Boolean, mode: Int = 0, registered: Boolean = true): BudsPacket {
        var bits = if (active) 0x01 else 0x00
        if (mode == 1) bits = bits or 0x02
        if (registered) bits = bits or 0x04
        return BudsPacket(BudsMsgIds.HEAD_GESTURE, byteArrayOf(bits.toByte()))
    }

    /**
     * Verified against MsgSetHotCommand (0x64): subId=0x01, value=0x01/0x00
     */
    fun setHotCommand(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.SET_HOT_COMMAND, byteArrayOf(0x01, if (enabled) 0x01 else 0x00))

    fun setEqualizerPreset(preset: EqualizerPreset): BudsPacket =
        BudsPacket(BudsMsgIds.EQUALIZER, byteArrayOf(preset.wireValue))

    fun setCustomEqualizer(bands9: List<Int>): BudsPacket {
        val bytes = ByteArray(9) { i ->
            (bands9.getOrElse(i) { 0 }).coerceIn(-10, 10).toByte()
        }
        return BudsPacket(BudsMsgIds.SET_CUSTOM_EQUALIZER, bytes)
    }

    fun setGamingMode(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.GAME_MODE, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setSidetone(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.SET_SIDETONE, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setInEarCallRouting(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.IN_EAR_CALL_ROUTING, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setExtraClearCall(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.EXTRA_CLEAR_SOUND_CALL, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setPauseMediaWhenRemoved(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.PAUSE_MEDIA_WHEN_ONE_REMOVED, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setSeamlessConnection(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.SEAMLESS_CONNECTION, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setAdjustSoundToFit(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.ADAPTIVE_EQ_CONTROL, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setBoostLoudness(boostDialogue: Boolean, loudnessNorm: Boolean): BudsPacket =
        BudsPacket(
            BudsMsgIds.SET_BOOST_LOUDNESS,
            byteArrayOf(if (boostDialogue) 0x01 else 0x00, if (loudnessNorm) 0x01 else 0x00)
        )

    fun setNeckStretch(enabled: Boolean): BudsPacket =
        BudsPacket(BudsMsgIds.NECK_STRETCH, byteArrayOf(if (enabled) 0x01 else 0x00))

    fun setHearingEnhancements(enabled: Boolean, balance: Int = 0): BudsPacket =
        BudsPacket(
            BudsMsgIds.HEARING_ENHANCEMENTS,
            byteArrayOf(if (enabled) 0x01 else 0x00, (balance.coerceIn(-16, 16) + 16).toByte())
        )

    fun startFitTest(): BudsPacket =
        BudsPacket(BudsMsgIds.FIT_TEST_RESULT, byteArrayOf(0x01))

    fun setFindMyEarbuds(active: Boolean): BudsPacket =
        BudsPacket(if (active) BudsMsgIds.FIND_MY_EARBUDS_START else BudsMsgIds.FIND_MY_EARBUDS_STOP)

    fun setFindMyEarbudsMute(muteLeft: Boolean, muteRight: Boolean): BudsPacket =
        BudsPacket(
            BudsMsgIds.MUTE_EARBUD,
            byteArrayOf(if (muteLeft) 0x01 else 0x00, if (muteRight) 0x01 else 0x00)
        )
}
