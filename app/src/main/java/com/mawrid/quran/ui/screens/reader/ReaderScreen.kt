package com.mawrid.quran.ui.screens.reader

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.audio.PlayRequest
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.prefs.ReadingProgressStore
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.theme.highlightColorFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun readerErrorSummary(error: Throwable): String {
    var root = error
    val seen = HashSet<Throwable>()

    while (root.cause != null && root.cause !== root && seen.add(root)) {
        root = root.cause!!
    }

    return "${root.javaClass.simpleName}: ${root.message ?: "No error message"}"
}

@Composable
fun ReaderScreen(
    surahId: Int,
    initialAyah: Int,
    showPlayer: Boolean,
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    audioController: AudioController,
    tajweedRepository: TajweedRepository,
    madinahPack: MadinahPack,
    ornamentFonts: OrnamentFonts,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onAnchorPersist: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val isArabic = language == "ar"

    val progressStore = remember(context) {
        ReadingProgressStore(context)
    }

    val mode by prefsStore.readerMode.collectAsState(
        initial = ReaderMode.MUSHAF_PAGE
    )
    val fontSize by prefsStore.fontSizeSp.collectAsState(initial = 28f)
    val reciterId by prefsStore.reciterId.collectAsState(
        initial = "husary_murattal"
    )
    val speed by prefsStore.playbackSpeed.collectAsState(initial = 1f)
    val theme by prefsStore.theme.collectAsState(
        initial = AppTheme.MADINAH_CREAM
    )
    val tajweed by prefsStore.tajweedEnabled.collectAsState(initial = true)
    val pageFontOn by prefsStore.pageFontOn.collectAsState(initial = true)
    val debugOverlay by prefsStore.debugOverlay.collectAsState(initial = false)
    val follow by prefsStore.followAlong.collectAsState(initial = true)
    val playerVisible by prefsStore.playerVisible.collectAsState(initial = false)
    val chromeMode by prefsStore.chromeMode.collectAsState(initial = "auto_toolbar")
    val chromeHideSeconds by prefsStore.chromeHideSeconds.collectAsState(initial = 5)
    val playerExpanded by prefsStore.playerExpanded.collectAsState(initial = false)
    val translationOn by prefsStore.translationOn.collectAsState(initial = false)
    val translationId by prefsStore.translationId.collectAsState(
        initial = UserPrefsStore.DEFAULT_TRANSLATION
    )
    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsState(
        initial = null
    )
    val keepScreenOn by prefsStore.keepScreenOn.collectAsState(initial = false)
    val savedSession by prefsStore.savedSession.collectAsState(initial = null)

    val playback by audioController.state.collectAsState()
    val bookmarks by repository.observeBookmarks().collectAsState(
        initial = emptyList()
    )

    var loadError by remember { mutableStateOf<String?>(null) }

    val index by produceState<QuranIndex?>(null, repository) {
        try {
            value = repository.index()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            android.util.Log.e(
                "MawridReader",
                "Quran index loading failed",
                error
            )
            loadError = "Quran text/index: ${readerErrorSummary(error)}"
        }
    }

    val layout by produceState<MushafLayout?>(null, context) {
        try {
            value = MushafLayout.load(context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            android.util.Log.e(
                "MawridReader",
                "Madinah page layout loading failed",
                error
            )
            loadError = "Madinah page layout: ${readerErrorSummary(error)}"
        }
    }

    val surahList by produceState<List<SurahEntity>>(emptyList(), repository) {
        try {
            value = repository.getSurahs()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            android.util.Log.e(
                "MawridReader",
                "Surah list loading failed",
                error
            )
            loadError = "Surah list: ${readerErrorSummary(error)}"
        }
    }

    val surahs = remember(surahList) {
        surahList.associateBy { it.id }
    }

    fun surahTitle(id: Int): String {
        val surah = surahs[id]
        return if (surah == null) {
            digits(id, isArabic)
        } else if (isArabic) {
            surah.nameAr
        } else {
            surah.nameEn
        }
    }

    var repeat by remember { mutableStateOf(RepeatSettings()) }

    LaunchedEffect(showPlayer) {
        repeat = RepeatSettings(
            prefsStore.repeatScope.first(),
            prefsStore.repeatCount.first(),
            prefsStore.repeatPauseMs.first()
        )

        if (showPlayer) {
            prefsStore.setPlayerVisible(true)
        }
    }

    // Restore a previously saved session without autoplaying.
    LaunchedEffect(savedSession, surahList) {
        if (playback.hasSession) return@LaunchedEffect
        val saved = savedSession ?: return@LaunchedEffect
        val surah = surahs[saved.surah] ?: return@LaunchedEffect

        val restoredRepeat = RepeatSettings(
            scope = saved.repeatScope,
            count = saved.repeatCount,
            pauseMs = saved.repeatPauseMs,
            rangeStart = saved.startAyah,
            rangeEnd = saved.endAyah
        )
        repeat = restoredRepeat

        audioController.restoreSession(
            surah = saved.surah,
            surahTitle = surahTitle(saved.surah),
            ayahCount = surah.ayahCount,
            ayah = saved.ayah,
            startAyah = saved.startAyah,
            endAyah = saved.endAyah,
            reciterId = saved.reciterId,
            speed = saved.speed,
            positionMs = saved.positionMs,
            repeat = restoredRepeat,
            repeatRemaining = saved.repeatRemaining
        )
    }

    // Persist meaningful playback changes immediately, but throttle position-only
    // updates. The controller publishes progress every 200 ms; persisting every
    // tick would create unnecessary DataStore writes.
    LaunchedEffect(audioController, repeat) {
        var lastSavedSnapshot: PlaybackState? = null
        var lastObservedPositionMs: Long? = null
        var lastSaveElapsedMs = 0L

        audioController.state.collect { state ->
            if (!state.hasSession) {
                lastSavedSnapshot = null
                lastObservedPositionMs = null
                return@collect
            }

            val now = SystemClock.elapsedRealtime()

            // Ignore position, duration and word-highlight ticks when comparing
            // meaningful state changes.
            val stableSnapshot = state.copy(
                activeWord = -1,
                currentPositionMs = 0L,
                durationMs = 0L
            )

            val previousPosition = lastObservedPositionMs
            val positionJump = previousPosition != null &&
                kotlin.math.abs(
                    state.currentPositionMs - previousPosition
                ) > 1_500L

            val meaningfulChange = stableSnapshot != lastSavedSnapshot
            val periodicPositionSave = now - lastSaveElapsedMs >= 3_000L

            if (meaningfulChange || positionJump || periodicPositionSave) {
                prefsStore.saveSession(
                    surah = state.surahId,
                    ayah = state.ayahNumber,
                    startAyah = state.rangeStartAyah,
                    endAyah = state.rangeEndAyah,
                    reciterId = state.reciterId,
                    speed = state.speed,
                    positionMs = state.currentPositionMs,
                    repeatScope = repeat.scope,
                    repeatCount = state.repeatCount,
                    repeatPauseMs = repeat.pauseMs,
                    repeatRemaining = state.repeatRemaining
                )

                lastSavedSnapshot = stableSnapshot
                lastSaveElapsedMs = now
            }

            lastObservedPositionMs = state.currentPositionMs
        }
    }

    var anchorSurah by remember(surahId) {
        mutableIntStateOf(surahId)
    }
    var anchorAyah by remember(surahId, initialAyah) {
        mutableIntStateOf(initialAyah)
    }
    var jumpTick by remember { mutableIntStateOf(0) }
    var flashKey by remember {
        mutableIntStateOf(
            if (initialAyah > 1) surahId * 1000 + initialAyah else -1
        )
    }

    var sheet by remember { mutableStateOf<ReaderSheetTarget?>(null) }
    var showJump by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var showFontSlider by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var chromeActivityTick by remember { mutableIntStateOf(0) }

    fun bumpChromeActivity() {
        chromeActivityTick++
        chromeVisible = true
    }

    fun jumpTo(
        surah: Int,
        ayah: Int,
        flash: Boolean = true
    ) {
        anchorSurah = surah.coerceIn(1, 114)
        anchorAyah = ayah.coerceAtLeast(1)
        jumpTick++

        if (flash) {
            flashKey = anchorSurah * 1000 + anchorAyah
        }
    }

    fun startPlayback(
        surah: Int,
        ayah: Int,
        settings: RepeatSettings = repeat
    ) {
        val selectedSurah = surahs[surah] ?: return

        scope.launch {
            prefsStore.setPlayerVisible(true)
        }

        audioController.play(
            PlayRequest(
                surah = surah,
                surahTitle = surahTitle(surah),
                ayahCount = selectedSurah.ayahCount,
                reciterId = reciterId,
                tappedAyah = ayah,
                repeat = settings,
                speed = speed
            )
        )
    }

    LaunchedEffect(surahId, initialAyah) {
        if (anchorSurah != surahId || anchorAyah != initialAyah) {
            anchorSurah = surahId
            anchorAyah = initialAyah
            jumpTick++
        }
    }

    LaunchedEffect(flashKey) {
        if (flashKey > 0) {
            delay(3000)
            flashKey = -1
        }
    }

    LaunchedEffect(
        chromeMode,
        chromeHideSeconds,
        chromeVisible,
        chromeActivityTick,
        showJump,
        showLegend,
        showFontSlider
    ) {
        if (chromeMode == "always" || !chromeVisible) return@LaunchedEffect
        if (showJump || showLegend || showFontSlider) return@LaunchedEffect

        delay(chromeHideSeconds.coerceIn(2, 30) * 1000L)
        chromeVisible = false

        if (chromeMode == "auto_all") {
            prefsStore.setPlayerVisible(false)
        }
    }

    LaunchedEffect(anchorSurah, anchorAyah, index) {
        val currentIndex = index ?: return@LaunchedEffect
        val currentPage = currentIndex.pageOf(anchorSurah, anchorAyah)

        prefsStore.setLastPosition(
            currentPage,
            anchorSurah,
            anchorAyah
        )
        progressStore.recordPageVisited(currentPage)
        onAnchorPersist(anchorSurah, anchorAyah)
    }

    DisposableEffect(view, keepScreenOn, playback.isPlaying) {
        view.keepScreenOn = keepScreenOn || playback.isPlaying
        onDispose {
            view.keepScreenOn = false
        }
    }

    val highlight = highlightColorFor(theme).copy(alpha = 0.55f)

    val tints = remember(bookmarks, flashKey, highlight) {
        HashMap<Int, Color>().also { result ->
            bookmarks.forEach { bookmark ->
                result[bookmark.surahId * 1000 + bookmark.ayahNumber] =
                    BookmarkColors[
                        bookmark.color.coerceIn(0, BookmarkColors.lastIndex)
                    ].copy(alpha = 0.22f)
            }

            if (flashKey > 0) {
                result[flashKey] = highlight.copy(alpha = 0.6f)
            }
        }
    }

    val translationSurah = when {
        mode == ReaderMode.AYAH_SCROLL -> anchorSurah
        playback.hasSession -> playback.surahId
        else -> anchorSurah
    }

    var translations by remember {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }

    LaunchedEffect(translationSurah, translationOn, translationId) {
        translations = if (translationOn) {
            repository.translationsOfSurah(
                translationId,
                translationSurah
            )
        } else {
            emptyMap()
        }
    }

    val currentIndex = index
    val currentLayout = layout
    val anchorPage = currentIndex?.pageOf(anchorSurah, anchorAyah) ?: 1
    val playingKey = if (playback.hasSession) {
        playback.surahId * 1000 + playback.ayahNumber
    } else {
        -1
    }

    Scaffold(topBar = {}) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ReaderViewport(
                mode = mode,
                showFontSlider = showFontSlider,
                fontSize = fontSize,
                onFontSizeChange = { value ->
                    scope.launch { prefsStore.setFontSizeSp(value) }
                },
                loadError = loadError,
                index = currentIndex,
                layout = currentLayout,
                anchorPage = anchorPage,
                surahs = surahs,
                language = language,
                anchorSurah = anchorSurah,
                anchorAyah = anchorAyah,
                jumpTick = jumpTick,
                tajweed = tajweed,
                tajweedRepository = tajweedRepository,
                madinahPack = madinahPack,
                ornamentFonts = ornamentFonts,
                pageFontOn = pageFontOn,
                playback = playback,
                playingKey = playingKey,
                follow = follow,
                highlight = highlight,
                tints = tints,
                repository = repository,
                translations = translations,
                translationOn = translationOn,
                onAnchor = { surah, ayah ->
                    anchorSurah = surah
                    anchorAyah = ayah
                },
                onWordTap = { surah, ayah, word ->
                    sheet = ReaderSheetTarget(surah, ayah, word)
                },
                onGoSurah = { surah ->
                    jumpTo(surah, 1, flash = false)
                }
            )

            ReaderChrome(
                visible = chromeVisible,
                mode = mode,
                page = anchorPage,
                surahName = surahTitle(anchorSurah),
                juz = currentIndex?.get(anchorSurah, anchorAyah)?.ayah?.juz ?: 1,
                hizb = currentIndex?.get(anchorSurah, anchorAyah)?.ayah?.hizb ?: 0,
                isBookmarked = bookmarks.any {
                    it.surahId == anchorSurah && it.ayahNumber == anchorAyah
                },
                tajweed = tajweed,
                translationOn = translationOn,
                follow = follow,
                chromeMode = chromeMode,
                playbackIsPlaying = playback.isPlaying,
                playbackHasSession = playback.hasSession,
                playerVisible = playerVisible,
                onBack = onBack,
                onSearch = onOpenSearch,
                onSettings = onOpenSettings,
                onOpenJump = {
                    bumpChromeActivity()
                    showJump = true
                },
                onTogglePlayer = {
                    bumpChromeActivity()
                    scope.launch {
                        prefsStore.setPlayerVisible(!playerVisible)
                    }
                },
                onToggleBookmark = {
                    bumpChromeActivity()
                    scope.launch {
                        val exists = bookmarks.any {
                            it.surahId == anchorSurah &&
                                it.ayahNumber == anchorAyah
                        }
                        if (exists) {
                            repository.removeBookmark(anchorSurah, anchorAyah)
                        } else {
                            repository.saveBookmark(
                                anchorSurah,
                                anchorAyah,
                                color = 0,
                                note = ""
                            )
                        }
                    }
                },
                onToggleMode = {
                    scope.launch {
                        prefsStore.setReaderMode(
                            if (mode == ReaderMode.AYAH_SCROLL) {
                                ReaderMode.MUSHAF_PAGE
                            } else {
                                ReaderMode.AYAH_SCROLL
                            }
                        )
                    }
                    jumpTick++
                },
                onToggleFontSlider = {
                    showFontSlider = !showFontSlider
                },
                onToggleTajweed = {
                    scope.launch { prefsStore.setTajweedEnabled(!tajweed) }
                },
                onShowLegend = { showLegend = true },
                onToggleTranslation = {
                    scope.launch { prefsStore.setTranslationOn(!translationOn) }
                },
                onToggleFollow = {
                    scope.launch { prefsStore.setFollowAlong(!follow) }
                },
                onImmersive = {
                    chromeVisible = false
                    scope.launch { prefsStore.setPlayerVisible(false) }
                },
                onHideToolbar = { chromeVisible = false },
                onCycleChromeMode = {
                    scope.launch {
                        val next = when (chromeMode) {
                            "always" -> "auto_toolbar"
                            "auto_toolbar" -> "auto_all"
                            else -> "always"
                        }
                        prefsStore.setChromeMode(next)
                    }
                },
                onActivity = ::bumpChromeActivity
            )

            ReaderPlayerOverlay(
                visible = playerVisible,
                state = playback,
                surahTitle = surahTitle(
                    if (playback.hasSession) playback.surahId else anchorSurah
                ),
                ayahCount = surahs[
                    if (playback.hasSession) playback.surahId else anchorSurah
                ]?.ayahCount ?: 1,
                currentAyah = if (playback.hasSession) {
                    playback.ayahNumber
                } else {
                    anchorAyah
                },
                reciterId = reciterId,
                expanded = playerExpanded,
                repeat = repeat,
                followAlong = follow,
                onOpenPlayingLocation = {
                    bumpChromeActivity()
                    if (playback.hasSession) {
                        jumpTo(
                            playback.surahId,
                            playback.ayahNumber,
                            flash = true
                        )
                    }
                },
                onPlayPause = {
                    if (playback.hasSession) {
                        audioController.playPause()
                    } else {
                        startPlayback(anchorSurah, anchorAyah)
                    }
                },
                onPrevious = {
                    if (playback.hasSession) {
                        val surah = playback.surahId
                        val ayah = playback.ayahNumber

                        if (ayah <= 1) {
                            if (surah > 1) {
                                val previousAyah =
                                    surahs[surah - 1]?.ayahCount ?: 1
                                startPlayback(surah - 1, previousAyah)
                                jumpTo(surah - 1, previousAyah, flash = false)
                            }
                        } else {
                            audioController.skipAyah(-1)
                            jumpTo(surah, ayah - 1, flash = false)
                        }
                    } else if (anchorAyah <= 1 && anchorSurah > 1) {
                        val previousAyah =
                            surahs[anchorSurah - 1]?.ayahCount ?: 1
                        jumpTo(anchorSurah - 1, previousAyah, flash = false)
                    } else {
                        jumpTo(
                            anchorSurah,
                            (anchorAyah - 1).coerceAtLeast(1),
                            flash = false
                        )
                    }
                },
                onNext = {
                    if (playback.hasSession) {
                        val surah = playback.surahId
                        val ayah = playback.ayahNumber
                        val count = surahs[surah]?.ayahCount ?: 1

                        if (ayah >= count) {
                            if (surah < 114) {
                                startPlayback(surah + 1, 1)
                                jumpTo(surah + 1, 1, flash = false)
                            }
                        } else {
                            audioController.skipAyah(1)
                            jumpTo(surah, ayah + 1, flash = false)
                        }
                    } else {
                        val count = surahs[anchorSurah]?.ayahCount ?: 1
                        if (anchorAyah >= count && anchorSurah < 114) {
                            jumpTo(anchorSurah + 1, 1, flash = false)
                        } else {
                            jumpTo(
                                anchorSurah,
                                (anchorAyah + 1).coerceAtMost(count),
                                flash = false
                            )
                        }
                    }
                },
                onReplay = {
                    val surah = if (playback.hasSession) {
                        playback.surahId
                    } else {
                        anchorSurah
                    }
                    val ayah = if (playback.hasSession) {
                        playback.ayahNumber
                    } else {
                        anchorAyah
                    }
                    startPlayback(surah, ayah)
                    jumpTo(surah, ayah, flash = false)
                },
                onStop = {
                    audioController.stop()
                    scope.launch { prefsStore.clearSession() }
                },
                onToggleExpand = {
                    scope.launch {
                        prefsStore.setPlayerExpanded(!playerExpanded)
                    }
                },
                onHide = {
                    scope.launch { prefsStore.setPlayerVisible(false) }
                },
                onReciter = { id ->
                    scope.launch { prefsStore.setReciterId(id) }

                    if (playback.hasSession) {
                        if (playback.isPlaying) {
                            val selectedSurah = surahs[playback.surahId]
                            if (selectedSurah != null) {
                                audioController.play(
                                    PlayRequest(
                                        surah = playback.surahId,
                                        surahTitle = surahTitle(playback.surahId),
                                        ayahCount = selectedSurah.ayahCount,
                                        reciterId = id,
                                        tappedAyah = playback.ayahNumber,
                                        repeat = repeat,
                                        speed = speed
                                    )
                                )
                            }
                        } else {
                            audioController.stop()
                        }
                    }
                },
                onSpeed = { value ->
                    scope.launch { prefsStore.setPlaybackSpeed(value) }
                    audioController.setSpeed(value)
                },
                onRepeat = { settings ->
                    repeat = settings
                    scope.launch {
                        prefsStore.setRepeat(
                            settings.scope,
                            settings.count,
                            settings.pauseMs
                        )
                    }
                },
                onFollow = { value ->
                    scope.launch { prefsStore.setFollowAlong(value) }
                },
                onSeek = { positionMs ->
                    audioController.seekTo(positionMs)
                }
            )
        }
    }

    ReaderScreenOverlays(
        target = sheet,
        index = currentIndex,
        repository = repository,
        surahList = surahList,
        surahs = surahs,
        surahTitle = ::surahTitle,
        selectedTafsirId = selectedTafsirId,
        translationOn = translationOn,
        translationId = translationId,
        reciterId = reciterId,
        speed = speed,
        repeat = repeat,
        audioController = audioController,
        showJump = showJump,
        showLegend = showLegend,
        onDismissSheet = { sheet = null },
        onStartPlayback = { surah, ayah, settings ->
            startPlayback(surah, ayah, settings)
        },
        onSaveBookmark = { surah, ayah, color, note ->
            scope.launch {
                repository.saveBookmark(surah, ayah, color, note)
            }
        },
        onRemoveBookmark = { surah, ayah ->
            scope.launch { repository.removeBookmark(surah, ayah) }
        },
        onJumpPick = { surah, ayah ->
            showJump = false
            jumpTo(surah, ayah)
        },
        onDismissJump = { showJump = false },
        onDismissLegend = { showLegend = false }
    )
}