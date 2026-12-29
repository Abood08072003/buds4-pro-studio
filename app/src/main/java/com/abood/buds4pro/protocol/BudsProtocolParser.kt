package com.abood.buds4pro.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ParseResult(
    val state: BudsState,
    val event: BudsEvent? = null
)

/**
 * Parses incoming Samsung Galaxy Buds4 Pro RFCOMM frames into immutable BudsState updates
 * and discrete hardware events (Head Gestures 0xE7, Pinch & Hold Custom 0x93, ACK handshake).
 */
object BudsProtocolParser {

    fun parse(packet: BudsPacket, current: BudsState): ParseResult {
        val buf = ByteBuffer.wrap(packet.payload).order(ByteOrder.LITTLE_ENDIAN)
        return when (packet.msgId) {
            BudsMsgIds.STATUS_UPDATED -> parseStatusUpdate(buf, current)
            BudsMsgIds.EXTENDED_STATUS_UPDATED -> parseExtendedStatus(buf, current)
            BudsMsgIds.NOISE_CONTROLS_UPDATE, BudsMsgIds.NOISE_CONTROLS -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val mode = NoiseControlMode.fromWire(buf.get().toInt() and 0xFF)
                ParseResult(current.copy(noiseControlMode = mode))
            }
            BudsMsgIds.NOISE_REDUCTION_LEVEL -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val lvl = (buf.get().toInt() and 0xFF).coerceIn(0, 4)
                ParseResult(current.copy(ancLevel = lvl))
            }
            BudsMsgIds.AMBIENT_SOUND_LEVEL -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val lvl = (buf.get().toInt() and 0xFF).coerceIn(0, 4)
                ParseResult(current.copy(ambientLevel = lvl))
            }
            BudsMsgIds.ADAPTIVE_RESPONSE_LEVEL -> {
                if (buf.remaining() < 2) return ParseResult(current)
                buf.get()
                val lvl = (buf.get().toInt() and 0xFF).coerceIn(0, 4)
                ParseResult(current.copy(adaptiveResponseLevel = lvl))
            }
            BudsMsgIds.DETECT_CONVERSATIONS -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(voiceDetectEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.SET_SIREN_DETECT -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(sirenDetectEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.SET_ANC_WITH_ONE_EARBUD -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(ancWithOneEarbud = buf.get().toInt() == 1))
            }
            BudsMsgIds.EQUALIZER -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val preset = EqualizerPreset.fromWire(buf.get().toInt() and 0xFF)
                ParseResult(current.copy(eqPreset = preset))
            }
            BudsMsgIds.LOCK_TOUCHPAD -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val locked = buf.get().toInt() == 1
                ParseResult(current.copy(mediaControlsEnabled = !locked))
            }
            BudsMsgIds.SET_TOUCHPAD_OPTION -> {
                if (buf.remaining() < 2) return ParseResult(current)
                val left = PinchHoldPreset.fromWire(buf.get().toInt() and 0xFF)
                val right = PinchHoldPreset.fromWire(buf.get().toInt() and 0xFF)
                ParseResult(current.copy(pinchHoldLeft = left, pinchHoldRight = right))
            }
            BudsMsgIds.TOUCH_AND_HOLD_EVENT -> {
                if (buf.remaining() < 1) return ParseResult(current)
                val side = buf.get().toInt() and 0xFF
                val stateOption = if (buf.remaining() >= 1) buf.get().toInt() and 0xFF else 0
                ParseResult(current, BudsEvent.TouchAndHoldCustom(side, stateOption))
            }
            BudsMsgIds.HEAD_GESTURE -> parseHeadGesture(buf, packet.isResponse, current)
            BudsMsgIds.SET_HOT_COMMAND -> {
                if (buf.remaining() < 2) return ParseResult(current)
                val subId = buf.get().toInt() and 0xFF
                val value = buf.get().toInt() and 0xFF
                if (subId == 1) {
                    ParseResult(current.copy(builtInVoiceCommandsEnabled = value == 1))
                } else {
                    ParseResult(current)
                }
            }
            BudsMsgIds.GAME_MODE -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(gamingModeEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.SET_SIDETONE -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(sidetoneEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.IN_EAR_CALL_ROUTING -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(inEarCallRouting = buf.get().toInt() == 1))
            }
            BudsMsgIds.EXTRA_CLEAR_SOUND_CALL -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(superClearCallEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.PAUSE_MEDIA_WHEN_ONE_REMOVED -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(pauseMediaWhenRemoved = buf.get().toInt() == 1))
            }
            BudsMsgIds.SEAMLESS_CONNECTION -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(seamlessConnection = buf.get().toInt() == 1))
            }
            BudsMsgIds.ADAPTIVE_EQ_CONTROL -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(adjustSoundToFit = buf.get().toInt() == 1))
            }
            BudsMsgIds.NECK_STRETCH -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(neckStretchEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.HEARING_ENHANCEMENTS -> {
                if (buf.remaining() < 1) return ParseResult(current)
                ParseResult(current.copy(hearingEnhancementsEnabled = buf.get().toInt() == 1))
            }
            BudsMsgIds.FIT_TEST_RESULT -> {
                if (buf.remaining() < 2) return ParseResult(current)
                val l = if ((buf.get().toInt() and 0xFF) == 1) FitTestResult.GOOD_FIT else FitTestResult.POOR_FIT
                val r = if ((buf.get().toInt() and 0xFF) == 1) FitTestResult.GOOD_FIT else FitTestResult.POOR_FIT
                ParseResult(current.copy(fitTestLeft = l, fitTestRight = r))
            }
            BudsMsgIds.FIND_MY_EARBUDS_STOP -> {
                ParseResult(current.copy(findMyBudsActive = false))
            }
            BudsMsgIds.DEBUG_SERIAL_NUMBER -> {
                if (buf.remaining() >= 22) {
                    val leftBytes = ByteArray(11)
                    val rightBytes = ByteArray(11)
                    buf.get(leftBytes)
                    buf.get(rightBytes)
                    val lStr = String(leftBytes).trim('\u0000', ' ')
                    val rStr = String(rightBytes).trim('\u0000', ' ')
                    ParseResult(current.copy(leftSerial = lStr.ifEmpty { "—" }, rightSerial = rStr.ifEmpty { "—" }))
                } else {
                    ParseResult(current)
                }
            }
            BudsMsgIds.DEBUG_VERSION -> {
                if (buf.remaining() >= 4) {
                    val raw = ByteArray(buf.remaining())
                    buf.get(raw)
                    val text = raw.filter { it in 32..126 }.map { it.toInt().toChar() }.joinToString("").trim()
                    if (text.isNotEmpty()) ParseResult(current.copy(firmwareVersion = text))
                    else ParseResult(current)
                } else {
                    ParseResult(current)
                }
            }
            else -> ParseResult(current)
        }
    }

    private fun parseStatusUpdate(buf: ByteBuffer, current: BudsState): ParseResult {
        // Verified byte schema from fr4 (0x60):
        // [0] rev, [1] batL, [2] batR, [3] coupled, [4] primary, [5] placement (hi=L, lo=R), [6] batCase, [7] chargingMask
        if (buf.remaining() < 7) return ParseResult(current)
        buf.get() // revision
        val rawBatL = buf.get().toInt() and 0xFF
        val rawBatR = buf.get().toInt() and 0xFF
        buf.get() // coupled
        buf.get() // primary
        val placement = buf.get().toInt() and 0xFF
        val rawBatCase = buf.get().toInt() and 0xFF
        val chargingMask = if (buf.remaining() >= 1) buf.get().toInt() and 0xFF else 0

        val batL = if (rawBatL in 0..100) rawBatL else current.batteryLeft
        val batR = if (rawBatR in 0..100) rawBatR else current.batteryRight
        val batCase = if (rawBatCase in 0..100) rawBatCase else current.batteryCase
        val wearL = WearState.fromWire((placement ushr 4) and 0x0F)
        val wearR = WearState.fromWire(placement and 0x0F)

        return ParseResult(
            current.copy(
                batteryLeft = batL,
                batteryRight = batR,
                batteryCase = batCase,
                wearLeft = wearL,
                wearRight = wearR,
                chargingCase = (chargingMask and 0x01) != 0,
                chargingLeft = (chargingMask and 0x04) != 0,
                chargingRight = (chargingMask and 0x08) != 0
            )
        )
    }

    private fun parseExtendedStatus(buf: ByteBuffer, current: BudsState): ParseResult {
        // Extended status 0x61 shares core header bytes: rev, earType, batL, batR, coupled, primary, placement, batCase...
        if (buf.remaining() < 8) return ParseResult(current, BudsEvent.ExtendedStatusNeedsAck)
        buf.get() // revision
        buf.get() // earType
        val rawBatL = buf.get().toInt() and 0xFF
        val rawBatR = buf.get().toInt() and 0xFF
        buf.get() // coupled
        buf.get() // primary
        val placement = buf.get().toInt() and 0xFF
        val rawBatCase = buf.get().toInt() and 0xFF

        var updated = current.copy(
            batteryLeft = if (rawBatL in 0..100) rawBatL else current.batteryLeft,
            batteryRight = if (rawBatR in 0..100) rawBatR else current.batteryRight,
            batteryCase = if (rawBatCase in 0..100) rawBatCase else current.batteryCase,
            wearLeft = WearState.fromWire((placement ushr 4) and 0x0F),
            wearRight = WearState.fromWire(placement and 0x0F)
        )

        // Safely parse additional known extended status fields if payload length permits
        if (buf.remaining() >= 4) {
            val eqByte = buf.get().toInt() and 0xFF
            if (eqByte in 0..6) {
                updated = updated.copy(eqPreset = EqualizerPreset.fromWire(eqByte))
            }
        }
        return ParseResult(updated, BudsEvent.ExtendedStatusNeedsAck)
    }

    private fun parseHeadGesture(buf: ByteBuffer, isResponse: Boolean, current: BudsState): ParseResult {
        if (buf.remaining() < 1) return ParseResult(current)
        val b = buf.get().toInt() and 0xFF
        return if (isResponse) {
            // Status confirmation bitfield (bit0=active, bit1=mode, bit2=registered)
            ParseResult(
                current.copy(
                    headGestureEnabled = (b and 0x01) != 0,
                    headGestureMode = (b ushr 1) and 0x01,
                    headGestureRegistered = (b and 0x04) != 0
                )
            )
        } else {
            // Live hardware nod/shake event (0 = Positive/Nod, 1 = Negative/Shake)
            if (b == 0 || b == 1) {
                val positive = (b == 0)
                ParseResult(
                    current.copy(
                        lastHeadGesturePositive = positive,
                        lastHeadGestureTimestamp = System.currentTimeMillis()
                    ),
                    BudsEvent.HeadGesture(positive)
                )
            } else {
                ParseResult(current)
            }
        }
    }
}
