package com.mawrid.quran.data.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChapterTimingTest {

    private val timing = ChapterTiming(
        audioUrl = "https://example.com/chapter.mp3",
        ayahs = listOf(
            AyahTiming(
                ayah = 1,
                fromMs = 100,
                toMs = 200,
                words = listOf(
                    WordSeg(word = 1, startMs = 110, endMs = 130),
                    WordSeg(word = 2, startMs = 150, endMs = 180)
                )
            ),
            AyahTiming(
                ayah = 2,
                fromMs = 220,
                toMs = 320,
                words = listOf(
                    WordSeg(word = 1, startMs = 230, endMs = 260)
                )
            ),
            AyahTiming(
                ayah = 3,
                fromMs = 340,
                toMs = 440,
                words = emptyList()
            )
        )
    )

    @Test
    fun firstAyahStartsAtBeginningOfRecording() {
        assertEquals(0L, timing.startOf(1))
    }

    @Test
    fun laterAyahStartsAtPublishedBoundary() {
        assertEquals(220L, timing.startOf(2))
    }

    @Test
    fun finalAyahHasNoExplicitClipEnd() {
        assertEquals(200L, timing.endOf(1))
        assertEquals(320L, timing.endOf(2))
        assertEquals(null, timing.endOf(3))
    }

    @Test
    fun ayahLookupUsesLatestBoundaryNotAfterPosition() {
        assertEquals(1, timing.ayahAt(219).ayah)
        assertEquals(2, timing.ayahAt(220).ayah)
        assertEquals(3, timing.ayahAt(400).ayah)
    }

    @Test
    fun wordIntervalsAreStartInclusiveAndEndExclusive() {
        val ayah = timing.forAyah(1)!!
        assertEquals(-1, timing.wordAt(ayah, 109))
        assertEquals(0, timing.wordAt(ayah, 110))
        assertEquals(0, timing.wordAt(ayah, 129))
        assertEquals(-1, timing.wordAt(ayah, 130))
    }

    @Test
    fun pausesBetweenWordsDoNotKeepPreviousWordHighlighted() {
        val ayah = timing.forAyah(1)!!
        assertEquals(-1, timing.wordAt(ayah, 140))
        assertEquals(1, timing.wordAt(ayah, 150))
        assertEquals(-1, timing.wordAt(ayah, 190))
    }

    @Test
    fun ayahWithoutWordSegmentsNeverReportsAnActiveWord() {
        val ayah = timing.forAyah(3)!!
        assertEquals(-1, timing.wordAt(ayah, 350))
    }

    @Test
    fun chapterCoverageRequiresEveryAyahInCanonicalOrder() {
        assertEquals(true, timing.coversAyahCount(3))
        assertEquals(false, timing.coversAyahCount(2))
        assertEquals(false, timing.coversAyahCount(4))
    }

    @Test
    fun chapterCoverageRejectsMissingMiddleAyah() {
        val partial = ChapterTiming(
            "https://example.com/chapter.mp3",
            listOf(
                AyahTiming(1, 0, 100, emptyList()),
                AyahTiming(3, 200, 300, emptyList())
            )
        )
        assertEquals(false, partial.coversAyahCount(3))
    }

    @Test
    fun chapterCoverageRejectsMissingFirstAyah() {
        val partial = ChapterTiming(
            "https://example.com/chapter.mp3",
            listOf(AyahTiming(2, 100, 200, emptyList()))
        )
        assertEquals(false, partial.coversAyahCount(2))
    }

    @Test
    fun emptyChapterCannotResolveAyahAtPosition() {
        val empty = ChapterTiming("https://example.com/empty.mp3", emptyList())
        assertThrows(IllegalArgumentException::class.java) {
            empty.ayahAt(0)
        }
    }
}
