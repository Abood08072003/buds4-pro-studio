package com.abood.buds4pro.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudsProtocolTest {

    @Test
    fun testCrc16KnownVector() {
        // CRC16-CCITT (init=0x0000, poly=0x1021) matching Samsung Buds Lf30;->a
        val data = byteArrayOf(0x78.toByte(), 0x01.toByte())
        val crc = BudsCrc16.compute(data)
        // Compute reference bit-by-bit
        var expected = 0
        for (b in data) {
            expected = expected xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                expected = if ((expected and 0x8000) != 0) {
                    ((expected shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (expected shl 1) and 0xFFFF
                }
            }
        }
        assertEquals(expected, crc)
    }

    @Test
    fun testPacketRoundTripFramingWithFlags() {
        val original = BudsPacket(
            msgId = BudsMsgIds.EXTENDED_STATUS_UPDATED,
            payload = byteArrayOf(0x00, 0x01, 0x02),
            isResponse = true,
            isFragment = false
        )
        val raw = original.toBytes()
        assertEquals(0xFD.toByte(), raw[0])
        assertEquals(0xDD.toByte(), raw.last())
        // length = payload(3) + 3 = 6; isResponse sets bit 0x10 in byte 2
        assertEquals(0x06.toByte(), raw[1])
        assertEquals(0x10.toByte(), raw[2])
        assertEquals(BudsMsgIds.EXTENDED_STATUS_UPDATED, raw[3])

        val decoder = BudsPacketStreamDecoder()
        val parsed = decoder.feed(raw)
        assertEquals(1, parsed.size)
        assertEquals(original.msgId, parsed[0].msgId)
        assertTrue(parsed[0].isResponse)
        assertFalse(parsed[0].isFragment)
        assertArrayEquals(original.payload, parsed[0].payload)
    }

    @Test
    fun testStreamDecoderHandlesSplitReadsLeadingGarbageAndBadCrc() {
        val good1 = BudsProtocolEncoder.setNoiseControl(NoiseControlMode.ANC).toBytes()
        val corrupted = BudsProtocolEncoder.setAncLevel(3).toBytes().also {
            it[it.size - 2] = (it[it.size - 2].toInt() xor 0xFF).toByte() // corrupt CRC
        }
        val good2 = BudsProtocolEncoder.setGamingMode(true).toBytes()

        val garbage = byteArrayOf(0x11, 0x22, 0x33)
        val stream = garbage + good1 + corrupted + good2

        val decoder = BudsPacketStreamDecoder()
        val results = mutableListOf<BudsPacket>()
        // Feed 3 bytes at a time to simulate fragmented Bluetooth RFCOMM reads
        var offset = 0
        while (offset < stream.size) {
            val end = minOf(offset + 3, stream.size)
            results += decoder.feed(stream.copyOfRange(offset, end))
            offset = end
        }

        assertEquals(2, results.size)
        assertEquals(BudsMsgIds.NOISE_CONTROLS, results[0].msgId)
        assertEquals(BudsMsgIds.GAME_MODE, results[1].msgId)
    }

    @Test
    fun testHeadGestureEncodeDecode() {
        // Verified against Lir4;-><init>(IZZ): 0xE7 with bit0=active, bit1=(mode==1), bit2=registered
        val pkt = BudsProtocolEncoder.setHeadGesture(active = true, mode = 1, registered = true)
        assertEquals(BudsMsgIds.HEAD_GESTURE, pkt.msgId)
        assertEquals(1, pkt.payload.size)
        assertEquals(0x07.toByte(), pkt.payload[0])

        val pktOff = BudsProtocolEncoder.setHeadGesture(active = false, mode = 0, registered = false)
        assertEquals(0x00.toByte(), pktOff.payload[0])

        // Incoming 0xE7: 0 -> Positive (Nod Yes), 1 -> Negative (Shake No)
        val resYes = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.HEAD_GESTURE, byteArrayOf(0x00)),
            BudsState()
        )
        assertTrue(resYes.event is BudsEvent.HeadGesture && (resYes.event as BudsEvent.HeadGesture).positive)

        val resNo = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.HEAD_GESTURE, byteArrayOf(0x01)),
            BudsState()
        )
        assertTrue(resNo.event is BudsEvent.HeadGesture && !(resNo.event as BudsEvent.HeadGesture).positive)
    }

    @Test
    fun testTouchAndHoldCustom0x93Event() {
        val res = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.TOUCH_AND_HOLD_EVENT, byteArrayOf(0x02, 0x05)),
            BudsState()
        )
        val ev = res.event as? BudsEvent.TouchAndHoldCustom
        assertNotNull(ev)
        assertEquals(2, ev!!.side)
        assertEquals(5, ev.stateOption)
    }

    @Test
    fun testStatusUpdate0x60BatteryAndWearParsing() {
        // revision=1, batL=88, batR=92, coupled=1, primary=1, placement=0x12 (L=1 in-ear, R=2 outside), case=75, charging=0x01
        val payload = byteArrayOf(1, 88, 92, 1, 1, 0x12, 75, 0x01)
        val res = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.STATUS_UPDATED, payload),
            BudsState()
        )
        assertEquals(88, res.state.batteryLeft)
        assertEquals(92, res.state.batteryRight)
        assertEquals(75, res.state.batteryCase)
        assertEquals(WearState.IN_EAR, res.state.wearLeft)
        assertEquals(WearState.OUTSIDE, res.state.wearRight)
        assertTrue(res.state.isAnyBudInEar)
    }

    @Test
    fun testNoiseControlAndEqAndHotCommandEncodeDecode() {
        val nc = BudsProtocolEncoder.setNoiseControl(NoiseControlMode.ADAPTIVE)
        assertEquals(BudsMsgIds.NOISE_CONTROLS, nc.msgId)
        assertEquals(NoiseControlMode.ADAPTIVE.wireValue, nc.payload[0])

        val eq = BudsProtocolEncoder.setCustomEqualizer(listOf(2, 1, 0, -1, 0, 1, 2, 3, 1))
        assertEquals(BudsMsgIds.SET_CUSTOM_EQUALIZER, eq.msgId)
        assertEquals(9, eq.payload.size)

        val voice = BudsProtocolEncoder.setHotCommand(true)
        assertEquals(BudsMsgIds.SET_HOT_COMMAND, voice.msgId)
        assertEquals(1, voice.payload[1].toInt())

        val parsedNc = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.NOISE_CONTROLS_UPDATE, byteArrayOf(NoiseControlMode.ANC.wireValue)),
            BudsState()
        )
        assertEquals(NoiseControlMode.ANC, parsedNc.state.noiseControlMode)
    }

    @Test
    fun testShortPayloadAndUnknownMsgIdDoNotCrash() {
        val base = BudsState(batteryLeft = 50, noiseControlMode = NoiseControlMode.AMBIENT)
        val shortRes = BudsProtocolParser.parse(BudsPacket(BudsMsgIds.STATUS_UPDATED, byteArrayOf(1, 2)), base)
        assertEquals(50, shortRes.state.batteryLeft)
        assertNull(shortRes.event)

        val unknownRes = BudsProtocolParser.parse(BudsPacket(0x55.toByte(), byteArrayOf(9, 9, 9)), base)
        assertEquals(base.noiseControlMode, unknownRes.state.noiseControlMode)
        assertNull(unknownRes.event)
    }

    @Test
    fun testExtendedStatus0x61ResponseDoesNotCauseAckLoop() {
        val payload = byteArrayOf(1, 0, 95, 90, 1, 1, 0x11, 80)
        // Incoming notification (isResponse = false) MUST request ACK
        val notif = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.EXTENDED_STATUS_UPDATED, payload, isResponse = false),
            BudsState()
        )
        assertTrue(notif.event is BudsEvent.ExtendedStatusNeedsAck)
        assertEquals(95, notif.state.batteryLeft)
        assertEquals(90, notif.state.batteryRight)
        assertEquals(80, notif.state.batteryCase)

        // Response echo (isResponse = true) MUST NOT emit ExtendedStatusNeedsAck (prevents infinite ACK loop)
        val resp = BudsProtocolParser.parse(
            BudsPacket(BudsMsgIds.EXTENDED_STATUS_UPDATED, payload, isResponse = true),
            BudsState()
        )
        assertNull(resp.event)
    }
}
