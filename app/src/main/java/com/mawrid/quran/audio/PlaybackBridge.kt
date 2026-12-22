package com.mawrid.quran.audio

/**
 * Process-local link between AudioController (UI side) and
 * QuranPlaybackService (session side).
 *
 * Lets lock-screen, notification, and headset buttons show the current Ayah
 * and skip Ayah-by-Ayah even though a whole Surah is a single media item.
 */
object PlaybackBridge {

    data class NowPlaying(
        val title: String,
        val subtitle: String
    )

    @Volatile
    var nowPlaying: NowPlaying? = null
        private set

    /** +1 = next Ayah, -1 = previous Ayah. Set by AudioController. */
    @Volatile
    var onSkip: ((Int) -> Unit)? = null

    /** Set by the service's player wrapper; called on the main thread. */
    @Volatile
    var onMetadataChanged: (() -> Unit)? = null

    fun update(nowPlaying: NowPlaying?) {
        this.nowPlaying = nowPlaying
        onMetadataChanged?.invoke()
    }
}