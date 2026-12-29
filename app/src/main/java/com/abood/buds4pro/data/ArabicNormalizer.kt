package com.abood.buds4pro.data

/**
 * Normalizes Arabic & English custom voice command text for reliable fuzzy matching
 * (strips diacritics/tashkeel, unifies Hamza/Alef variants, Ta Marbuta, Alef Maksura, and punctuation).
 */
object ArabicNormalizer {
    private val DIACRITICS_REGEX = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val PUNCT_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        var s = input.trim().lowercase()
        s = DIACRITICS_REGEX.replace(s, "")
        s = s.replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
        s = PUNCT_REGEX.replace(s, " ")
        s = MULTI_SPACE_REGEX.replace(s, " ").trim()
        return s
    }
}
