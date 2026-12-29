package com.mawrid.quran.audio

import com.mawrid.quran.domain.model.RepeatSettings
import org.junit.Assert.*
import org.junit.Test

class RepeatCounterTest {
    @Test fun singlePlayHasNoRepeat() {
        val counter = RepeatCounter.single()
        assertFalse(counter.shouldRepeat)
        assertEquals(1, counter.remaining)
    }
    @Test fun finiteCountIncludesCurrentPass() {
        val counter = RepeatCounter.forPlays(3)
        assertTrue(counter.shouldRepeat)
        counter.consumeFiniteRepeat()
        assertEquals(2, counter.remaining)
        assertTrue(counter.shouldRepeat)
        counter.consumeFiniteRepeat()
        assertEquals(1, counter.remaining)
        assertFalse(counter.shouldRepeat)
    }
    @Test fun nonPositiveCountsNormalizeToOne() {
        assertEquals(1, RepeatCounter.forPlays(0).remaining)
        assertEquals(1, RepeatCounter.forPlays(-4).remaining)
    }
    @Test fun infiniteCountNeverDecreases() {
        val counter = RepeatCounter.forPlays(RepeatSettings.INFINITE)
        assertTrue(counter.isInfinite)
        assertTrue(counter.shouldRepeat)
        assertEquals(RepeatSettings.INFINITE, counter.remaining)
    }
}
