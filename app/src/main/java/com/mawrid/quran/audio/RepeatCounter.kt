package com.mawrid.quran.audio

import com.mawrid.quran.domain.model.RepeatSettings

/** Tracks the remaining passes for one playback request. A finite count includes the current pass. */
internal class RepeatCounter private constructor(val isInfinite: Boolean, initialRemaining: Int) {
    var remaining: Int = initialRemaining
        private set
    val shouldRepeat: Boolean get() = isInfinite || remaining > 1

    fun consumeFiniteRepeat() {
        check(!isInfinite) { "Infinite repeat count cannot be decremented" }
        check(remaining > 1) { "No repeat remains" }
        remaining--
    }

    companion object {
        fun single() = RepeatCounter(false, 1)
        fun forPlays(plays: Int) =
            if (plays == RepeatSettings.INFINITE) RepeatCounter(true, RepeatSettings.INFINITE)
            else RepeatCounter(false, plays.coerceAtLeast(1))
    }
}
