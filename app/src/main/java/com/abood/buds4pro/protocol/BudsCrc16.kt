package com.abood.buds4pro.protocol

/**
 * CRC16-CCITT implementation matching Samsung Galaxy Buds4 Pro RFCOMM framing
 * (init = 0x0000, polynomial = 0x1021, stored little-endian in wire packet).
 */
object BudsCrc16 {
    private val table = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i shl 8
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
            this[i] = crc
        }
    }

    fun compute(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0
        val end = (offset + length).coerceAtMost(data.size)
        for (i in offset until end) {
            val idx = ((crc ushr 8) xor (data[i].toInt() and 0xFF)) and 0xFF
            crc = ((crc shl 8) xor table[idx]) and 0xFFFF
        }
        return crc and 0xFFFF
    }
}
