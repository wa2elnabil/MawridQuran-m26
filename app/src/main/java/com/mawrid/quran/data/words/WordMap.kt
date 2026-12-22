package com.mawrid.quran.data.words

/** Word-boundary metadata mapped onto the exact, unmodified canonical ayah string. */
object WordMap {
    class AyahWords(
        val tokenRanges: List<IntRange>,
        val tokenToWord: IntArray,
        val wordCount: Int
    ) {
        val tokenCount: Int get() = tokenRanges.size
        fun tokensOfWord(word: Int): IntRange =
            if (word in 0 until wordCount) word..word else IntRange.EMPTY
        fun tokenAtOffset(offset: Int): Int {
            for (i in tokenRanges.indices) {
                if (offset <= tokenRanges[i].last && offset >= tokenRanges[i].first) return i
            }
            return -1
        }
    }

    fun fromRanges(ranges: List<IntRange>): AyahWords =
        AyahWords(ranges, IntArray(ranges.size) { it }, ranges.size)
}
