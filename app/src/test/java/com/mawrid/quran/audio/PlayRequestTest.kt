package com.mawrid.quran.audio

import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayRequestTest {

    private fun request(
        scope: RepeatScope,
        tappedAyah: Int = 4,
        ayahCount: Int = 10,
        rangeStart: Int = 2,
        rangeEnd: Int = 6,
        speed: Float = 1f,
        count: Int = 3
    ) = PlayRequest(
        surah = 2,
        surahTitle = "Al-Baqarah",
        ayahCount = ayahCount,
        reciterId = "test",
        tappedAyah = tappedAyah,
        repeat = RepeatSettings(
            scope = scope,
            count = count,
            rangeStart = rangeStart,
            rangeEnd = rangeEnd
        ),
        speed = speed
    )

    @Test fun offScopeStartsAtTappedAyahAndContinuesToSurahEnd() {
        val result = request(RepeatScope.OFF).resolved()
        assertEquals(4, result.startAyah)
        assertEquals(10, result.endAyah)
        assertEquals(1, result.plays)
    }

    @Test fun ayahScopeRepeatsOnlyTheTappedAyah() {
        val result = request(RepeatScope.AYAH).resolved()
        assertEquals(4, result.startAyah)
        assertEquals(4, result.endAyah)
        assertEquals(3, result.plays)
    }

    @Test fun rangeScopeClampsRangeToSurahBounds() {
        val result = request(
            scope = RepeatScope.RANGE,
            rangeStart = -5,
            rangeEnd = 99
        ).resolved()
        assertEquals(1, result.startAyah)
        assertEquals(10, result.endAyah)
    }

    @Test fun rangeEndCannotPrecedeRangeStart() {
        val result = request(
            scope = RepeatScope.RANGE,
            rangeStart = 7,
            rangeEnd = 3
        ).resolved()
        assertEquals(7, result.startAyah)
        assertEquals(7, result.endAyah)
    }

    @Test fun surahScopeAlwaysStartsAtFirstAyah() {
        val result = request(RepeatScope.SURAH, tappedAyah = 8).resolved()
        assertEquals(1, result.startAyah)
        assertEquals(10, result.endAyah)
    }

    @Test fun invalidAyahCountAndTappedAyahAreNormalized() {
        val result = request(
            scope = RepeatScope.OFF,
            tappedAyah = 50,
            ayahCount = 0
        ).resolved()
        assertEquals(1, result.ayahCount)
        assertEquals(1, result.tappedAyah)
        assertEquals(1, result.startAyah)
        assertEquals(1, result.endAyah)
    }

    @Test fun playbackSpeedIsClampedToSupportedRange() {
        assertEquals(0.5f, request(RepeatScope.OFF, speed = 0.1f).resolved().speed)
        assertEquals(2f, request(RepeatScope.OFF, speed = 3f).resolved().speed)
    }

    @Test fun infiniteRepeatCountIsPreserved() {
        val result = request(
            scope = RepeatScope.AYAH,
            count = RepeatSettings.INFINITE
        ).resolved()
        assertEquals(RepeatSettings.INFINITE, result.plays)
    }
}
