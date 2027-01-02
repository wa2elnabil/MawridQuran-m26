
package com.mawrid.quran.audio

/**
 * Media3 session client: play a surah range, skip ayahs, speed, and repeats.
 * Local chapter files are preferred when present; otherwise streams.
 */

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatMode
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

/**
 * Connects to [QuranPlaybackService].
 *
 * Chapter mode (preferred): one continuous recording per Surah, with real
 * Ayah and word timings and range clipping.
 *
 * Ayah mode (fallback): playlist of individual Ayah recordings. Word
 * highlighting is unavailable in this mode because there are no timings.
 *
 * This controller is application-scoped. Do not release it from Activity
 * onDestroy(), because Activity recreation must not terminate playback.
 */
@androidx.media3.common.util.UnstableApi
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

    private val requestGeneration = PlaybackRequestGeneration()
    private var req: PlayRequest? = null
    private var timing: ChapterTiming? = null
    private var chapterMode = false
    private var clipStart = 0L
    private var playlistAyahs: List<PlaybackAyah> = emptyList()

    private var loadJob: Job? = null
    private var pauseJob: Job? = null

    private var repeatCounter = RepeatCounter.single()

    private val ticker = object : Runnable {
        override fun run() {
            tick()

            if (controller != null && _state.value.isPlaying && chapterMode && timing != null) {
                handler.postDelayed(this, 80L)
            }
        }
    }

    // ---- connection ---------------------------------------------------------------------------

    private val listener = object : Player.Listener {

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // Media3 may deliver a queued "playing" callback after Stop has
            // cleared the request. Never let that stale event resurrect the
            // playback UI or restart word-sync ticker state.
            if (req == null && isPlaying) return

            _state.value = _state.value.copy(
                isPlaying = isPlaying,
                isLoading = false
            )

            handler.removeCallbacks(ticker)

            if (isPlaying && chapterMode && timing != null) {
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

        override fun onMediaItemTransition(
            mediaItem: MediaItem?,
            reason: Int
        ) {
            // Ignore delayed player callbacks after Stop has cleared the request.
            if (req == null) return

            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                val currentRequest = req ?: return
                if (!repeatCounter.isInfinite && repeatCounter.shouldRepeat) {
                    repeatCounter.consumeFiniteRepeat()
                    if (repeatCounter.remaining <= 1) controller?.repeatMode = Player.REPEAT_MODE_OFF
                    _state.value = _state.value.copy(repeatRemaining = repeatCounter.remaining.coerceAtLeast(0))
                }
                if (currentRequest.repeat.mode == RepeatMode.CURRENT_SCOPE) resetToRangeStart()
                else if (!chapterMode) publishPlaylistLocation(mediaItem)
                return
            }
            if (!chapterMode) {
                val currentRequest = req ?: return
                if (
                    currentRequest.repeat.mode == RepeatMode.EACH_AYAH &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    val currentIndex = controller?.currentMediaItemIndex ?: -1
                    val current = playlistAyahs.getOrNull(currentIndex)
                    val remaining = if (current != null) {
                        (currentIndex until playlistAyahs.size).takeWhile { index ->
                            val item = playlistAyahs[index]
                            item.surah == current.surah && item.ayah == current.ayah
                        }.size.coerceAtLeast(1)
                    } else {
                        currentRequest.repeat.count
                    }
                    _state.value = _state.value.copy(repeatRemaining = remaining)
                }
                publishPlaylistLocation(mediaItem)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // A delayed error after Stop must not resurrect a cleared playback state.
            if (req == null) return

            // A failed item can no longer provide meaningful word timing.
            // Stop the ticker and clear transient playback highlights while
            // retaining the session/request so the UI can present the error.
            handler.removeCallbacks(ticker)
            pauseJob?.cancel()
            pauseJob = null
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                inPause = false,
                activeWord = -1,
                wordSync = false,
                error = error.message ?: "Playback error"
            )
            android.util.Log.e("AudioController", "Media playback failed", error)
        }
    }

    /**
     * Fails every coroutine waiting for the MediaController connection.
     * Called on the main thread.
     */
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
            android.util.Log.e(
                "AudioController",
                "MediaController connection failed",
                cause
            )

            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                inPause = false,
                error = "Could not connect to the audio service: " +
                    (cause.message ?: cause.javaClass.simpleName)
            )
        }
    }

    /**
     * Connects to the playback service or waits for an existing connection.
     *
     * Every waiting coroutine is either resumed with the connected controller
     * or completed exceptionally. Cancellation removes that coroutine from
     * the pending list.
     */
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
                handler.post {
                    waiters.remove(continuation)
                }
            }

            if (connecting) {
                return@suspendCancellableCoroutine
            }

            connecting = true

            try {
                val token = SessionToken(
                    context,
                    ComponentName(context, QuranPlaybackService::class.java)
                )

                val future = MediaController.Builder(context, token).buildAsync()

                future.addListener(
                    {
                        // MediaController state and pending continuations are
                        // managed on the main thread.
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

    /**
     * Terminal cleanup.
     *
     * This is not an Activity lifecycle callback. It should only be called
     * when the application is intentionally disposing this controller.
     */
    fun release() {
        if (released) return

        released = true
        requestGeneration.invalidate()

        handler.removeCallbacks(ticker)

        loadJob?.cancel()
        loadJob = null

        pauseJob?.cancel()
        pauseJob = null

        val pending = waiters.toList()
        waiters.clear()

        pending.forEach {
            it.cancel(
                CancellationException("Audio controller has been released")
            )
        }

        controller?.removeListener(listener)
        controller?.release()
        controller = null

        connecting = false

        req = null
        timing = null
        chapterMode = false
        clipStart = 0L
        playlistAyahs = emptyList()
        repeatCounter = RepeatCounter.single()
        PlaybackBridge.onSkip = null
        PlaybackBridge.update(null)

        _state.value = PlaybackState()

        scope.cancel()
    }

    // ---- public API ----------------------------------------------------------------------------

    /**
     * Plays one word using the exact word segment published for this reciter.
     * No estimated or approximate word timings are used.
     */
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
            repeat = request.repeat.copy(scope = RepeatScope.WORD)
        ).resolved()
        val generation = requestGeneration.next()

        loadJob?.cancel()
        pauseJob?.cancel()

        req = wordRequest
        handler.removeCallbacks(ticker)
        controller?.pause()
        timing = null
        chapterMode = false
        clipStart = 0L
        playlistAyahs = emptyList()
        repeatCounter = RepeatCounter.forPlays(wordRequest.plays)
        PlaybackBridge.onSkip = { delta ->
            skipAyah(delta)
        }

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
            repeatCount = wordRequest.plays,
            repeatRemaining = repeatCounter.remaining,
            reciterId = wordRequest.reciterId,
            speed = wordRequest.speed,
            wordSync = false,
            gapless = false
        )

        loadJob = scope.launch {
            try {
                val reciter = Reciter.byId(wordRequest.reciterId)
                val chapterTiming = chapters.timing(
                    reciter,
                    wordRequest.surah
                )?.takeIf { it.coversAyahCount(wordRequest.ayahCount) }
                    ?: throw IllegalStateException(
                    "Word playback is unavailable for this reciter: exact word timings are not available."
                )

                val ayahTiming = chapterTiming.forAyah(
                    wordRequest.tappedAyah
                ) ?: throw IllegalStateException(
                    "Word playback is unavailable: exact timings for this ayah are not available."
                )

                val segment = ayahTiming.words.firstOrNull {
                    it.word == wordNumber
                } ?: throw IllegalStateException(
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

                if (!isActive || !requestGeneration.isCurrent(generation)) return@launch

                val connectedController = awaitController()
                val activeRequest = req?.takeIf {
                    requestGeneration.isCurrent(generation)
                } ?: return@launch
                if (!isActive) return@launch

                val localFile = AudioStorage.localChapter(
                    context,
                    reciter.id,
                    wordRequest.surah,
                    chapterTiming.audioUrl
                )

                val uri = if (localFile != null) {
                    Uri.fromFile(localFile)
                } else {
                    Uri.parse(chapterTiming.audioUrl)
                }

                val item = MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(
                        "${activeRequest.surah}:word:${activeRequest.tappedAyah}:$wordNumber"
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

                connectedController.repeatMode = Player.REPEAT_MODE_OFF
                connectedController.setMediaItem(item)
                connectedController.setPlaybackSpeed(activeRequest.speed)
                connectedController.prepare()
                connectedController.play()

                _state.value = _state.value.copy(
                    hasSession = true,
                    isLoading = false,
                    isPlaying = true,
                    ayahNumber = wordRequest.tappedAyah,
                    activeWord = wordNumber - 1,
                    wordSync = true,
                    gapless = false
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

                if (requestGeneration.isCurrent(generation)) {
                    handler.removeCallbacks(ticker)
                    req = null
                    controller?.stop()
                    controller?.clearMediaItems()
                    timing = null
                    chapterMode = false
                    clipStart = 0L
                    playlistAyahs = emptyList()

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
        val generation = requestGeneration.next()

        loadJob?.cancel()
        pauseJob?.cancel()

        req = resolvedRequest
        handler.removeCallbacks(ticker)
        controller?.pause()
        timing = null
        chapterMode = false
        clipStart = 0L
        playlistAyahs = emptyList()

        repeatCounter = RepeatCounter.forPlays(resolvedRequest.plays)

        PlaybackBridge.onSkip = { delta ->
            skipAyah(delta)
        }

        _state.value = _state.value.copy(
            hasSession = true,
            isLoading = true,
            isPlaying = false,
            inPause = false,
            error = null,
            surahId = resolvedRequest.surah,
            ayahNumber = resolvedRequest.startAyah,
            activeWord = -1,
            rangeStartAyah = resolvedRequest.startAyah,
            rangeEndAyah = resolvedRequest.endAyah,
            repeatCount = if (repeatCounter.isInfinite) {
                RepeatSettings.INFINITE
            } else {
                resolvedRequest.plays
            },
            repeatRemaining = if (repeatCounter.isInfinite) {
                RepeatSettings.INFINITE
            } else {
                repeatCounter.remaining
            },
            reciterId = resolvedRequest.reciterId,
            speed = resolvedRequest.speed,
            wordSync = false,
            gapless = false
        )

        loadJob = scope.launch {
            try {
                val reciter = Reciter.byId(resolvedRequest.reciterId)

                val chapterTiming = if (
                    resolvedRequest.repeat.scope == RepeatScope.JUZ ||
                    resolvedRequest.repeat.mode == RepeatMode.EACH_AYAH
                ) null else chapters.timing(reciter, resolvedRequest.surah)
                    ?.takeIf { it.coversAyahCount(resolvedRequest.ayahCount) }

                // A newer play request may have superseded this one.
                if (!isActive || !requestGeneration.isCurrent(generation)) return@launch

                timing = chapterTiming
                chapterMode = chapterTiming != null

                val connectedController = awaitController()

                // Do not start an obsolete request after a newer request.
                val activeRequest = req?.takeIf {
                    requestGeneration.isCurrent(generation)
                } ?: return@launch
                if (!isActive) return@launch

                if (chapterTiming != null) {
                    startChapter(
                        connectedController,
                        activeRequest,
                        reciter,
                        chapterTiming
                    )
                } else {
                    startAyahs(
                        connectedController,
                        activeRequest,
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

                if (requestGeneration.isCurrent(generation)) {
                    handler.removeCallbacks(ticker)
                    controller?.stop()
                    controller?.clearMediaItems()
                    req = null
                    timing = null
                    chapterMode = false
                    clipStart = 0L
                    playlistAyahs = emptyList()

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
        val currentController = controller ?: return

        if (_state.value.inPause) {
            pauseJob?.cancel()

            _state.value = _state.value.copy(
                inPause = false,
                activeWord = -1
            )

            currentController.seekTo(0L)
            currentController.play()
            return
        }

        if (currentController.playbackState == Player.STATE_ENDED) {
            // A completed session can be replayed without creating a new request.
            // Restore exact word-sync mode before restarting the same timed clip.
            _state.value = _state.value.copy(
                inPause = false,
                activeWord = -1,
                wordSync = chapterMode && timing?.hasWordSegments == true
            )
            currentController.seekTo(0L)
            currentController.play()
            return
        }

        if (currentController.isPlaying) {
            currentController.pause()
        } else {
            currentController.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    /**
     * Stop is different from pause:
     * - cancel pending loading and repeat-delay jobs;
     * - stop and clear the Media3 playlist;
     * - remove the notification/headset skip callback;
     * - clear the current request so a stale callback cannot restart it.
     */
    fun stop() {
        requestGeneration.invalidate()
        loadJob?.cancel()
        loadJob = null

        pauseJob?.cancel()
        pauseJob = null

        req = null
        timing = null
        chapterMode = false
        clipStart = 0L
        playlistAyahs = emptyList()
        repeatCounter = RepeatCounter.single()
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

    /**
     * Update repeat count/settings without starting a new playback request.
     * The current media position is preserved. For finite EACH_AYAH playlists,
     * rebuild only the unplayed tail, retaining the current ayah and timestamp.
     */
    fun updateRepeatSettings(settings: RepeatSettings) {
        val currentRequest = req ?: return
        val updatedRequest = currentRequest.copy(repeat = settings).resolved()
        req = updatedRequest
        repeatCounter = RepeatCounter.forPlays(updatedRequest.plays)

        val mediaController = controller
        if (
            mediaController != null &&
            !chapterMode &&
            currentRequest.repeat.mode == RepeatMode.EACH_AYAH &&
            settings.mode == RepeatMode.EACH_AYAH &&
            !repeatCounter.isInfinite &&
            playlistAyahs.isNotEmpty()
        ) {
            val currentIndex = mediaController.currentMediaItemIndex
                .coerceIn(0, playlistAyahs.lastIndex)
            val currentPosition = mediaController.currentPosition.coerceAtLeast(0L)
            val wasPlaying = mediaController.isPlaying
            val tail = playlistAyahs.drop(currentIndex)
            val distinctTail = tail.fold(mutableListOf<PlaybackAyah>()) { acc, ayah ->
                if (acc.lastOrNull()?.let { it.surah == ayah.surah && it.ayah == ayah.ayah } != true) {
                    acc += ayah
                }
                acc
            }
            val currentMediaItems = distinctTail.mapIndexed { index, ayah ->
                val sourceIndex = (currentIndex + tail.indexOfFirst {
                    it.surah == ayah.surah && it.ayah == ayah.ayah
                }).coerceIn(0, mediaController.mediaItemCount - 1)
                ayah to mediaController.getMediaItemAt(sourceIndex)
            }
            playlistAyahs = currentMediaItems.flatMapIndexed { index, pair ->
                List(repeatCounter.remaining) { pair.first }
            }
            val rebuiltItems = currentMediaItems.flatMapIndexed { index, pair ->
                List(repeatCounter.remaining) { pair.second }
            }
            mediaController.repeatMode = Player.REPEAT_MODE_OFF
            mediaController.setMediaItems(rebuiltItems, 0, currentPosition)
            mediaController.prepare()
            if (wasPlaying) mediaController.play() else mediaController.pause()
        } else if (mediaController != null) {
            // CURRENT_SCOPE loops are driven by onEnded(); EACH_AYAH infinite
            // remains delegated to Media3's per-item repeat mode.
            mediaController.repeatMode = if (
                settings.mode == RepeatMode.EACH_AYAH && repeatCounter.isInfinite
            ) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }

        _state.value = _state.value.copy(
            repeatCount = if (repeatCounter.isInfinite) RepeatSettings.INFINITE else updatedRequest.plays,
            repeatRemaining = repeatCounter.remaining
        )
    }


    /** Move one Ayah forward/backward (notification, headset and on-screen buttons). */
    fun skipAyah(delta: Int) {
        val currentRequest = req ?: return

        if (delta == 0) return

        if (!chapterMode && playlistAyahs.isNotEmpty()) {
            val mediaController = controller ?: return
            val currentIndex = mediaController.currentMediaItemIndex.coerceIn(0, playlistAyahs.lastIndex)
            val current = playlistAyahs[currentIndex]
            val distinctAyahIndices = playlistAyahs.indices.filter { index ->
                val item = playlistAyahs[index]
                item.surah != current.surah || item.ayah != current.ayah
            }
            val nextDistinctIndex = if (delta > 0) {
                distinctAyahIndices.firstOrNull { it > currentIndex }
            } else {
                distinctAyahIndices.lastOrNull { it < currentIndex }
            }
            val nextIndex = nextDistinctIndex ?: return
            mediaController.seekTo(nextIndex, 0L)
            val target = playlistAyahs[nextIndex]
            _state.value = _state.value.copy(surahId = target.surah, ayahNumber = target.ayah, activeWord = -1)
            publishNowPlaying()
            return
        }
        if (
            chapterMode &&
            currentRequest.repeat.scope != RepeatScope.AYAH &&
            currentRequest.repeat.scope != RepeatScope.WORD
        ) {
            val targetAyah = (_state.value.ayahNumber + delta)
                .coerceIn(currentRequest.startAyah, currentRequest.endAyah)
            if (targetAyah == _state.value.ayahNumber) return
            val targetPosition = timing?.startOf(targetAyah) ?: return
            controller?.seekTo((targetPosition - clipStart).coerceAtLeast(0L))
            _state.value = _state.value.copy(
                ayahNumber = targetAyah,
                activeWord = -1
            )
            publishNowPlaying()
            return
        }
        val nextAyah = (_state.value.ayahNumber + delta).coerceIn(1, currentRequest.ayahCount)
        play(currentRequest.copy(
            tappedAyah = nextAyah,
            repeat = currentRequest.repeat.copy(scope = RepeatScope.AYAH)
        ))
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

        val localFile = AudioStorage.localChapter(
            context,
            reciter.id,
            request.surah,
            chapterTiming.audioUrl
        )

        val uri = if (localFile != null) {
            Uri.fromFile(localFile)
        } else {
            Uri.parse(chapterTiming.audioUrl)
        }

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
            val clippingBuilder =
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startPosition)

            if (endPosition != null) {
                clippingBuilder.setEndPositionMs(endPosition)
            }

            mediaItemBuilder.setClippingConfiguration(
                clippingBuilder.build()
            )
        }

        // CURRENT_SCOPE repetition is handled by onEnded(), including finite
        // counts and configured pauses. Media3's REPEAT_MODE_ONE bypasses the
        // end-of-item callback and can leave finite repeats running forever.
        mediaController.repeatMode = Player.REPEAT_MODE_OFF

        mediaController.setMediaItem(mediaItemBuilder.build())
        mediaController.setPlaybackSpeed(request.speed)
        mediaController.prepare()
        mediaController.play()

        _state.value = _state.value.copy(
            ayahNumber = startAyah,
            wordSync = chapterTiming.hasWordSegments,
            gapless = true
        )

        publishNowPlaying()
    }

    private fun tick() {
        val mediaController = controller ?: return
        val chapterTiming = timing ?: return

        if (!chapterMode) return

        val absolutePosition =
            clipStart + mediaController.currentPosition.coerceAtLeast(0L)

        val currentRequest = req ?: return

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
            oldState.activeWord != word
        ) {
            _state.value = oldState.copy(
                ayahNumber = ayah,
                activeWord = word
            )

            if (oldState.ayahNumber != ayah) {
                publishNowPlaying()
            }
        }
    }

    // ---- Ayah (fallback) mode ------------------------------------------------------------------

    private fun startAyahs(
        mediaController: MediaController,
        request: PlayRequest,
        reciter: Reciter
    ) {
        val requestedAyahs = request.playlist.ifEmpty {
            (request.startAyah..request.endAyah).map {
                PlaybackAyah(request.surah, it, request.surahTitle, request.ayahCount)
            }
        }
        val finiteEachAyahRepeat =
            request.repeat.mode == RepeatMode.EACH_AYAH &&
                !repeatCounter.isInfinite
        // Expand finite per-ayah repeats into consecutive playlist entries.
        // This avoids toggling Media3 REPEAT_MODE_ONE during its repeat callback,
        // which can race the player's transition/end lifecycle.
        playlistAyahs = if (finiteEachAyahRepeat) {
            requestedAyahs.flatMap { ayah ->
                List(repeatCounter.remaining) { ayah }
            }
        } else {
            requestedAyahs
        }
        val items = playlistAyahs.map { target ->
            val file = AudioStorage.localAyah(context, reciter.id, target.surah, target.ayah)
            val uri = if (file != null) Uri.fromFile(file) else Uri.parse(reciter.audioUrl(target.surah, target.ayah))
            MediaItem.Builder().setUri(uri).setMediaId("${target.surah}:${target.ayah}")
                .setMediaMetadata(MediaMetadata.Builder().setTitle(target.surahTitle)
                    .setArtist(reciter.nameEn).build()).build()
        }
        val infiniteEachAyahRepeat =
            request.repeat.mode == RepeatMode.EACH_AYAH && repeatCounter.isInfinite
        // EACH_AYAH infinite repeat is per-item; CURRENT_SCOPE is looped by
        // onEnded() so finite and infinite scope repeats share one code path.
        mediaController.repeatMode = if (infiniteEachAyahRepeat) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        mediaController.setMediaItems(items, 0, 0L)
        mediaController.setPlaybackSpeed(request.speed)
        mediaController.prepare()
        mediaController.play()

        val first = playlistAyahs.first()
        _state.value = _state.value.copy(
            surahId = first.surah, ayahNumber = first.ayah,
            wordSync = false, gapless = false
        )

        publishNowPlaying()
    }

    // ---- repeat handling -----------------------------------------------------------------------

    private fun resetToRangeStart() {
        val currentRequest = req ?: return

        val first = playlistAyahs.firstOrNull()
        _state.value = _state.value.copy(
            surahId = first?.surah ?: currentRequest.surah,
            ayahNumber = first?.ayah ?: currentRequest.startAyah,
            activeWord = -1
        )

        publishNowPlaying()
    }

    private fun onEnded() {
        val currentRequest = req ?: return
        val mediaController = controller ?: return

        if (currentRequest.repeat.mode == RepeatMode.CURRENT_SCOPE && repeatCounter.shouldRepeat) {
            val generation = requestGeneration.current()
            if (!repeatCounter.isInfinite) {
                repeatCounter.consumeFiniteRepeat()
                _state.value = _state.value.copy(
                    repeatRemaining = repeatCounter.remaining
                )
            }

            val pauseDuration = currentRequest.repeat.pauseMs.toLong()

            pauseJob?.cancel()

            pauseJob = scope.launch {
                if (pauseDuration > 0L) {
                    _state.value = _state.value.copy(
                        inPause = true,
                        activeWord = -1
                    )

                    delay(pauseDuration)

                    _state.value = _state.value.copy(inPause = false)
                }

                // Stop or a newer play request may have replaced this one.
                if (!requestGeneration.isCurrent(generation)) return@launch

                mediaController.seekTo(0, 0L)
                resetToRangeStart()
                mediaController.play()
            }
        } else {
            handler.removeCallbacks(ticker)
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                inPause = false,
                activeWord = -1,
                wordSync = false
            )
        }
    }

    private fun publishPlaylistLocation(mediaItem: MediaItem?) {
        val parts = mediaItem?.mediaId?.split(":") ?: return
        val surah = parts.getOrNull(0)?.toIntOrNull() ?: return
        val ayah = parts.getOrNull(1)?.toIntOrNull() ?: return
        _state.value = _state.value.copy(surahId = surah, ayahNumber = ayah, activeWord = -1)
        publishNowPlaying()
    }

    private fun publishNowPlaying() {
        val currentRequest = req ?: return
        val reciter = Reciter.byId(currentRequest.reciterId)
        val ayah = _state.value.ayahNumber

        PlaybackBridge.update(
            PlaybackBridge.NowPlaying(
                title = playlistAyahs.firstOrNull { it.surah == _state.value.surahId }?.surahTitle
                    ?: currentRequest.surahTitle,
                subtitle = "Ayah $ayah · ${reciter.nameEn}"
            )
        )
    }

    companion object {
        /** True when the continuous file + timings for this Surah are fully on disk. */
        fun hasLocalChapter(
            context: Context,
            reciterId: String,
            surah: Int
        ): Boolean {
            return AudioStorage.localChapter(
                context,
                reciterId,
                surah
            ) != null && AudioStorage.timingFile(
                context,
                reciterId,
                surah
            ).exists()
        }
    }
}
