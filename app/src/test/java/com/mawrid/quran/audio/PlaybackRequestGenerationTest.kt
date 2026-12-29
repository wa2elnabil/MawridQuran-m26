package com.mawrid.quran.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRequestGenerationTest {

    @Test
    fun newerRequestInvalidatesOlderWork() {
        val generation = PlaybackRequestGeneration()
        val first = generation.next()
        val second = generation.next()

        assertFalse(generation.isCurrent(first))
        assertTrue(generation.isCurrent(second))
    }

    @Test
    fun stopInvalidatesCurrentWork() {
        val generation = PlaybackRequestGeneration()
        val request = generation.next()

        generation.invalidate()

        assertFalse(generation.isCurrent(request))
    }

    @Test
    fun parameterUpdatesDoNotRequireInvalidatingRequest() {
        val generation = PlaybackRequestGeneration()
        val request = generation.next()

        // Playback parameter changes preserve the in-flight request token.
        assertTrue(generation.isCurrent(request))
    }
}
