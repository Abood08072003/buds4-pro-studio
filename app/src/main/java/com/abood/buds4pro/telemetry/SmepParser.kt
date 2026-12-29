package com.abood.buds4pro.telemetry

import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.Calendar
import java.util.zip.GZIPInputStream

data class SmepSnapshot(
    val batteryLeft: Int = -1,
    val batteryRight: Int = -1,
    val batteryCase: Int = -1,
    val wearLeft: WearPlacement = WearPlacement.UNKNOWN,
    val wearRight: WearPlacement = WearPlacement.UNKNOWN,
    val noiseMode: NoiseModeSnapshot = NoiseModeSnapshot.UNKNOWN,
    val firmwareVersion: String? = null,
    val modelName: String? = null,
    val deviceName: String? = null
)

data class SmepHistoryEvent(
    val timestampMs: Long,
    val batteryLeft: Int,
    val batteryRight: Int,
    val batteryCase: Int,
    val wearLeft: WearPlacement,
    val wearRight: WearPlacement
) {
    val combinedBattery: Int
        get() = when {
            batteryLeft in 0..100 && batteryRight in 0..100 -> minOf(batteryLeft, batteryRight)
            batteryLeft in 0..100 -> batteryLeft
            batteryRight in 0..100 -> batteryRight
            else -> -1
        }

    val isInEar: Boolean
        get() = wearLeft == WearPlacement.IN_EAR || wearRight == WearPlacement.IN_EAR
}

data class SmepDumpsysResult(
    val liveSnapshot: SmepSnapshot? = null,
    val historyEvents: List<SmepHistoryEvent> = emptyList(),
    val macAddress: String? = null
)

/**
 * Pure-Kotlin parser for Samsung Metadata Exchange Protocol (SMEP) live TLV blocks,
 * BluetoothDevice.semGetMetadata() byte responses, and dumpsys bluetooth_manager
 * compressed SMEP history logs.
 *
 * Verified live tags on Galaxy Buds4 Pro (SM-R640) + One UI 7:
 *   0x0602 -> Left earbud placement (1=IN_EAR, 2=OUTSIDE, 3=IN_CASE)
 *   0x0702 -> Right earbud placement (1=IN_EAR, 2=OUTSIDE, 3=IN_CASE)
 *   0x0802 -> Left battery % (0..100, 0xFF=unavailable)
 *   0x0902 -> Right battery % (0..100, 0xFF=unavailable)
 *   0x0A02 -> Case battery % (0..100, 0xFF=closed/unavailable)
 *   0x0C02 -> Noise control mode (0=Off, 1=ANC, 2=Ambient, 3=Adaptive)
 *   0x1702 -> Firmware version ASCII (e.g. R640XXU0AZK3)
 *   0x1802 -> Model name ASCII (e.g. SM-R640)
 *   0x2602 -> User custom device name ASCII
 */
object SmepParser {
    const val TAG_WEAR_LEFT: Byte = 0x06
    const val TAG_WEAR_RIGHT: Byte = 0x07
    const val TAG_BATTERY_LEFT: Byte = 0x08
    const val TAG_BATTERY_RIGHT: Byte = 0x09
    const val TAG_BATTERY_CASE: Byte = 0x0A
    const val TAG_NOISE_MODE: Byte = 0x0C
    const val TAG_FIRMWARE: Byte = 0x17
    const val TAG_MODEL: Byte = 0x18
    const val TAG_CUSTOM_NAME: Byte = 0x26
    const val SUBTAG_VALUE: Byte = 0x02

    fun makeMetadataKey(tag: Byte): ByteArray = byteArrayOf(tag, SUBTAG_VALUE)

    /**
     * Decodes a response returned by BluetoothDevice.semGetMetadata(byte[] {tag, 0x02}).
     * Samsung framework returns either [tag, 0x02, len, val] or [len, val] or [val].
     */
    fun decodeSemMetadataInt(raw: ByteArray?, expectedTag: Byte): Int {
        if (raw == null || raw.isEmpty()) return -1
        return when {
            raw.size >= 4 && raw[0] == expectedTag && raw[1] == SUBTAG_VALUE && (raw[2].toInt() and 0xFF) >= 1 ->
                raw[3].toInt() and 0xFF
            raw.size == 2 && (raw[0].toInt() and 0xFF) == 1 ->
                raw[1].toInt() and 0xFF
            raw.size == 1 ->
                raw[0].toInt() and 0xFF
            else -> raw.last().toInt() and 0xFF
        }
    }

