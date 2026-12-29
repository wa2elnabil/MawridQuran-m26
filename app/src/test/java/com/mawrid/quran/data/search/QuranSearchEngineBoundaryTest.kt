package com.mawrid.quran.data.search

import com.mawrid.quran.data.entity.AyahEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranSearchEngineBoundaryTest {

    private fun index(vararg words: List<String>): QuranIndex {
        val ayahs = words.mapIndexed { i, tokens ->
            val text = tokens.joinToString(" ")
            AyahEntity(
                id = i + 1,
                surahId = 1,
                ayahNumber = i + 1,
                textUthmani = text,
                textClean = text,
                page = 1,
                juz = 1,
                lineNumber = i + 1
            )
        }
        val source = words.mapIndexed { i, tokens ->
            val text = tokens.joinToString(" ")
            QpcAyahData(
                surah = 1,
                ayah = i + 1,
                text = text,
                layoutWords = tokens,
                tokenRanges = tokens.map { token ->
                    val start = text.indexOf(token)
                    start until (start + token.length)
                },
                searchWords = tokens,
                sourceOffsetMap = IntArray(text.length + 1) { it }
            )
        }
        return QuranIndex(ayahs, source)
    }

    @Test
    fun singleWordSearchDoesNotMatchInsideLongerWord() {
        val index = index(
            listOf("المنافقون"),
            listOf("من", "الحق")
        )

        val result = QuranSearchEngine.search(index, "من")

        assertEquals(1, result.hits.size)
        assertEquals(2, result.hits.single().indexed.ayah.ayahNumber)
        assertEquals(MatchTier.EXACT, result.hits.single().tier)
    }

    @Test
    fun phraseSearchRequiresBothOuterTokenBoundaries() {
        val index = index(
            listOf("وبالله", "نؤمن"),
            listOf("آمنا", "بالله")
        )

        val result = QuranSearchEngine.search(index, "بالله")

        val exactHits = result.hits.filter { it.tier == MatchTier.EXACT }
        assertEquals(1, exactHits.size)
        assertEquals(2, exactHits.single().indexed.ayah.ayahNumber)
    }

    @Test
    fun allWordsSearchMatchesWholeTokensNotSubstrings() {
        val index = index(
            listOf("المنافقون", "الحق"),
            listOf("حق", "من")
        )

        val result = QuranSearchEngine.search(index, "من حق")

        assertEquals(1, result.hits.size)
        assertEquals(2, result.hits.single().indexed.ayah.ayahNumber)
        assertEquals(MatchTier.ALL_WORDS, result.hits.single().tier)
    }

    @Test
    fun emptyQueryReturnsNoHits() {
        val result = QuranSearchEngine.search(index(listOf("الحمد")), "   ")
        assertTrue(result.hits.isEmpty())
    }
}
