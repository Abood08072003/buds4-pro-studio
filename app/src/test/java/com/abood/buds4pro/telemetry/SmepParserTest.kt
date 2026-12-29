package com.abood.buds4pro.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream

class SmepParserTest {

    @Test
    fun `parseTlvHex decodes live Galaxy Buds4 Pro dumpsys SMEP block accurately`() {
        val realDumpsysHex =
            "000201FF060201010702010208020163090201620A0201FF0C020101" +
                "17020C5236343058585530415A4B33" +
                "180207534D2D52363430" +
                "26020A42756473342050726F2B"

        val snap = SmepParser.parseTlvHex(realDumpsysHex)
        assertNotNull(snap)
        assertEquals(WearPlacement.IN_EAR, snap!!.wearLeft)
        assertEquals(WearPlacement.OUTSIDE, snap.wearRight)
        assertEquals(99, snap.batteryLeft)
        assertEquals(98, snap.batteryRight)
        assertEquals(-1, snap.batteryCase) // 0xFF = closed/unavailable
        assertEquals(NoiseModeSnapshot.ANC, snap.noiseMode)
        assertEquals("R640XXU0AZK3", snap.firmwareVersion)
        assertEquals("SM-R640", snap.modelName)
        assertEquals("Buds4 Pro+", snap.deviceName)
    }

    @Test
    fun `parseTlvHex handles malformed and truncated hex safely without throwing`() {
        assertNull(SmepParser.parseTlvHex(""))
        assertNull(SmepParser.parseTlvHex("ZZZ"))
        assertNull(SmepParser.parseTlvHex("0802")) // truncated
        // Truncated last TLV after valid 0802=50% still returns valid left battery
        val partial = SmepParser.parseTlvHex("08020132090205")
        assertNotNull(partial)
        assertEquals(50, partial!!.batteryLeft)
    }

    @Test
    fun `decodeSemMetadataInt supports 4-byte TLV and 1-byte raw responses`() {
        val tlvResp = byteArrayOf(0x08, 0x02, 0x01, 0x5A) // 90%
        assertEquals(90, SmepParser.decodeSemMetadataInt(tlvResp, SmepParser.TAG_BATTERY_LEFT))
        assertEquals(1, SmepParser.decodeSemMetadataInt(byteArrayOf(0x01), SmepParser.TAG_WEAR_LEFT))
        assertEquals(-1, SmepParser.decodeSemMetadataInt(null, SmepParser.TAG_BATTERY_LEFT))
    }

    @Test
    fun `parseDumpsysSmepBlock extracts live data and decompresses gzipped SMEP history`() {
        val historyLines = """
            R1230013205375FC201001450202010103020100060201020702010208020163090201620A0201FF26AFCC
            R1230013354135FC20D401450202010103020100060201010702010208020162090201610A0201FF009ECC
        """.trimIndent()

        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(historyLines.toByteArray(Charsets.UTF_8)) }
        val b64 = Base64.getEncoder().encodeToString(bos.toByteArray())

        val fakeDumpsys = """
            SMEP:
                8C:A3:EC:12:F3:FA {ASM(0),Feat(0001),Data(000201FF060201010702010108020155090201540A020146)}
            --- BEGIN:SMEP ---
            Device : XX:XX:XX:XX:F3:FA
            Name changed at 1793713828592
            $b64
            --- END:SMEP ---
        """.trimIndent()

        val res = SmepParser.parseDumpsysSmepBlock(fakeDumpsys, targetMac = "8C:A3:EC:12:F3:FA")
        assertNotNull(res.liveSnapshot)
        assertEquals(85, res.liveSnapshot!!.batteryLeft)
        assertEquals(84, res.liveSnapshot!!.batteryRight)
        assertEquals(70, res.liveSnapshot!!.batteryCase)
        assertEquals(2, res.historyEvents.size)
        assertEquals(99, res.historyEvents[0].batteryLeft)
        assertEquals(WearPlacement.OUTSIDE, res.historyEvents[0].wearLeft)
        assertEquals(98, res.historyEvents[1].batteryLeft)
        assertEquals(WearPlacement.IN_EAR, res.historyEvents[1].wearLeft)
        assertTrue(res.historyEvents[1].timestampMs > res.historyEvents[0].timestampMs)
    }
}
