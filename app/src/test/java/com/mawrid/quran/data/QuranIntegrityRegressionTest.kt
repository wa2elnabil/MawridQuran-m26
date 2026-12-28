package com.mawrid.quran.data

import com.mawrid.quran.data.audio.AyahTiming
import com.mawrid.quran.data.audio.ChapterTiming
import com.mawrid.quran.data.audio.WordSeg
import com.mawrid.quran.data.tajweed.TajweedSnap
import com.mawrid.quran.data.tajweed.TajweedSpan
import com.mawrid.quran.data.words.WordMap
import com.mawrid.quran.data.resources.VerseCoverage
import org.junit.Assert.*
import org.junit.Test

class QuranIntegrityRegressionTest {

    @Test fun chapterDownloadCoverageRejectsMissingDuplicateAndUnexpectedAyahs() {
        val expected = setOf(1, 2, 3)
        assertTrue(VerseCoverage.isComplete(expected, listOf(1, 2, 3)))
        assertFalse(VerseCoverage.isComplete(expected, listOf(1, 2)))
        assertFalse(VerseCoverage.isComplete(expected, listOf(1, 2, 2)))
        assertFalse(VerseCoverage.isComplete(expected, listOf(1, 2, 4)))
        assertFalse(VerseCoverage.isComplete(emptySet(), emptyList()))
    }

    @Test fun wordMapPreservesTokenBoundaries() {
        val map = WordMap.fromRanges(listOf(0..2, 4..5, 7..7))
        assertEquals(3, map.wordCount)
        assertEquals(1, map.tokenAtOffset(4))
        assertEquals(-1, map.tokenAtOffset(3))
        assertEquals(2..2, map.tokensOfWord(2))
        assertTrue(map.tokensOfWord(3).isEmpty())
    }

    @Test fun wordTimingUsesStartInclusiveEndExclusiveIntervals() {
        val ayah = AyahTiming(1, 0, 1000, listOf(
            WordSeg(1, 100, 300),
            WordSeg(2, 350, 600)
        ))
        val timing = ChapterTiming("https://example.invalid/audio.mp3", listOf(ayah))
        assertEquals(0, timing.wordAt(ayah, 100))
        assertEquals(0, timing.wordAt(ayah, 299))
        assertEquals(-1, timing.wordAt(ayah, 300))
        assertEquals(-1, timing.wordAt(ayah, 349))
        assertEquals(1, timing.wordAt(ayah, 350))
        assertEquals(-1, timing.wordAt(ayah, 600))
    }

    @Test fun ayahLookupUsesLatestStartedAyah() {
        val timing = ChapterTiming("https://example.invalid/audio.mp3", listOf(
            AyahTiming(1, 0, 500, emptyList()),
            AyahTiming(2, 500, 900, emptyList())
        ))
        assertEquals(1, timing.ayahAt(499).ayah)
        assertEquals(2, timing.ayahAt(500).ayah)
    }

    @Test fun tajweedSnapDoesNotSplitLamAlefLigature() {
        val original = "لا"
        val spans = TajweedSnap.snap(
            original,
            listOf(TajweedSpan(0, 1, "maddNatural"))
        )
        assertEquals(listOf(TajweedSpan(0, 2, "maddNatural")), spans)
        assertEquals("لا", original)
    }

    @Test fun tajweedSnapProducesOnlyNonEmptyInBoundsRanges() {
        val text = "بِسْمِ اللَّهِ"
        val spans = TajweedSnap.snap(text, listOf(
            TajweedSpan(-2, 2, "generalGhunnah"),
            TajweedSpan(4, 4, "maddNatural"),
            TajweedSpan(5, text.length + 4, "maddConnected")
        ))
        assertTrue(spans.all { it.start >= 0 && it.start < it.end && it.end <= text.length })
    }
}
