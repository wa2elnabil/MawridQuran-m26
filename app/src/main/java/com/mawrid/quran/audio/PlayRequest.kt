package com.mawrid.quran.audio
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.domain.model.RepeatMode

data class PlaybackAyah(val surah: Int, val ayah: Int, val surahTitle: String, val ayahCount: Int)

data class PlayRequest(
    val surah: Int, val surahTitle: String, val ayahCount: Int, val reciterId: String,
    val tappedAyah: Int, val repeat: RepeatSettings = RepeatSettings(), val speed: Float = 1f,
    val startAyah: Int = tappedAyah, val endAyah: Int = ayahCount,
    /** Ordered playlist for cross-surah targets such as a Juz. */
    val playlist: List<PlaybackAyah> = emptyList()
) {
    fun resolved(): PlayRequest {
        val count = ayahCount.coerceAtLeast(1)
        val tapped = tappedAyah.coerceIn(1, count)
        val (start, end) = when (repeat.scope) {
            RepeatScope.WORD, RepeatScope.AYAH -> tapped to tapped
            RepeatScope.RANGE -> {
                val from = repeat.rangeStart.coerceIn(1, count)
                from to repeat.rangeEnd.coerceIn(from, count)
            }
            RepeatScope.SURAH, RepeatScope.OFF -> 1 to count
            RepeatScope.JUZ -> playlist.firstOrNull()?.ayah?.let { it to it } ?: (tapped to tapped)
        }
        return copy(tappedAyah=tapped, ayahCount=count, startAyah=start, endAyah=end,
            speed=speed.coerceIn(0.5f,2f), playlist=playlist.toList())
    }
    val plays: Int get() = if (repeat.mode == RepeatMode.OFF) 1 else repeat.count
}
