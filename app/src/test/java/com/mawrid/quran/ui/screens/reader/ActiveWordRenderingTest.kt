package com.mawrid.quran.ui.screens.reader

import com.mawrid.quran.domain.model.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveWordRenderingTest {

    @Test
    fun playingWithExactWordTimingShowsTheActiveWord() {
        val playback = PlaybackState(
            isPlaying = true,
            wordSync = true,
            activeWord = 3
        )

        assertEquals(3, activeWordForRendering(playback))
    }

    @Test
    fun pausingClearsTheWordWash() {
        val playback = PlaybackState(
            isPlaying = false,
            wordSync = true,
            activeWord = 3
        )

        assertEquals(-1, activeWordForRendering(playback))
    }

    @Test
    fun missingTimingNeverHighlightsAWord() {
        val playback = PlaybackState(
            isPlaying = true,
            wordSync = false,
            activeWord = 3
        )

        assertEquals(-1, activeWordForRendering(playback))
    }

    @Test
    fun timingGapsNeverHighlightTheFirstWord() {
        val playback = PlaybackState(
            isPlaying = true,
            wordSync = true,
            activeWord = -1
        )

        assertEquals(-1, activeWordForRendering(playback))
    }
}
