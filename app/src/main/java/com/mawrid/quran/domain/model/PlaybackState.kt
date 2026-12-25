// app/src/main/java/com/mawrid/quran/domain/model/PlaybackState.kt

package com.mawrid.quran.domain.model

enum class RepeatScope { OFF, AYAH, RANGE, SURAH }

/** Where the current segment is being served from. */
enum class AudioSource { UNKNOWN, DOWNLOADED, STREAMING, MIXED }

/** Repeat controls shown on the reader page. count == INFINITE loops forever. */
data class RepeatSettings(
    val scope: RepeatScope = RepeatScope.OFF,
    val count: Int = 1,
    val pauseMs: Int = 0,
    val rangeStart: Int = 1,
    val rangeEnd: Int = 1
) {
    companion object { const val INFINITE = -1 }
}

data class PlaybackState(
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val inPause: Boolean = false,
    val hasSession: Boolean = false,
    val surahId: Int = 1,
    val ayahNumber: Int = 1,
    /** 0-based Quran.com word index of the word being recited, -1 if unknown */
    val activeWord: Int = -1,
    val wordSync: Boolean = false,
    val gapless: Boolean = false,
    val speed: Float = 1.0f,
    val repeatCount: Int = 1,
    val repeatRemaining: Int = 1,
    val rangeStartAyah: Int = 1,
    val rangeEndAyah: Int = 1,
    val reciterId: String = Reciter.ALL.first().id,
    val error: String? = null,
    /** Clip-relative position (chapter mode) or item-relative (ayah mode). */
    val currentPositionMs: Long = 0L,
    /** Duration of the current segment. 0 when unknown. */
    val durationMs: Long = 0L,
    val audioSource: AudioSource = AudioSource.UNKNOWN
)