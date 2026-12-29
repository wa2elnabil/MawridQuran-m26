package com.mawrid.quran.audio

import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings

/** Everything needed to start (or restart) playback. */
data class PlayRequest(
    val surah: Int,
    val surahTitle: String,
    val ayahCount: Int,
    val reciterId: String,
    val tappedAyah: Int,
    val repeat: RepeatSettings = RepeatSettings(),
    val speed: Float = 1f,
    /** Resolved by [AudioController]; callers leave the defaults. */
    val startAyah: Int = tappedAyah,
    val endAyah: Int = ayahCount
) {
    /** Range actually played for the chosen repeat scope. */
    fun resolved(): PlayRequest {
        val safeAyahCount = ayahCount.coerceAtLeast(1)
        val safeTappedAyah = tappedAyah.coerceIn(1, safeAyahCount)

        val (start, end) = when (repeat.scope) {
            RepeatScope.OFF -> safeTappedAyah to safeAyahCount
            RepeatScope.AYAH -> safeTappedAyah to safeTappedAyah
            RepeatScope.RANGE -> {
                val a = repeat.rangeStart.coerceIn(1, safeAyahCount)
                val b = repeat.rangeEnd.coerceIn(a, safeAyahCount)
                a to b
            }
            RepeatScope.SURAH -> 1 to safeAyahCount
        }

        return copy(
            tappedAyah = safeTappedAyah,
            ayahCount = safeAyahCount,
            startAyah = start,
            endAyah = end,
            speed = speed.coerceIn(0.5f, 2f)
        )
    }

    /** Number of times the range is played. */
    val plays: Int
        get() = if (repeat.scope == RepeatScope.OFF) 1 else repeat.count
}
