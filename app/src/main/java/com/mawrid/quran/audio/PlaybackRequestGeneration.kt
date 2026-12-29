package com.mawrid.quran.audio

/**
 * Monotonic token for invalidating asynchronous playback work when a newer
 * request or Stop/release supersedes it.
 *
 * Playback speed changes deliberately do not advance this generation: they
 * update request parameters without invalidating the in-flight request.
 */
internal class PlaybackRequestGeneration {
    private var value = 0L

    fun next(): Long {
        value += 1L
        return value
    }

    fun invalidate(): Long = next()

    fun current(): Long = value

    fun isCurrent(token: Long): Boolean = token == value
}
