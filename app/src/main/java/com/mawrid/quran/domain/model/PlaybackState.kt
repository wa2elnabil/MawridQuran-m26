package com.mawrid.quran.domain.model
/** Playback target; independent from repeat behavior. */
enum class RepeatScope { WORD, AYAH, RANGE, SURAH, JUZ, OFF }
/** Repetition policy for the selected target. */
enum class RepeatMode { OFF, EACH_AYAH, CURRENT_SCOPE }
data class RepeatSettings(
    val scope: RepeatScope = RepeatScope.SURAH,
    val mode: RepeatMode = RepeatMode.OFF,
    val count: Int = 1,
    val pauseMs: Int = 0,
    val rangeStart: Int = 1,
    val rangeEnd: Int = 1
) {
    constructor(scope: RepeatScope, count: Int, pauseMs: Int) :
        this(scope, RepeatMode.OFF, count, pauseMs)
    companion object { const val INFINITE = -1 }
}
data class PlaybackState(
    val isPlaying: Boolean = false, val isLoading: Boolean = false, val inPause: Boolean = false,
    val hasSession: Boolean = false, val surahId: Int = 1, val ayahNumber: Int = 1,
    val activeWord: Int = -1, val wordSync: Boolean = false, val gapless: Boolean = false,
    val speed: Float = 1.0f, val repeatCount: Int = 1, val repeatRemaining: Int = 1,
    val rangeStartAyah: Int = 1, val rangeEndAyah: Int = 1,
    val reciterId: String = Reciter.ALL.first().id, val error: String? = null
)
