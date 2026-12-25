package com.mawrid.quran.audio

/**
 * Media3 session client: play a surah range, skip ayahs, speed, repeats,
 * seeking, and progress publication.
 */

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.mawrid.quran.data.audio.AudioStorage
import com.mawrid.quran.data.audio.ChapterAudioRepository
import com.mawrid.quran.data.audio.ChapterTiming
import com.mawrid.quran.domain.model.AudioSource
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class PlayRequest(
    val surah: Int,
    val surahTitle: String,
    val ayahCount: Int,
    val reciterId: String,
    val tappedAyah: Int,
    val repeat: RepeatSettings = RepeatSettings(),
    val speed: Float = 1f,
    val startAyah: Int = tappedAyah,
    val endAyah: Int = ayahCount
) {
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

    val plays: Int
        get() = if (repeat.scope == RepeatScope.OFF) 1 else repeat.count
}

class AudioController(
    private val context: Context,
    private val chapters: ChapterAudioRepository
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private var controller: MediaController? = null
    private var connecting = false
    private var released = false

    private val waiters =
        ArrayList<kotlinx.coroutines.CancellableContinuation<MediaController>>()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var req: PlayRequest? = null
    private var timing: ChapterTiming? = null
    private var chapterMode = false
    private var clipStart = 0L
    private var clipEnd = 0L
    private var playlistAyahs: List<Int> = emptyList()

    private var loadJob: Job? = null
    private var pauseJob: Job? = null

    private var remaining = 1
    private var infinite = false

    /** Set by restoreSession(); consumed on the next prepare(). */
    private var pendingRestorePosition: Long = -1L
    private var pendingRestoreAyah: Int = 1
    private var pendingRestoreRepeatRemaining: Int? = null

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            if (controller != null && (_state.value.isPlaying || chapterMode)) {
                // Keep ticking while chapter mode is active so position updates
                // even in the brief gap between onIsPlayingChanged callbacks.
                handler.postDelayed(this, 200L)
            }
        }
    }

    // ---- connection ---------------------------------------------------------------------------

    private val listener = object : Player.Listener {

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(
                isPlaying = isPlaying,
                isLoading = false
            )

            handler.removeCallbacks(ticker)
            if (isPlaying) {
                handler.post(ticker)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _state.value = _state.value.copy(isLoading = false)
            }
            if (playbackState == Player.STATE_ENDED) {
                onEnded()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                if (!infinite) {
                    remaining--
                    if (remaining <= 1) {
                        controller?.repeatMode = Player.REPEAT_MODE_OFF
                    }
                    _state.value = _state.value.copy(
                        repeatRemaining = remaining.coerceAtLeast(0)
                    )
                }
                resetToRangeStart()
                return
            }

            if (!chapterMode) {
                val id = mediaItem?.mediaId ?: return
                val ayah = id.substringAfter(':', "").toIntOrNull() ?: return
                _state.value = _state.value.copy(
                    ayahNumber = ayah,
                    activeWord = -1
                )
                publishNowPlaying()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                error = error.message ?: "Playback error"
            )
        }
    }

    private fun failPendingConnections(error: Throwable) {
        connecting = false
        val cause = error.cause ?: error
        val pending = waiters.toList()
        waiters.clear()
        pending.forEach { continuation ->
            if (continuation.isActive) {
                continuation.resumeWith(Result.failure(cause))
            }
        }
        if (!released) {
            android.util.Log.e("AudioController", "MediaController connection failed", cause)
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                inPause = false,
                error = "Could not connect to the audio service: " +
                    (cause.message ?: cause.javaClass.simpleName)
            )
        }
    }

    private suspend fun awaitController(): MediaController =
        suspendCancellableCoroutine { continuation ->
            if (released) {
                continuation.cancel(
                    CancellationException("Audio controller has been released")
                )
                return@suspendCancellableCoroutine
            }
            controller?.let {
                continuation.resume(it)
                return@suspendCancellableCoroutine
            }
            waiters.add(continuation)
            continuation.invokeOnCancellation {
                handler.post { waiters.remove(continuation) }
            }
            if (connecting) return@suspendCancellableCoroutine
            connecting = true
            try {
                val token = SessionToken(
                    context,
                    ComponentName(context, QuranPlaybackService::class.java)
                )
                val future = MediaController.Builder(context, token).buildAsync()
                future.addListener(
                    {
                        handler.post {
                            try {
                                val connectedController = future.get()
                                if (released) {
                                    connectedController.release()
                                    connecting = false
                                    val pending = waiters.toList()
                                    waiters.clear()
                                    pending.forEach {
                                        it.cancel(
                                            CancellationException(
                                                "Audio controller has been released"
                                            )
                                        )
                                    }
                                    return@post
                                }
                                controller = connectedController
                                connectedController.addListener(listener)
                                connecting = false
                                val pending = waiters.toList()
                                waiters.clear()
                                pending.forEach { pendingContinuation ->
                                    if (pendingContinuation.isActive) {
                                        pendingContinuation.resume(connectedController)
                                    }
                                }
                            } catch (error: Throwable) {
                                failPendingConnections(error)
                            }
                        }
                    },
                    MoreExecutors.directExecutor()
                )
            } catch (error: Throwable) {
                failPendingConnections(error)
            }
        }

    fun release() {
        if (released) return
        released = true
        handler.removeCallbacks(ticker)
        loadJob?.cancel(); loadJob = null
        pauseJob?.cancel(); pauseJob = null
        val pending = waiters.toList(); waiters.clear()
        pending.forEach {
            it.cancel(CancellationException("Audio controller has been released"))
        }
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        connecting = false
        req = null; timing = null; chapterMode = false
        clipStart = 0L; clipEnd = 0L
        playlistAyahs = emptyList()
        remaining = 1; infinite = false
        pendingRestorePosition = -1L
        pendingRestoreRepeatRemaining = null
        PlaybackBridge.onSkip = null
        PlaybackBridge.update(null)
        _state.value = PlaybackState()
        scope.cancel()
    }

    // ---- public API ----------------------------------------------------------------------------

    /**
     * Sets up UI state for a previously saved session without autoplaying.
     * The next call to [playPause] or [play] will start playback and seek to
     * the saved position.
     */
    fun restoreSession(
        surah: Int,
        surahTitle: String,
        ayahCount: Int,
        ayah: Int,
        startAyah: Int,
        endAyah: Int,
        reciterId: String,
        speed: Float,
        positionMs: Long,
        repeat: RepeatSettings,
        repeatRemaining: Int = repeat.count
    ) {
        if (released) return
        if (_state.value.hasSession) return

        val safeSurah = surah.coerceIn(1, 114)
        val safeAyahCount = ayahCount.coerceAtLeast(1)
        val safeStart = startAyah.coerceIn(1, safeAyahCount)
        val safeEnd = endAyah.coerceIn(safeStart, safeAyahCount)
        val safeAyah = ayah.coerceIn(1, safeAyahCount)
        val safeTappedAyah = if (repeat.scope == RepeatScope.RANGE) {
            safeAyah.coerceIn(safeStart, safeEnd)
        } else {
            safeAyah
        }

        val resolvedRepeat = repeat.copy(
            count = if (repeat.count == RepeatSettings.INFINITE) {
                RepeatSettings.INFINITE
            } else {
                repeat.count.coerceAtLeast(1)
            },
            pauseMs = repeat.pauseMs.coerceAtLeast(0),
            rangeStart = safeStart,
            rangeEnd = safeEnd
        )

        val request = PlayRequest(
            surah = safeSurah,
            surahTitle = surahTitle,
            ayahCount = safeAyahCount,
            reciterId = reciterId,
            tappedAyah = safeTappedAyah,
            repeat = resolvedRepeat,
            speed = speed.coerceIn(0.5f, 2f),
            startAyah = safeStart,
            endAyah = safeEnd
        ).resolved()

        req = request
        infinite = request.plays == RepeatSettings.INFINITE
        remaining = if (infinite) {
            1
        } else {
            repeatRemaining.coerceIn(1, request.plays.coerceAtLeast(1))
        }

        pendingRestorePosition = positionMs.coerceAtLeast(0L)
        pendingRestoreAyah = request.tappedAyah
        pendingRestoreRepeatRemaining = remaining

        val reciter = Reciter.byId(request.reciterId)
        val source = computeSourceForRequest(
            reciter,
            request.surah,
            request.startAyah,
            request.endAyah
        )

        PlaybackBridge.onSkip = { delta -> skipAyah(delta) }

        _state.value = _state.value.copy(
            hasSession = true,
            isLoading = false,
            isPlaying = false,
            inPause = false,
            surahId = request.surah,
            ayahNumber = request.tappedAyah,
            activeWord = -1,
            rangeStartAyah = request.startAyah,
            rangeEndAyah = request.endAyah,
            repeatCount = request.plays,
            repeatRemaining = if (infinite) {
                RepeatSettings.INFINITE
            } else {
                remaining
            },
            reciterId = request.reciterId,
            speed = request.speed,
            wordSync = false,
            gapless = false,
            currentPositionMs = positionMs.coerceAtLeast(0L),
            durationMs = 0L,
            audioSource = source,
            error = null
        )

        publishNowPlaying()
    }

    fun playWord(request: PlayRequest, wordNumber: Int) {
        if (released) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = "Audio controller has been released"
            )
            return
        }
        if (wordNumber < 1) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = "Invalid Quran word number"
            )
            return
        }

        val wordRequest = request.copy(
            repeat = RepeatSettings(RepeatScope.AYAH, 1, 0)
        ).resolved()

        loadJob?.cancel()
        pauseJob?.cancel()

        req = wordRequest
        timing = null
        chapterMode = false
        clipStart = 0L
        clipEnd = 0L
        playlistAyahs = emptyList()
        remaining = 1
        infinite = false
        pendingRestorePosition = -1L
        pendingRestoreRepeatRemaining = null

        PlaybackBridge.onSkip = { delta -> skipAyah(delta) }

        _state.value = _state.value.copy(
            hasSession = true,
            isLoading = true,
            isPlaying = false,
            inPause = false,
            error = null,
            surahId = wordRequest.surah,
            ayahNumber = wordRequest.tappedAyah,
            activeWord = wordNumber - 1,
            rangeStartAyah = wordRequest.tappedAyah,
            rangeEndAyah = wordRequest.tappedAyah,
            repeatCount = 1,
            repeatRemaining = 1,
            reciterId = wordRequest.reciterId,
            speed = wordRequest.speed,
            wordSync = false,
            gapless = false,
            currentPositionMs = 0L,
            durationMs = 0L
        )

        loadJob = scope.launch {
            try {
                val reciter = Reciter.byId(wordRequest.reciterId)
                val chapterTiming = chapters.timing(reciter, wordRequest.surah)
                    ?: throw IllegalStateException(
                        "Word playback is unavailable for this reciter: exact word timings are not available."
                    )
                val ayahTiming = chapterTiming.forAyah(wordRequest.tappedAyah)
                    ?: throw IllegalStateException(
                        "Word playback is unavailable: exact timings for this ayah are not available."
                    )
                val segment = ayahTiming.words.firstOrNull { it.word == wordNumber }
                    ?: throw IllegalStateException(
                        "Word playback is unavailable: no exact timing exists for this word."
                    )
                if (
                    segment.startMs < 0L ||
                    segment.endMs <= segment.startMs ||
                    segment.startMs < ayahTiming.fromMs ||
                    segment.endMs > ayahTiming.toMs + 200L
                ) {
                    throw IllegalStateException(
                        "Word playback is unavailable: the word timing data is invalid."
                    )
                }

                if (!isActive || req != wordRequest) return@launch
                val connectedController = awaitController()
                if (!isActive || req != wordRequest) return@launch

                val localFile = AudioStorage.localChapter(
                    context,
                    reciter.id,
                    wordRequest.surah
                )
                val uri = if (localFile != null) Uri.fromFile(localFile)
                else Uri.parse(chapterTiming.audioUrl)

                val item = MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(
                        "${wordRequest.surah}:word:${wordRequest.tappedAyah}:$wordNumber"
                    )
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(wordRequest.surahTitle)
                            .setArtist(reciter.nameEn)
                            .build()
                    )
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(segment.startMs)
                            .setEndPositionMs(segment.endMs)
                            .build()
                    )
                    .build()

                timing = chapterTiming
                chapterMode = true
                clipStart = segment.startMs
                clipEnd = segment.endMs

                connectedController.repeatMode = Player.REPEAT_MODE_OFF
                connectedController.setMediaItem(item)
                connectedController.setPlaybackSpeed(wordRequest.speed)
                connectedController.prepare()
                connectedController.play()

                _state.value = _state.value.copy(
                    hasSession = true,
                    isLoading = false,
                    isPlaying = true,
                    ayahNumber = wordRequest.tappedAyah,
                    activeWord = wordNumber - 1,
                    wordSync = true,
                    gapless = false,
                    audioSource = if (localFile != null) {
                        AudioSource.DOWNLOADED
                    } else {
                        AudioSource.STREAMING
                    }
                )
                publishNowPlaying()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                android.util.Log.w(
                    "AudioController",
                    "Exact word playback unavailable",
                    error
                )
                if (req == wordRequest) {
                    timing = null
                    chapterMode = false
                    clipStart = 0L
                    clipEnd = 0L
                    _state.value = _state.value.copy(
                        hasSession = false,
                        isPlaying = false,
                        isLoading = false,
                        inPause = false,
                        activeWord = -1,
                        wordSync = false,
                        error = error.message
                            ?: "Exact word playback is unavailable."
                    )
                    PlaybackBridge.onSkip = null
                    PlaybackBridge.update(null)
                }
            }
        }
    }

    fun play(request: PlayRequest) {
        if (released) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = "Audio controller has been released"
            )
            return
        }

        val resolvedRequest = request.resolved()

        loadJob?.cancel()
        pauseJob?.cancel()

        req = resolvedRequest
        infinite = resolvedRequest.plays == RepeatSettings.INFINITE

        val restoring = pendingRestorePosition >= 0L
        val restoredRemaining = pendingRestoreRepeatRemaining

        remaining = if (infinite) {
            1
        } else if (restoring && restoredRemaining != null) {
            restoredRemaining.coerceIn(
                1,
                resolvedRequest.plays.coerceAtLeast(1)
            )
        } else {
            resolvedRequest.plays.coerceAtLeast(1)
        }

        pendingRestoreRepeatRemaining = null

        PlaybackBridge.onSkip = { delta -> skipAyah(delta) }

        val initialAyah = if (restoring) {
            pendingRestoreAyah
        } else {
            resolvedRequest.startAyah
        }

        _state.value = _state.value.copy(
            hasSession = true,
            isLoading = true,
            inPause = false,
            error = null,
            surahId = resolvedRequest.surah,
            ayahNumber = initialAyah,
            activeWord = -1,
            rangeStartAyah = resolvedRequest.startAyah,
            rangeEndAyah = resolvedRequest.endAyah,
            repeatCount = if (infinite) {
                RepeatSettings.INFINITE
            } else {
                resolvedRequest.plays
            },
            repeatRemaining = if (infinite) {
                RepeatSettings.INFINITE
            } else {
                remaining
            },
            reciterId = resolvedRequest.reciterId,
            speed = resolvedRequest.speed,
            wordSync = false,
            gapless = false,
            currentPositionMs = if (restoring) pendingRestorePosition else 0L,
            durationMs = 0L
        )

        loadJob = scope.launch {
            try {
                val reciter = Reciter.byId(resolvedRequest.reciterId)
                val chapterTiming = chapters.timing(reciter, resolvedRequest.surah)
                if (!isActive) return@launch

                timing = chapterTiming
                chapterMode = chapterTiming != null

                val connectedController = awaitController()
                if (!isActive || req != resolvedRequest) return@launch

                if (chapterTiming != null) {
                    startChapter(
                        connectedController,
                        resolvedRequest,
                        reciter,
                        chapterTiming
                    )
                } else {
                    startAyahs(
                        connectedController,
                        resolvedRequest,
                        reciter
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                android.util.Log.e(
                    "AudioController",
                    "play request failed",
                    error
                )
                if (req == resolvedRequest) {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isLoading = false,
                        inPause = false,
                        hasSession = false,
                        activeWord = -1,
                        error = error.message ?: "Could not start playback"
                    )
                    PlaybackBridge.onSkip = null
                    PlaybackBridge.update(null)
                }
            }
        }
    }

    fun playPause() {
        val currentController = controller
        if (currentController == null) {
            // Restored session has no live controller: start playback from saved state.
            val currentRequest = req
            if (currentRequest != null && _state.value.hasSession) {
                play(currentRequest)
            }
            return
        }

        if (_state.value.inPause) {
            pauseJob?.cancel()
            _state.value = _state.value.copy(inPause = false)
            currentController.seekTo(0L)
            currentController.play()
            return
        }

        if (currentController.playbackState == Player.STATE_ENDED) {
            currentController.seekTo(0L)
            currentController.play()
            return
        }

        if (currentController.isPlaying) currentController.pause()
        else currentController.play()
    }

    fun pause() {
        controller?.pause()
    }

    /** Seeks within the current segment (chapter clip or current ayah). */
    fun seekTo(positionMs: Long) {
        val state = _state.value
        if (!state.hasSession) return

        val clamped = if (state.durationMs > 0L) {
            positionMs.coerceIn(0L, state.durationMs)
        } else {
            positionMs.coerceAtLeast(0L)
        }

        val mediaController = controller
        if (mediaController != null) {
            mediaController.seekTo(clamped)
        } else if (pendingRestorePosition >= 0L) {
            pendingRestorePosition = clamped
        }

        _state.value = state.copy(currentPositionMs = clamped)
    }

    fun stop() {
        loadJob?.cancel(); loadJob = null
        pauseJob?.cancel(); pauseJob = null
        req = null; timing = null; chapterMode = false
        clipStart = 0L; clipEnd = 0L
        playlistAyahs = emptyList()
        remaining = 1; infinite = false
        pendingRestorePosition = -1L
        pendingRestoreRepeatRemaining = null

        PlaybackBridge.onSkip = null
        PlaybackBridge.update(null)

        controller?.stop()
        controller?.clearMediaItems()
        handler.removeCallbacks(ticker)

        _state.value = PlaybackState()
    }

    fun setSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2f)
        controller?.setPlaybackSpeed(safeSpeed)
        req = req?.copy(speed = safeSpeed)
        _state.value = _state.value.copy(speed = safeSpeed)
    }

    fun skipAyah(delta: Int) {
        val currentRequest = req ?: return
        if (delta == 0) return

        val nextAyah = (_state.value.ayahNumber + delta)
            .coerceIn(1, currentRequest.ayahCount)

        val nextRepeat = if (currentRequest.repeat.scope == RepeatScope.AYAH) {
            currentRequest.repeat.copy(scope = RepeatScope.AYAH)
        } else {
            currentRequest.repeat.copy(scope = RepeatScope.OFF)
        }

        val nextEnd = if (nextRepeat.scope == RepeatScope.AYAH) {
            nextAyah
        } else {
            currentRequest.ayahCount
        }

        play(
            currentRequest.copy(
                tappedAyah = nextAyah,
                startAyah = nextAyah,
                endAyah = nextEnd,
                repeat = nextRepeat
            )
        )
    }

    // ---- chapter mode --------------------------------------------------------------------------

    private fun startChapter(
        mediaController: MediaController,
        request: PlayRequest,
        reciter: Reciter,
        chapterTiming: ChapterTiming
    ) {
        val first = chapterTiming.ayahs.firstOrNull()?.ayah ?: return
        val last = chapterTiming.ayahs.lastOrNull()?.ayah ?: return

        val startAyah = request.startAyah.coerceIn(first, last)
        val endAyah = request.endAyah.coerceIn(startAyah, last)

        val startPosition = chapterTiming.startOf(startAyah)
        val endPosition = chapterTiming.endOf(endAyah)

        clipStart = startPosition
        clipEnd = endPosition ?: 0L

        val localFile = AudioStorage.localChapter(
            context,
            reciter.id,
            request.surah
        )
        val uri = if (localFile != null) Uri.fromFile(localFile)
        else Uri.parse(chapterTiming.audioUrl)

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(uri)
            .setMediaId("${request.surah}:chapter")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(request.surahTitle)
                    .setArtist(reciter.nameEn)
                    .build()
            )

        if (startPosition > 0L || endPosition != null) {
            val clippingBuilder = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startPosition)
            if (endPosition != null) {
                clippingBuilder.setEndPositionMs(endPosition)
            }
            mediaItemBuilder.setClippingConfiguration(clippingBuilder.build())
        }

        val gaplessRepeat =
            (infinite || remaining > 1) && request.repeat.pauseMs <= 0

        mediaController.repeatMode =
            if (gaplessRepeat) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }

        mediaController.setMediaItem(mediaItemBuilder.build())
        mediaController.setPlaybackSpeed(request.speed)
        mediaController.prepare()
        mediaController.play()

        val restorePos = pendingRestorePosition
        val restoreAyah = pendingRestoreAyah
        val isRestore = restorePos >= 0L
        pendingRestorePosition = -1L

        if (isRestore) {
            val maxPos = if (endPosition != null) {
                (endPosition - startPosition).coerceAtLeast(0L)
            } else {
                restorePos
            }
            mediaController.seekTo(restorePos.coerceIn(0L, maxPos))
        }

        val source = if (localFile != null) {
            AudioSource.DOWNLOADED
        } else {
            AudioSource.STREAMING
        }

        _state.value = _state.value.copy(
            ayahNumber = if (isRestore) restoreAyah else startAyah,
            wordSync = chapterTiming.hasWordSegments,
            gapless = true,
            audioSource = source
        )

        publishNowPlaying()
    }

    private fun tick() {
        val mediaController = controller ?: return

        if (!chapterMode) {
            // Ayah mode: report item-relative position and duration.
            val position = mediaController.currentPosition.coerceAtLeast(0L)
            val duration = mediaController.duration.let { d ->
                if (d == C.TIME_UNSET || d < 0L) 0L else d
            }
            val oldState = _state.value
            if (
                oldState.currentPositionMs != position ||
                oldState.durationMs != duration
            ) {
                _state.value = oldState.copy(
                    currentPositionMs = position,
                    durationMs = duration
                )
            }
            return
        }

        val chapterTiming = timing ?: return
        val currentRequest = req ?: return

        val position = mediaController.currentPosition.coerceAtLeast(0L)
        val playerDuration = mediaController.duration.let { d ->
            if (d == C.TIME_UNSET || d < 0L) 0L else d
        }
        val clipDuration = if (clipEnd > 0L) {
            (clipEnd - clipStart).coerceAtLeast(0L)
        } else {
            playerDuration
        }

        val absolutePosition = clipStart + position
        val location = chapterTiming.ayahAt(absolutePosition)
        val ayah = location.ayah.coerceIn(
            currentRequest.startAyah,
            currentRequest.endAyah
        )
        val word = if (ayah == location.ayah) {
            chapterTiming.wordAt(location, absolutePosition)
        } else {
            -1
        }

        val oldState = _state.value
        if (
            oldState.ayahNumber != ayah ||
            oldState.activeWord != word ||
            oldState.currentPositionMs != position ||
            oldState.durationMs != clipDuration
        ) {
            _state.value = oldState.copy(
                ayahNumber = ayah,
                activeWord = word,
                currentPositionMs = position,
                durationMs = clipDuration
            )
            if (oldState.ayahNumber != ayah) publishNowPlaying()
        }
    }

    // ---- Ayah (fallback) mode ------------------------------------------------------------------

    private fun startAyahs(
        mediaController: MediaController,
        request: PlayRequest,
        reciter: Reciter
    ) {
        playlistAyahs = (request.startAyah..request.endAyah).toList()

        var downloaded = 0
        var streaming = 0

        val items = playlistAyahs.map { ayah ->
            val localFile = AudioStorage.localAyah(
                context,
                reciter.id,
                request.surah,
                ayah
            )
            val uri = if (localFile != null) {
                downloaded++
                Uri.fromFile(localFile)
            } else {
                streaming++
                Uri.parse(reciter.audioUrl(request.surah, ayah))
            }

            MediaItem.Builder()
                .setUri(uri)
                .setMediaId("${request.surah}:$ayah")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(request.surahTitle)
                        .setArtist(reciter.nameEn)
                        .build()
                )
                .build()
        }

        val source = when {
            streaming == 0 && downloaded > 0 -> AudioSource.DOWNLOADED
            downloaded == 0 -> AudioSource.STREAMING
            else -> AudioSource.MIXED
        }

        val singleItem = items.size == 1
        val gaplessRepeat =
            singleItem && (infinite || remaining > 1) &&
                request.repeat.pauseMs <= 0

        mediaController.repeatMode =
            if (gaplessRepeat) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }

        mediaController.setMediaItems(items, 0, 0L)
        mediaController.setPlaybackSpeed(request.speed)
        mediaController.prepare()
        mediaController.play()

        val restorePos = pendingRestorePosition
        val restoreAyah = pendingRestoreAyah
        val isRestore = restorePos >= 0L
        pendingRestorePosition = -1L

        if (isRestore) {
            val idx = playlistAyahs.indexOf(restoreAyah)
            if (idx >= 0) {
                mediaController.seekTo(idx, restorePos)
            }
        }

        _state.value = _state.value.copy(
            ayahNumber = if (isRestore) restoreAyah else request.startAyah,
            wordSync = false,
            gapless = false,
            audioSource = source
        )

        publishNowPlaying()
    }

    // ---- repeat handling -----------------------------------------------------------------------

    private fun resetToRangeStart() {
        val currentRequest = req ?: return
        _state.value = _state.value.copy(
            ayahNumber = currentRequest.startAyah,
            activeWord = -1
        )
        publishNowPlaying()
    }

    private fun onEnded() {
        val currentRequest = req ?: return
        val mediaController = controller ?: return

        if (infinite || remaining > 1) {
            if (!infinite) {
                remaining--
                _state.value = _state.value.copy(
                    repeatRemaining = remaining
                )
            }

            val pauseDuration = currentRequest.repeat.pauseMs.toLong()
            pauseJob?.cancel()
            pauseJob = scope.launch {
                if (pauseDuration > 0L) {
                    _state.value = _state.value.copy(inPause = true)
                    delay(pauseDuration)
                    _state.value = _state.value.copy(inPause = false)
                }
                if (req != currentRequest) return@launch
                mediaController.seekTo(0, 0L)
                resetToRangeStart()
                mediaController.play()
            }
        } else {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                inPause = false
            )
        }
    }

    private fun publishNowPlaying() {
        val currentRequest = req ?: return
        val reciter = Reciter.byId(currentRequest.reciterId)
        val ayah = _state.value.ayahNumber
        PlaybackBridge.update(
            PlaybackBridge.NowPlaying(
                title = currentRequest.surahTitle,
                subtitle = "Ayah $ayah · ${reciter.nameEn}"
            )
        )
    }

    // ---- source detection ----------------------------------------------------------------------

    private fun computeSourceForRequest(
        reciter: Reciter,
        surah: Int,
        startAyah: Int,
        endAyah: Int
    ): AudioSource {
        val hasLocalChapter =
            AudioStorage.localChapter(context, reciter.id, surah) != null
        val hasTiming =
            AudioStorage.timingFile(context, reciter.id, surah).exists()

        if (hasLocalChapter) return AudioSource.DOWNLOADED
        if (hasTiming) return AudioSource.STREAMING

        var downloaded = 0
        var streaming = 0

        for (a in startAyah..endAyah) {
            if (AudioStorage.localAyah(context, reciter.id, surah, a) != null) {
                downloaded++
            } else {
                streaming++
            }
        }

        return when {
            streaming == 0 && downloaded > 0 -> AudioSource.DOWNLOADED
            downloaded == 0 -> AudioSource.STREAMING
            else -> AudioSource.MIXED
        }
    }

    companion object {
        fun hasLocalChapter(
            context: Context,
            reciterId: String,
            surah: Int
        ): Boolean {
            return AudioStorage.localChapter(context, reciterId, surah) != null &&
                AudioStorage.timingFile(context, reciterId, surah).exists()
        }
    }
}