    fun decodeSemMetadataString(raw: ByteArray?, expectedTag: Byte): String? {
        if (raw == null || raw.isEmpty()) return null
        val slice = if (raw.size >= 3 && raw[0] == expectedTag && raw[1] == SUBTAG_VALUE) {
            val len = raw[2].toInt() and 0xFF
            if (3 + len <= raw.size) raw.copyOfRange(3, 3 + len) else raw.copyOfRange(3, raw.size)
        } else {
            raw
        }
        val text = slice.toString(Charsets.UTF_8).trim { it <= ' ' || it == '\u0000' }
        return text.ifBlank { null }
    }

    /**
     * Parses a hex string of Samsung SMEP TLV entries (from `Data(...)` in `dumpsys bluetooth_manager`
     * or an individual SMEP status packet).
     */
    fun parseTlvHex(hex: String): SmepSnapshot? {
        val bytes = hexToBytes(hex) ?: return null
        if (bytes.size < 4) return null

        // In dumpsys `Data(...)`, feature table precedes value tags. Find `00 02 01` if present,
        // otherwise scan from offset 0 (for short `FC20...` status packets).
        val startOffset = findDataStartOffset(bytes)
        var i = startOffset

        var batL = -1
        var batR = -1
        var batC = -1
        var wearL = WearPlacement.UNKNOWN
        var wearR = WearPlacement.UNKNOWN
        var noise = NoiseModeSnapshot.UNKNOWN
        var fw: String? = null
        var model: String? = null
        var name: String? = null
        var parsedAny = false

        while (i + 3 <= bytes.size) {
            val t1 = bytes[i].toInt() and 0xFF
            val t2 = bytes[i + 1].toInt() and 0xFF
            val len = bytes[i + 2].toInt() and 0xFF
            if (i + 3 + len > bytes.size) break

            if (t2 == 0x02 && len > 0) {
                val v0 = bytes[i + 3].toInt() and 0xFF
                when (t1) {
                    0x06 -> {
                        wearL = WearPlacement.fromSmep(v0)
                        parsedAny = true
                    }
                    0x07 -> {
                        wearR = WearPlacement.fromSmep(v0)
                        parsedAny = true
                    }
                    0x08 -> {
                        batL = if (v0 in 0..100) v0 else -1
                        parsedAny = true
                    }
                    0x09 -> {
                        batR = if (v0 in 0..100) v0 else -1
                        parsedAny = true
                    }
                    0x0A -> {
                        batC = if (v0 in 0..100) v0 else -1
                        parsedAny = true
                    }
                    0x0C -> {
                        noise = NoiseModeSnapshot.fromSmep(v0)
                        parsedAny = true
                    }
                    0x17 -> {
                        fw = bytes.copyOfRange(i + 3, i + 3 + len).toString(Charsets.UTF_8).trim()
                        parsedAny = true
                    }
                    0x18 -> {
                        model = bytes.copyOfRange(i + 3, i + 3 + len).toString(Charsets.UTF_8).trim()
                        parsedAny = true
                    }
                    0x26 -> {
                        name = bytes.copyOfRange(i + 3, i + 3 + len).toString(Charsets.UTF_8).trim()
                        parsedAny = true
                    }
                }
            }
            i += 3 + len
        }

        if (!parsedAny) return null
        return SmepSnapshot(
            batteryLeft = batL,
            batteryRight = batR,
            batteryCase = batC,
            wearLeft = wearL,
            wearRight = wearR,
            noiseMode = noise,
            firmwareVersion = fw,
            modelName = model,
            deviceName = name
        )
    }

    /**
     * Parses `dumpsys bluetooth_manager` SMEP section to extract live Data(...) snapshot
     * and decompressed `BEGIN:SMEP` historical timeline events.
     */
    fun parseDumpsysSmepBlock(
        dumpsysOutput: String,
        targetMac: String? = null,
        referenceNowMs: Long = System.currentTimeMillis()
    ): SmepDumpsysResult {
        if (dumpsysOutput.isBlank()) return SmepDumpsysResult()

        // 1. Live SMEP Data(...) line
        val dataRegex = Regex(
            """([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})\s*\{[^}]*Data\(([0-9A-Fa-f]+)\)"""
        )
        var matchedMac: String? = null
        var liveSnapshot: SmepSnapshot? = null
        for (m in dataRegex.findAll(dumpsysOutput)) {
            val mac = m.groupValues[1].uppercase()
            if (targetMac.isNullOrBlank() || mac.equals(targetMac, ignoreCase = true)) {
                val snap = parseTlvHex(m.groupValues[2])
                if (snap != null) {
                    matchedMac = mac
                    liveSnapshot = snap
                    if (!targetMac.isNullOrBlank()) break
                }
            }
        }

        // 2. Decompress BEGIN:SMEP .. END:SMEP gzip base64 history
        val history = parseCompressedSmepHistory(dumpsysOutput, referenceNowMs)
        return SmepDumpsysResult(
            liveSnapshot = liveSnapshot,
            historyEvents = history,
            macAddress = matchedMac
        )
    }

