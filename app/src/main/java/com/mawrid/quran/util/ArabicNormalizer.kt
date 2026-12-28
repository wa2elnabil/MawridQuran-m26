package com.mawrid.quran.util

/**
 * Arabic folding used by search.
 *
 * The stored Quran text is Uthmani (dagger alef, small waw/ya, hamza seats, alef wasla...)
 * while people type Imla'i spelling (العالمين, الصلاة, الرحمن). A single fold cannot make both
 * sides equal, so search uses three progressively looser keys:
 *
 *  - [fold]       : tashkeel removed, letter variants unified, dagger alef kept as a real alef
 *  - [skeleton1]  : [fold] with every alef removed (العالمين == العلمين == العلمين)
 *  - [skeleton2]  : [skeleton1] with و / ي removed too (الصلاة == الصلوة, الربا == الربوا)
 */
object ArabicNormalizer {

    // Tashkeel, Quranic annotation marks, tatweel. U+0670 (dagger alef) is handled separately.
    private val MARKS = Regex("[\\u064B-\\u065F\\u06D6-\\u06ED\\u08D3-\\u08FF\\u0640\\u200C\\u200D\\u200F\\u200E]")
    private val SPACES = Regex("\\s+")

    fun fold(input: String): String {
        if (input.isEmpty()) return input
        // Uthmani waw + dagger alef is an alef in Imla'i spelling (ٱلصَّلَوٰةَ == الصلاة)
        val src = input.replace("\u0648\u0670", "\u0627")
        val sb = StringBuilder(src.length)
        for (ch in src) {
            when (ch) {
                '\u0670' -> sb.append('ا')                 // dagger alef -> alef
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى', 'ی', 'ې' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'ء' -> {}                                   // lone hamza dropped
                'ک' -> sb.append('ك')
                else -> sb.append(ch)
            }
        }
        // Marks are removed after letter mapping so U+0670 above is not lost.
        return SPACES.replace(MARKS.replace(sb.toString(), ""), " ").trim()
    }

    fun skeleton1(folded: String): String = folded.filter { it != 'ا' }

    fun skeleton2(folded: String): String = folded.filter { it != 'ا' && it != 'و' && it != 'ي' }

    /** Backwards compatible entry point. */
    fun normalizeArabic(input: String): String = fold(input)

    fun containsArabic(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' }
}
