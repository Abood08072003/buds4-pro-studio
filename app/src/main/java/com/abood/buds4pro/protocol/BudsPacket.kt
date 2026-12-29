package com.abood.buds4pro.protocol

import java.io.ByteArrayOutputStream

data class BudsPacket(
    val msgId: Byte,
    val payload: ByteArray = ByteArray(0),
    val isResponse: Boolean = false,
    val isFragment: Boolean = false
) {
    /**
     * Serializes packet in verified Samsung Buds4 Pro format:
     * [0xFD] [hdrLo] [hdrHi] [msgId] [payload...] [crcLo] [crcHi] [0xDD]
     * Header 16-bit LE:
     *   bits 0..9  = payload.size + 3  (msgId + payload + 2-byte CRC16)
     *   bit 12 (0x10 in hdrHi) = isResponse
     *   bit 13 (0x20 in hdrHi) = isFragment
     */
    fun toBytes(): ByteArray {
        val bodyLen = payload.size + 3 // msgId(1) + payload(N) + crc(2)
        val totalLen = payload.size + 7 // SOM(1) + hdr(2) + msgId(1) + payload(N) + crc(2) + EOM(1)
        val out = ByteArray(totalLen)
        out[0] = BudsMsgIds.SOM

        val lenMasked = bodyLen and 0x03FF
        val hdrLo = (lenMasked and 0xFF).toByte()
        var hdrHiInt = (lenMasked ushr 8) and 0x03
        if (isFragment) hdrHiInt = hdrHiInt or 0x20
        if (isResponse) hdrHiInt = hdrHiInt or 0x10
        out[1] = hdrLo
        out[2] = hdrHiInt.toByte()

        val crcInput = ByteArray(1 + payload.size)
        crcInput[0] = msgId
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, crcInput, 1, payload.size)
        }
        val crc = BudsCrc16.compute(crcInput)

        System.arraycopy(crcInput, 0, out, 3, crcInput.size)
        out[3 + crcInput.size] = (crc and 0xFF).toByte()
        out[4 + crcInput.size] = ((crc ushr 8) and 0xFF).toByte()
        out[totalLen - 1] = BudsMsgIds.EOM
        return out
    }

    fun toHexString(): String = toBytes().joinToString(" ") { "%02X".format(it) }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BudsPacket) return false
        return msgId == other.msgId &&
            isResponse == other.isResponse &&
            isFragment == other.isFragment &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = msgId.toInt()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + isResponse.hashCode()
        result = 31 * result + isFragment.hashCode()
        return result
    }
}

/**
 * Stateful streaming RFCOMM frame decoder.
 * Handles arbitrary chunk splits, leading noise bytes before 0xFD, and CRC verification failures
 * by resynchronizing to the next valid 0xFD frame boundary.
 */
class BudsPacketStreamDecoder {
    private val buffer = ByteArrayOutputStream()

    fun feed(chunk: ByteArray, length: Int = chunk.size): List<BudsPacket> {
        if (length <= 0) return emptyList()
        buffer.write(chunk, 0, length)
        val data = buffer.toByteArray()
        val packets = mutableListOf<BudsPacket>()

        var pos = 0
        while (pos < data.size) {
            // Find SOM (0xFD)
            if (data[pos] != BudsMsgIds.SOM) {
                pos++
                continue
            }
            // Need at least SOM + 2 header bytes
            if (pos + 3 > data.size) break

            val hdrLo = data[pos + 1].toInt() and 0xFF
            val hdrHi = data[pos + 2].toInt() and 0xFF
            val bodyLen = hdrLo or ((hdrHi and 0x03) shl 8)
            val isResponse = (hdrHi and 0x10) != 0
            val isFragment = (hdrHi and 0x20) != 0

            // Minimum valid bodyLen is 3 (1 msgId + 0 payload + 2 CRC); max 1023
            if (bodyLen < 3 || bodyLen > 1023) {
                pos++
                continue
            }

            val frameLen = 3 + bodyLen + 1 // SOM(1) + hdr(2) + body(bodyLen) + EOM(1)
            if (pos + frameLen > data.size) {
                // Wait for remaining bytes of this packet
                break
            }

            if (data[pos + frameLen - 1] != BudsMsgIds.EOM) {
                // Framing mismatch — resync from next byte
                pos++
                continue
            }

            val payloadLen = bodyLen - 3
            val crcDataStart = pos + 3
            val crcDataLen = 1 + payloadLen
            val computedCrc = BudsCrc16.compute(data, crcDataStart, crcDataLen)
            val wireCrcLo = data[crcDataStart + crcDataLen].toInt() and 0xFF
            val wireCrcHi = data[crcDataStart + crcDataLen + 1].toInt() and 0xFF
            val wireCrc = wireCrcLo or (wireCrcHi shl 8)

            if (computedCrc != wireCrc) {
                // Corrupted CRC — drop this frame boundary and resync
                pos++
                continue
            }

            val msgId = data[crcDataStart]
            val payload = if (payloadLen > 0) {
                data.copyOfRange(crcDataStart + 1, crcDataStart + 1 + payloadLen)
            } else {
                ByteArray(0)
            }
            packets += BudsPacket(msgId, payload, isResponse, isFragment)
            pos += frameLen
        }

        // Retain only unparsed trailing bytes
        buffer.reset()
        if (pos < data.size) {
            // Prevent unbounded growth on endless garbage without 0xFD
            val remaining = data.size - pos
            if (remaining <= 4096) {
                buffer.write(data, pos, remaining)
            }
        }
        return packets
    }

    fun reset() {
        buffer.reset()
    }
}