    fun parseCompressedSmepHistory(
        dumpsysOutput: String,
        referenceNowMs: Long = System.currentTimeMillis()
    ): List<SmepHistoryEvent> {
        val startIdx = dumpsysOutput.indexOf("--- BEGIN:SMEP ---")
        if (startIdx < 0) return emptyList()
        val endIdx = dumpsysOutput.indexOf("--- END:SMEP ---", startIdx)
        val block = if (endIdx > startIdx) {
            dumpsysOutput.substring(startIdx, endIdx)
        } else {
            dumpsysOutput.substring(startIdx)
        }

        val b64 = StringBuilder()
        for (rawLine in block.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() ||
                line.startsWith("---") ||
                line.startsWith("Device") ||
                line.startsWith("Name ")
            ) continue
            b64.append(line)
        }
        if (b64.isEmpty()) return emptyList()

        val text = runCatching {
            val compressed = Base64.getDecoder().decode(b64.toString())
            GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        }.getOrNull() ?: return emptyList()

        return parseHistoryLogText(text, referenceNowMs)
    }

    /**
     * Parses decompressed SMEP history lines like:
     *   R1230013205375FC201001450202010103020100060201020702010208020163090201620A0201FF26AFCC
     * Prefix: 'R' (receive) + MMddHHmmssSSS (13 digits) + FC... frame containing TLV tags.
     */
    fun parseHistoryLogText(
        logText: String,
        referenceNowMs: Long = System.currentTimeMillis()
    ): List<SmepHistoryEvent> {
        val events = mutableListOf<SmepHistoryEvent>()
        val lineRegex = Regex("""^R(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(\d{3})([0-9A-Fa-f]+)$""")
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceNowMs }
        val refYear = refCal.get(Calendar.YEAR)

        for (rawLine in logText.lineSequence()) {
            val line = rawLine.trim()
            val match = lineRegex.matchEntire(line) ?: continue
            val month = match.groupValues[1].toIntOrNull() ?: continue
            val day = match.groupValues[2].toIntOrNull() ?: continue
            val hour = match.groupValues[3].toIntOrNull() ?: continue
            val min = match.groupValues[4].toIntOrNull() ?: continue
            val sec = match.groupValues[5].toIntOrNull() ?: continue
            val ms = match.groupValues[6].toIntOrNull() ?: continue
            val frameHex = match.groupValues[7]

            // Look for status frames containing 0602..0802..0902 TLV sequence
            val markerIdx = frameHex.indexOf("060201", ignoreCase = true)
            if (markerIdx < 0) continue
            // Slice from 060201 up to before 3-byte CRC+CC trailer
            val endMarker = (frameHex.length - 6).coerceAtLeast(markerIdx)
            val tlvHex = frameHex.substring(markerIdx, endMarker)
            val snap = parseTlvHex(tlvHex) ?: continue
            if (snap.batteryLeft !in 0..100 && snap.batteryRight !in 0..100) continue

            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, refYear)
                set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, min.coerceIn(0, 59))
                set(Calendar.SECOND, sec.coerceIn(0, 59))
                set(Calendar.MILLISECOND, ms.coerceIn(0, 999))
            }
            // Handle Dec->Jan year rollover if timestamp appears > 24h in future
            if (cal.timeInMillis > referenceNowMs + 86_400_000L) {
                cal.add(Calendar.YEAR, -1)
            }

            events += SmepHistoryEvent(
                timestampMs = cal.timeInMillis,
                batteryLeft = snap.batteryLeft,
                batteryRight = snap.batteryRight,
                batteryCase = snap.batteryCase,
                wearLeft = snap.wearLeft,
                wearRight = snap.wearRight
            )
        }
        return events.sortedBy { it.timestampMs }
    }

    private fun findDataStartOffset(bytes: ByteArray): Int {
        // In full dumpsys SMEP `Data(...)`, actual value tags begin at `00 02 01 FF`
        for (i in 0 until bytes.size - 3) {
            if (bytes[i] == 0x00.toByte() &&
                bytes[i + 1] == 0x02.toByte() &&
                bytes[i + 2] == 0x01.toByte() &&
                bytes[i + 3] == 0xFF.toByte()
            ) {
                return i
            }
        }
        return 0
    }

    private fun hexToBytes(hex: String): ByteArray? {
        val clean = hex.trim()
        if (clean.length < 2 || clean.length % 2 != 0) return null
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(clean[i * 2], 16)
            val lo = Character.digit(clean[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
