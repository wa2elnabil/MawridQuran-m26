
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.audio.PlayRequest
import com.mawrid.quran.audio.PlaybackAyah
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatMode
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.theme.highlightColorFor
import com.mawrid.quran.ui.theme.playbackAyahColorFor
import com.mawrid.quran.ui.theme.playbackWordColorFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

@androidx.media3.common.util.UnstableApi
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

    val mode by prefsStore.readerMode.collectAsStateWithLifecycle(
        initialValue = ReaderMode.MUSHAF_PAGE
    )
    val fontSize by prefsStore.fontSizeSp.collectAsStateWithLifecycle(initialValue = 28f)
    val reciterId by prefsStore.reciterId.collectAsStateWithLifecycle(
        initialValue = "husary_murattal"
    )
    val speed by prefsStore.playbackSpeed.collectAsStateWithLifecycle(initialValue = 1f)
    val theme by prefsStore.theme.collectAsStateWithLifecycle(
        initialValue = AppTheme.MANUSCRIPT
    )
    val tajweed by prefsStore.tajweedEnabled.collectAsStateWithLifecycle(initialValue = true)
    val pageFontOn by prefsStore.pageFontOn.collectAsStateWithLifecycle(initialValue = false)
    // Do not show the first-run choice until DataStore has emitted the saved value.
    // A hard-coded "ask" initial value flashes the dialog whenever ReaderScreen is recreated.
    val pageFontsConsent by produceState<String?>(
        initialValue = null,
        key1 = prefsStore
    ) {
        prefsStore.pageFontsConsent.collect { value = it }
    }

    // Inspect the installed QPC pack off the main thread. If all page fonts
    // are already present, switching back from Unicode should reuse them
    // without presenting the first-download confirmation again.
    val qpcPackInstalled by produceState<Boolean?>(null, madinahPack) {
        value = withContext(Dispatchers.IO) {
            madinahPack.fontsFullyInstalled(colored = true)
        }
    }

    LaunchedEffect(pageFontsConsent, qpcPackInstalled, mode) {
        if (
            pageFontsConsent == "ask" &&
            qpcPackInstalled == true &&
            mode == ReaderMode.MUSHAF_PAGE
        ) {
            prefsStore.setPageFontPreference(enabled = true, consent = "yes")
        }
    }
    val debugOverlay by prefsStore.debugOverlay.collectAsStateWithLifecycle(initialValue = false)
    val follow by prefsStore.followAlong.collectAsStateWithLifecycle(initialValue = true)
    val playerVisible by prefsStore.playerVisible.collectAsStateWithLifecycle(initialValue = false)
    val chromeMode by prefsStore.chromeMode.collectAsStateWithLifecycle(initialValue = "auto_toolbar")
    val chromeHideSeconds by prefsStore.chromeHideSeconds.collectAsStateWithLifecycle(initialValue = 2)
    val playerExpanded by prefsStore.playerExpanded.collectAsStateWithLifecycle(initialValue = false)
    val translationOn by prefsStore.translationOn.collectAsStateWithLifecycle(initialValue = false)
    val translationId by prefsStore.translationId.collectAsStateWithLifecycle(
        initialValue = UserPrefsStore.DEFAULT_TRANSLATION
    )
    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsStateWithLifecycle(
        initialValue = null
    )
    val keepScreenOn by prefsStore.keepScreenOn.collectAsStateWithLifecycle(initialValue = false)

    val playback by audioController.state.collectAsStateWithLifecycle()
    val bookmarks by repository.observeBookmarks().collectAsStateWithLifecycle(
        initialValue = emptyList()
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
            scope = prefsStore.repeatScope.first(),
            mode = prefsStore.repeatMode.first(),
            count = prefsStore.repeatCount.first(),
            pauseMs = prefsStore.repeatPauseMs.first()
        )

        if (showPlayer) {
            prefsStore.setPlayerVisible(true)
        }
    }

    var anchorSurah by remember(surahId) {
        mutableIntStateOf(surahId)
    }
    var anchorAyah by remember(surahId, initialAyah) {
        mutableIntStateOf(initialAyah)
    }
    var playerSelectedSurah by remember {
        mutableIntStateOf(if (playback.hasSession) playback.surahId else surahId)
    }
    var playerSelectionPending by remember { mutableStateOf(false) }
    var playerSelectionStarted by remember { mutableStateOf(false) }

    LaunchedEffect(playback.hasSession, playback.surahId, anchorSurah) {
        if (!playerSelectionPending) {
            playerSelectedSurah = if (playback.hasSession) playback.surahId else anchorSurah
        }
    }
    LaunchedEffect(
        playback.hasSession,
        playback.surahId,
        playback.ayahNumber,
        playerSelectedSurah,
        playerSelectionStarted
    ) {
        if (
            playerSelectionStarted &&
            playback.hasSession &&
            playback.surahId == playerSelectedSurah &&
            playback.ayahNumber == 1
        ) {
            playerSelectionPending = false
            playerSelectionStarted = false
        }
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
    var chromeMenuHold by remember { mutableStateOf(false) }
    var playerInteractionHold by remember { mutableStateOf(false) }

    fun bumpChromeActivity() {
        chromeActivityTick++
        chromeVisible = true
    }

    fun toggleChromeFromReadingTap() {
        chromeMenuHold = false
        if (chromeVisible) {
            chromeVisible = false
            if (chromeMode == "auto_all") scope.launch { prefsStore.setPlayerVisible(false) }
        } else {
            bumpChromeActivity()
            if (chromeMode == "auto_all") scope.launch { prefsStore.setPlayerVisible(true) }
        }
    }

    fun jumpTo(
        surah: Int,
        ayah: Int,
        flash: Boolean = true
    ) {
        anchorSurah = surah.coerceIn(1, 114)
        anchorAyah = if (mode == ReaderMode.AYAH_SCROLL && ayah == 0) 0 else ayah.coerceAtLeast(1)
        jumpTick++

        if (flash) {
            flashKey = anchorSurah * 1000 + anchorAyah
        }
    }

    fun startPlayback(
        surah: Int,
        ayah: Int,
        settings: RepeatSettings = repeat,
        reciterOverride: String = reciterId
    ) {
        val selectedSurah = surahs[surah] ?: return

        scope.launch {
            prefsStore.setPlayerVisible(true)
        }

        val juzPlaylist = if (settings.scope == RepeatScope.JUZ) {
            val juz = index?.get(surah, ayah)?.ayah?.juz ?: 1
            index?.all.orEmpty().filter { it.ayah.juz == juz }.map { item ->
                val a = item.ayah
                PlaybackAyah(a.surahId, a.ayahNumber, surahTitle(a.surahId),
                    surahs[a.surahId]?.ayahCount ?: 1)
            }
        } else emptyList()
        val first = juzPlaylist.firstOrNull()
        val requestSurah = first?.surah ?: surah
        val requestAyah = first?.ayah ?: ayah
        val requestSurahEntity = surahs[requestSurah] ?: selectedSurah
        audioController.play(
            PlayRequest(
                surah = requestSurah, surahTitle = first?.surahTitle ?: surahTitle(requestSurah),
                ayahCount = requestSurahEntity.ayahCount, reciterId = reciterOverride,
                tappedAyah = requestAyah, repeat = settings, speed = speed, playlist = juzPlaylist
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
        chromeMenuHold,
        playerExpanded,
        playerInteractionHold,
        showJump,
        showLegend,
        showFontSlider
    ) {
        if (chromeMode == "always" || !chromeVisible) return@LaunchedEffect
        // Touching / dragging the player must not auto-hide it.
        if (
            chromeMenuHold ||
            playerExpanded ||
            playerInteractionHold ||
            showJump ||
            showLegend ||
            showFontSlider
        ) return@LaunchedEffect

        delay(chromeHideSeconds.coerceIn(2, 30) * 1000L)
        chromeVisible = false

        if (chromeMode == "auto_all") {
            prefsStore.setPlayerVisible(false)
        }
    }

    LaunchedEffect(anchorSurah, anchorAyah, index) {
        // Ayah 0 is an in-memory sentinel for scrolling to the Surah header;
        // never persist it as a Quran reading position.
        if (anchorAyah <= 0) return@LaunchedEffect

        val currentIndex = index ?: return@LaunchedEffect
        val currentPage = currentIndex.pageOf(anchorSurah, anchorAyah)

        prefsStore.setLastPosition(
            currentPage,
            anchorSurah,
            anchorAyah
        )
        onAnchorPersist(anchorSurah, anchorAyah)
    }

    DisposableEffect(view, keepScreenOn, playback.isPlaying) {
        view.keepScreenOn = keepScreenOn || playback.isPlaying
        onDispose {
            view.keepScreenOn = false
        }
    }

    val highlight = highlightColorFor(theme).copy(alpha = 0.28f)
    val playbackAyahColor = playbackAyahColorFor(theme)
    val playbackWordColor = playbackWordColorFor(theme)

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

    // A page turn is fresh reading activity: reveal the toolbar and restart its
    // normal two-second auto-hide countdown.
    LaunchedEffect(mode, anchorPage) {
        if (mode == ReaderMode.MUSHAF_PAGE) {
            bumpChromeActivity()
            if (chromeMode == "auto_all") {
                prefsStore.setPlayerVisible(true)
            }
        }
    }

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
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // A tap on the reading surface reveals the complete reading chrome.
                        val bottomControlInset = if (playerVisible) 96.dp.toPx() else 24.dp.toPx()
                        val touchedReadingSurface =
                            down.position.y > 64.dp.toPx() &&
                                down.position.y < size.height - bottomControlInset
                        // Observe the full gesture in the Initial pass so taps
                        // handled by the embedded Android text views are still seen.
                        var completedTap = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: break
                            if (!change.pressed) {
                                // Child word gestures consume their tap. Only an
                                // unhandled tap on empty reading space changes chrome.
                                completedTap = !change.isConsumed
                                break
                            }
                            val delta = change.position - down.position
                            val slop = viewConfiguration.touchSlop
                            if (delta.x * delta.x + delta.y * delta.y > slop * slop) {
                                break
                            }
                        }
                        if (completedTap && touchedReadingSurface) {
                            toggleChromeFromReadingTap()
                        }
                    }
                }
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
                pageFontOn = pageFontOn && pageFontsConsent == "yes",
                playback = playback,
                playingKey = playingKey,
                follow = follow,
                highlight = highlight,
                playbackAyahColor = playbackAyahColor,
                playbackWordColor = playbackWordColor,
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
                onEmptyTap = ::toggleChromeFromReadingTap,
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
                onActivity = ::bumpChromeActivity,
                onMenuHoldChange = { held ->
                    chromeMenuHold = held
                    if (!held) bumpChromeActivity()
                }
            )

            ReaderLocationFooter(
                surahName = surahTitle(anchorSurah),
                juz = currentIndex?.get(anchorSurah, anchorAyah)?.ayah?.juz ?: 1,
                hizb = currentIndex?.get(anchorSurah, anchorAyah)?.ayah?.hizb ?: 1,
                isArabic = isArabic,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment { size, space, _ ->
                        val x = if (isArabic) space.width - size.width else 0
                        androidx.compose.ui.unit.IntOffset(x, space.height - size.height)
                    })
                    .absolutePadding(
                        left = if (isArabic) 0.dp else 12.dp,
                        right = if (isArabic) 12.dp else 0.dp,
                        bottom = 4.dp
                    )
                    .zIndex(8f)
            )

            ReaderPlayerOverlay(
                visible = playerVisible,
                state = playback,
                surahTitle = surahTitle(
                    if (playback.hasSession) playback.surahId else anchorSurah
                ),
                surahList = surahList,
                selectedSurahId = playerSelectedSurah,
                selectedSurahTitle = surahTitle(playerSelectedSurah),
                hasPendingSelection = playerSelectionPending,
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
                    if (playerSelectionPending) {
                        playerSelectionStarted = true
                        startPlayback(playerSelectedSurah, 1, repeat)
                        jumpTo(playerSelectedSurah, 1, flash = false)
                    } else if (playback.hasSession) {
                        audioController.playPause()
                    } else {
                        startPlayback(anchorSurah, anchorAyah)
                    }
                },
                onPrevious = {
                    if (playback.hasSession && repeat.scope == RepeatScope.JUZ) {
                        val all = index?.all.orEmpty()
                        val current = all.indexOfFirst { it.ayah.surahId == playback.surahId && it.ayah.ayahNumber == playback.ayahNumber }
                        val juz = all.getOrNull(current)?.ayah?.juz
                        val target = all.getOrNull(current - 1)?.ayah
                        if (target != null && target.juz == juz) {
                            audioController.skipAyah(-1)
                            jumpTo(target.surahId, target.ayahNumber, flash = false)
                        }
                    } else if (playback.hasSession && repeat.scope == RepeatScope.WORD) {
                        val all = index?.all.orEmpty()
                        val current = all.indexOfFirst { it.ayah.surahId == playback.surahId && it.ayah.ayahNumber == playback.ayahNumber }
                        val target = all.getOrNull(current - 1)?.ayah
                        if (target != null) {
                            val updated = repeat.copy(scope = RepeatScope.AYAH, mode = RepeatMode.OFF)
                            repeat = updated
                            scope.launch { prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs) }
                            startPlayback(target.surahId, target.ayahNumber, updated)
                            jumpTo(target.surahId, target.ayahNumber, flash = false)
                        }
                    } else if (playback.hasSession) {
                        val surah = playback.surahId
                        val ayah = playback.ayahNumber
                        if (repeat.scope == RepeatScope.RANGE && ayah <= repeat.rangeStart) {
                            // Stay within the selected range.
                        } else if (ayah <= 1) {
                            if (surah > 1) {
                                val previousAyah = surahs[surah - 1]?.ayahCount ?: 1
                                startPlayback(surah - 1, previousAyah)
                                jumpTo(surah - 1, previousAyah, flash = false)
                            }
                        } else {
                            audioController.skipAyah(-1)
                            jumpTo(surah, ayah - 1, flash = false)
                        }
                    } else if (anchorAyah <= 1 && anchorSurah > 1) {
                        val previousAyah = surahs[anchorSurah - 1]?.ayahCount ?: 1
                        jumpTo(anchorSurah - 1, previousAyah, flash = false)
                    } else {
                        jumpTo(anchorSurah, (anchorAyah - 1).coerceAtLeast(1), flash = false)
                    }
                },
                onPreviousSurah = {
                    val currentSurah = if (playback.hasSession) playback.surahId else playerSelectedSurah
                    if (currentSurah > 1) {
                        val target = currentSurah - 1
                        val updated = repeat.copy(scope = RepeatScope.SURAH)
                        repeat = updated
                        playerSelectedSurah = target
                        playerSelectionPending = false
                        playerSelectionStarted = false
                        scope.launch {
                            prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs)
                        }
                        startPlayback(target, 1, updated)
                        jumpTo(target, if (mode == ReaderMode.AYAH_SCROLL) 0 else 1, flash = false)
                    }
                },
                onNextSurah = {
                    val currentSurah = if (playback.hasSession) playback.surahId else playerSelectedSurah
                    if (currentSurah < 114) {
                        val target = currentSurah + 1
                        val updated = repeat.copy(scope = RepeatScope.SURAH)
                        repeat = updated
                        playerSelectedSurah = target
                        playerSelectionPending = false
                        playerSelectionStarted = false
                        scope.launch {
                            prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs)
                        }
                        startPlayback(target, 1, updated)
                        jumpTo(target, if (mode == ReaderMode.AYAH_SCROLL) 0 else 1, flash = false)
                    }
                },
                onSelectSurah = { selectedId ->
                    playerSelectedSurah = selectedId
                    playerSelectionPending = true
                    playerSelectionStarted = false
                    val updated = repeat.copy(scope = RepeatScope.SURAH)
                    repeat = updated
                    scope.launch {
                        prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs)
                    }
                },
                onNext = {
                    if (playback.hasSession && repeat.scope == RepeatScope.JUZ) {
                        val all = index?.all.orEmpty()
                        val current = all.indexOfFirst { it.ayah.surahId == playback.surahId && it.ayah.ayahNumber == playback.ayahNumber }
                        val juz = all.getOrNull(current)?.ayah?.juz
                        val target = all.getOrNull(current + 1)?.ayah
                        if (target != null && target.juz == juz) {
                            audioController.skipAyah(1)
                            jumpTo(target.surahId, target.ayahNumber, flash = false)
                        }
                    } else if (playback.hasSession && repeat.scope == RepeatScope.WORD) {
                        val all = index?.all.orEmpty()
                        val current = all.indexOfFirst { it.ayah.surahId == playback.surahId && it.ayah.ayahNumber == playback.ayahNumber }
                        val target = all.getOrNull(current + 1)?.ayah
                        if (target != null) {
                            val updated = repeat.copy(scope = RepeatScope.AYAH, mode = RepeatMode.OFF)
                            repeat = updated
                            scope.launch { prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs) }
                            startPlayback(target.surahId, target.ayahNumber, updated)
                            jumpTo(target.surahId, target.ayahNumber, flash = false)
                        }
                    } else if (playback.hasSession) {
                        val surah = playback.surahId
                        val ayah = playback.ayahNumber
                        val count = surahs[surah]?.ayahCount ?: 1
                        if (repeat.scope == RepeatScope.RANGE && ayah >= repeat.rangeEnd) {
                            // Stay within the selected range.
                        } else if (ayah >= count) {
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
                            jumpTo(anchorSurah, (anchorAyah + 1).coerceAtMost(count), flash = false)
                        }
                    }
                },
                onReplay = {
                    val surah = if (playerSelectionPending) playerSelectedSurah
                    else if (playback.hasSession) playback.surahId else anchorSurah
                    val ayah = if (playerSelectionPending) 1
                    else if (playback.hasSession) playback.ayahNumber else anchorAyah
                    if (playerSelectionPending) playerSelectionStarted = true
                    startPlayback(surah, ayah, if (playerSelectionPending) repeat.copy(scope = RepeatScope.SURAH) else repeat)
                    jumpTo(surah, ayah, flash = false)
                },
                onStop = { audioController.stop() },
                onToggleExpand = {
                    scope.launch {
                        prefsStore.setPlayerExpanded(!playerExpanded)
                    }
                },
                onHide = {
                    scope.launch {
                        prefsStore.setPlayerVisible(false)
                        prefsStore.setPlayerExpanded(false)
                    }
                },
                onReciter = { id ->
                    scope.launch { prefsStore.setReciterId(id) }

                    if (playback.hasSession) {
                        if (playback.isPlaying) {
                            val selectedSurah = surahs[playback.surahId]
                            if (selectedSurah != null) {
                                startPlayback(playback.surahId, playback.ayahNumber, repeat, id)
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
                onPlaybackScope = { selectedScope ->
                    val currentSurah = if (playback.hasSession) playback.surahId else anchorSurah
                    val currentAyah = if (playback.hasSession) playback.ayahNumber else anchorAyah
                    val count = surahs[currentSurah]?.ayahCount ?: 1
                    val updated = if (selectedScope == RepeatScope.RANGE) {
                        val from = currentAyah.coerceIn(1, count)
                        repeat.copy(scope = selectedScope, rangeStart = from, rangeEnd = minOf(count, from + 4))
                    } else repeat.copy(scope = selectedScope, mode = if (selectedScope == RepeatScope.WORD && repeat.mode == RepeatMode.EACH_AYAH) RepeatMode.CURRENT_SCOPE else repeat.mode)
                    repeat = updated
                    scope.launch { prefsStore.setPlaybackOptions(updated.scope, updated.mode, updated.count, updated.pauseMs) }
                    if (selectedScope == RepeatScope.WORD) {
                        if (playback.activeWord >= 0) {
                            val s = surahs[currentSurah]
                            if (s != null) audioController.playWord(
                                PlayRequest(currentSurah, surahTitle(currentSurah), s.ayahCount,
                                    reciterId, currentAyah, updated, speed),
                                playback.activeWord + 1
                            )
                        }
                    } else startPlayback(currentSurah, currentAyah, updated)
                },
                onRepeat = { settings ->
                    val previousSettings = repeat
                    repeat = settings
                    scope.launch { prefsStore.setPlaybackOptions(settings.scope, settings.mode, settings.count, settings.pauseMs) }
                    if (playback.hasSession) {
                        if (settings.scope == RepeatScope.WORD && playback.activeWord >= 0) {
                            val s = surahs[playback.surahId]
                            if (s != null) audioController.playWord(
                                PlayRequest(playback.surahId, surahTitle(playback.surahId),
                                    s.ayahCount, reciterId, playback.ayahNumber, settings, speed),
                                playback.activeWord + 1
                            )
                        } else if (settings.scope != RepeatScope.WORD) {
                            val onlyCountChanged = settings.scope == previousSettings.scope &&
                                settings.mode == previousSettings.mode &&
                                settings.pauseMs == previousSettings.pauseMs
                            if (onlyCountChanged) {
                                audioController.updateRepeatSettings(settings)
                            } else {
                                startPlayback(playback.surahId, playback.ayahNumber, settings)
                            }
                        }
                    }
                },
                onFollow = { value ->
                    scope.launch { prefsStore.setFollowAlong(value) }
                },
                onPlayerInteraction = { active ->
                    playerInteractionHold = active
                    if (active) {
                        chromeVisible = true
                        bumpChromeActivity()
                    }
                }
            )

        }
    }


    if (
        pageFontsConsent == "ask" &&
        mode == ReaderMode.MUSHAF_PAGE &&
        qpcPackInstalled == false
    ) {
        AlertDialog(
            onDismissRequest = {
                scope.launch {
                    prefsStore.setPageFontPreference(enabled = false, consent = "no")
                }
            },
            title = { Text(if (isArabic) "اختيار خطوط صفحات المصحف" else "Choose Mushaf page fonts") },
            text = {
                Text(
                    if (isArabic) {
                        "يمكن تفعيل خطوط صفحات المصحف QPC لتحسين تطابق صفحات مصحف المدينة. تُجهّز الخطوط محليًا من موارد التطبيق عند الحاجة، ويمكنك استخدام نص المصحف العثماني المضمّن بدلًا منها."
                    } else {
                        "Enable QPC page fonts for the closest Madinah Mushaf page rendering. Missing page fonts are prepared locally from app resources as needed; you can use the built-in Unicode Uthmani text instead."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        prefsStore.setPageFontPreference(enabled = true, consent = "yes")
                    }
                }) {
                    Text(if (isArabic) "استخدام خطوط QPC" else "Use QPC fonts")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        prefsStore.setPageFontPreference(enabled = false, consent = "no")
                    }
                }) {
                    Text(if (isArabic) "استخدام يونيكود" else "Use Unicode instead")
                }
            }
        )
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
        onOpenOccurrence = { surah, ayah ->
            sheet = null
            jumpTo(surah, ayah)
        },
        onNavigateToAyah = { surah, ayah ->
            sheet = ReaderSheetTarget(surah, ayah, -1)
            jumpTo(surah, ayah, flash = false)
        },
        onStartPlayback = { surah, ayah, settings ->
            startPlayback(surah, ayah, settings)
        },
        onOpenAudioPlayer = {
            scope.launch {
                prefsStore.setPlayerVisible(true)
                prefsStore.setPlayerExpanded(true)
            }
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
