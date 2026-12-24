package com.mawrid.quran.ui.screens.reader

/**
 * Reader: top app bar, optional audio bar, mushaf pager or ayah list.
 *
 * Toolbar and player are stacked in one measured layout.
 * The page area reserves their combined collapsed height permanently.
 * Expanding the player overlays the Quran content.
 * Last position is written to DataStore.
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.audio.PlayRequest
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
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.theme.highlightColorFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keep the on-screen error useful; full stack traces belong in Logcat. */
private fun readerErrorSummary(error: Throwable): String {
    var root = error
    val seen = HashSet<Throwable>()
    while (root.cause != null && root.cause !== root && seen.add(root)) {
        root = root.cause!!
    }
    return "${root.javaClass.simpleName}: ${root.message ?: "No error message"}"
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val ar = language == "ar"
    val density = LocalDensity.current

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

    // QPC V4 fonts are bundled in the APK and installed automatically offline.
    val pageFontOn = true

    val follow by prefsStore.followAlong.collectAsState(initial = true)
    val playerVisible by prefsStore.playerVisible.collectAsState(initial = true)
    val playerExpanded by prefsStore.playerExpanded.collectAsState(initial = false)
    val translationOn by prefsStore.translationOn.collectAsState(initial = false)
    val translationId by prefsStore.translationId.collectAsState(
        initial = UserPrefsStore.DEFAULT_TRANSLATION
    )

    // The selected tafsir is an edition slug. Null means no tafsir is selected.
    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsState(
        initial = null
    )

    val keepOn by prefsStore.keepScreenOn.collectAsState(initial = false)
    val playback by audioController.state.collectAsState()
    val bookmarks by repository.observeBookmarks().collectAsState(
        initial = emptyList()
    )

    var loadError by remember { mutableStateOf<String?>(null) }

    val index by produceState<QuranIndex?>(null) {
        try {
            value = repository.index()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            android.util.Log.e(
                "MawridReader",
                "Quran index loading failed",
                t
            )
            loadError = "Quran text/index: ${readerErrorSummary(t)}"
        }
    }

    val layout by produceState<MushafLayout?>(null) {
        try {
            value = MushafLayout.load(ctx)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            android.util.Log.e(
                "MawridReader",
                "Madinah page layout loading failed",
                t
            )
            loadError = "Madinah page layout: ${readerErrorSummary(t)}"
        }
    }

    val surahList by produceState<List<SurahEntity>>(emptyList()) {
        value = repository.getSurahs()
    }

    val surahs = remember(surahList) {
        surahList.associateBy { it.id }
    }

    fun surahTitle(id: Int) =
        surahs[id]?.let {
            if (ar) it.nameAr else it.nameEn
        } ?: digits(id, ar)

    var repeat by remember {
        mutableStateOf(RepeatSettings())
    }

    LaunchedEffect(Unit) {
        repeat = RepeatSettings(
            prefsStore.repeatScope.first(),
            prefsStore.repeatCount.first(),
            prefsStore.repeatPauseMs.first()
        )
        if (showPlayer) {
            prefsStore.setPlayerVisible(true)
        }
    }

    var anchorSurah by remember {
        mutableIntStateOf(surahId)
    }
    var anchorAyah by remember {
        mutableIntStateOf(initialAyah)
    }
    var jumpTick by remember {
        mutableIntStateOf(0)
    }

    var flashKey by remember {
        mutableIntStateOf(
            if (initialAyah > 1) {
                surahId * 1000 + initialAyah
            } else {
                -1
            }
        )
    }

    var sheet by remember {
        mutableStateOf<ReaderSheetTarget?>(null)
    }
    var showJump by remember {
        mutableStateOf(false)
    }
    var showLegend by remember {
        mutableStateOf(false)
    }
    var showFontSlider by remember {
        mutableStateOf(false)
    }
    var menu by remember {
        mutableStateOf(false)
    }
    var chromeVisible by remember {
        mutableStateOf(true)
    }

    // Permanent reservation for the combined toolbar + collapsed player.
    // Update it only when both are visible and the player is collapsed.
    // Hiding either one or expanding the player must not change this value.
    var topChromeHeightPx by remember {
        mutableIntStateOf(0)
    }

    // New navigation args (another surah from Home or Search) must move the reader.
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

    LaunchedEffect(anchorSurah, anchorAyah, index) {
        val idx = index ?: return@LaunchedEffect

        prefsStore.setLastPosition(
            idx.pageOf(anchorSurah, anchorAyah),
            anchorSurah,
            anchorAyah
        )

        onAnchorPersist(anchorSurah, anchorAyah)
    }

    val view = LocalView.current

    // Keep the display awake during playback as well as when explicitly requested.
    DisposableEffect(view, keepOn, playback.isPlaying) {
        view.keepScreenOn = keepOn || playback.isPlaying
        onDispose {
            view.keepScreenOn = false
        }
    }

    val highlight = highlightColorFor(theme).copy(alpha = 0.55f)

    val tints = remember(bookmarks, flashKey, highlight) {
        HashMap<Int, Color>().also { map ->
            bookmarks.forEach { bookmark ->
                map[bookmark.surahId * 1000 + bookmark.ayahNumber] =
                    BookmarkColors[
                        bookmark.color.coerceIn(
                            0,
                            BookmarkColors.lastIndex
                        )
                    ].copy(alpha = 0.22f)
            }

            if (flashKey > 0) {
                map[flashKey] = highlight.copy(alpha = 0.6f)
            }
        }
    }

    fun jumpTo(
        surah: Int,
        ayah: Int,
        flash: Boolean = true
    ) {
        anchorSurah = surah
        anchorAyah = ayah
        jumpTick++

        if (flash) {
            flashKey = surah * 1000 + ayah
        }
    }

    fun startPlayback(
        surah: Int,
        ayah: Int,
        settings: RepeatSettings = repeat
    ) {
        val selectedSurah = surahs[surah] ?: return

        audioController.play(
            PlayRequest(
                surah,
                surahTitle(surah),
                selectedSurah.ayahCount,
                reciterId,
                ayah,
                settings,
                speed
            )
        )
    }

    val translationSurah =
        if (mode == ReaderMode.AYAH_SCROLL) {
            anchorSurah
        } else if (playback.hasSession) {
            playback.surahId
        } else {
            anchorSurah
        }

    var translations by remember {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }

    LaunchedEffect(
        translationSurah,
        translationOn,
        translationId
    ) {
        translations = if (translationOn) {
            repository.translationsOfSurah(
                translationId,
                translationSurah
            )
        } else {
            emptyMap()
        }
    }

    val idx = index
    val lay = layout
    val anchorPage = idx?.pageOf(anchorSurah, anchorAyah) ?: 1

    val playingKey =
        if (playback.hasSession) {
            playback.surahId * 1000 + playback.ayahNumber
        } else {
            -1
        }

    Scaffold(topBar = {}) {
        Box(Modifier.fillMaxSize()) {

            // Restore button when the toolbar/player are hidden.
            if (!chromeVisible) {
                Surface(
                    onClick = {
                        chromeVisible = true
                    },
                    shape = CircleShape,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 6.dp)
                        .zIndex(20f)
                        .size(36.dp)
                ) {
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = tr(
                                "Show bars",
                                "إظهار الشريطين"
                            ),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Toolbar and player are stacked together as one visual unit.
            if (chromeVisible) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(7f)
                        .then(
                            Modifier
                        )
                ) {
                    TopAppBar(
                        title = {},
                        navigationIcon = {},
                        actions = {
                            IconButton(onClick = onOpenSearch) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = tr(
                                        "Search",
                                        "بحث"
                                    )
                                )
                            }

                            IconButton(
                                onClick = {
                                    showJump = true
                                }
                            ) {
                                Icon(
                                    Icons.Default.FormatListNumbered,
                                    contentDescription = tr(
                                        "Go to",
                                        "انتقال"
                                    )
                                )
                            }

                            IconButton(
                                onClick = {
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
                                }
                            ) {
                                Icon(
                                    if (mode == ReaderMode.MUSHAF_PAGE) {
                                        Icons.Default.ViewAgenda
                                    } else {
                                        Icons.Default.ViewDay
                                    },
                                    contentDescription = tr(
                                        "Switch mushaf",
                                        "تبديل المصحف"
                                    )
                                )
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        prefsStore.setPlayerVisible(
                                            !playerVisible
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Headphones,
                                    contentDescription = tr(
                                        "Player",
                                        "المشغّل"
                                    ),
                                    tint = if (playerVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }

                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = tr(
                                        "Settings",
                                        "الإعدادات"
                                    )
                                )
                            }

                            IconButton(
                                onClick = {
                                    chromeVisible = false
                                }
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = tr(
                                        "Hide bars",
                                        "إخفاء الشريطين"
                                    )
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = {
                                        menu = true
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = tr(
                                            "More options",
                                            "خيارات إضافية"
                                        )
                                    )
                                }

                                DropdownMenu(
                                    expanded = menu,
                                    onDismissRequest = {
                                        menu = false
                                    }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${tr("Tajweed colours", "ألوان التجويد")}: " +
                                                    if (tajweed) {
                                                        tr("on", "تشغيل")
                                                    } else {
                                                        tr("off", "إيقاف")
                                                    }
                                            )
                                        },
                                        onClick = {
                                            scope.launch {
                                                prefsStore.setTajweedEnabled(
                                                    !tajweed
                                                )
                                            }
                                            menu = false
                                        }
                                    )

                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                tr(
                                                    "Tajweed legend",
                                                    "دليل الألوان"
                                                )
                                            )
                                        },
                                        onClick = {
                                            showLegend = true
                                            menu = false
                                        }
                                    )

                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${tr("Translation", "الترجمة")}: " +
                                                    if (translationOn) {
                                                        tr("on", "تشغيل")
                                                    } else {
                                                        tr("off", "إيقاف")
                                                    }
                                            )
                                        },
                                        onClick = {
                                            scope.launch {
                                                prefsStore.setTranslationOn(
                                                    !translationOn
                                                )
                                            }
                                            menu = false
                                        }
                                    )

                                    if (mode == ReaderMode.AYAH_SCROLL) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Text size",
                                                        "حجم الخط"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                showFontSlider =
                                                    !showFontSlider
                                                menu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )

                    if (playerVisible) {
                        PlayerPanel(
                            state = playback,
                            surahTitle = surahTitle(
                                if (playback.hasSession) {
                                    playback.surahId
                                } else {
                                    anchorSurah
                                }
                            ),
                            ayahCount = surahs[
                                if (playback.hasSession) {
                                    playback.surahId
                                } else {
                                    anchorSurah
                                }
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

                            onPlayPause = {
                                if (playback.hasSession) {
                                    audioController.playPause()
                                } else {
                                    startPlayback(
                                        anchorSurah,
                                        anchorAyah
                                    )
                                }
                            },

                            onPrev = {
                                if (playback.hasSession) {
                                    val surah = playback.surahId
                                    val ayah = playback.ayahNumber

                                    if (ayah <= 1) {
                                        if (surah > 1) {
                                            val previousAyah =
                                                surahs[surah - 1]?.ayahCount
                                                    ?: 1

                                            startPlayback(
                                                surah - 1,
                                                previousAyah
                                            )
                                            jumpTo(
                                                surah - 1,
                                                previousAyah,
                                                flash = false
                                            )
                                        }
                                    } else {
                                        audioController.skipAyah(-1)
                                        jumpTo(
                                            surah,
                                            ayah - 1,
                                            flash = false
                                        )
                                    }
                                } else if (
                                    anchorAyah <= 1 &&
                                    anchorSurah > 1
                                ) {
                                    val previousAyah =
                                        surahs[anchorSurah - 1]?.ayahCount
                                            ?: 1

                                    jumpTo(
                                        anchorSurah - 1,
                                        previousAyah,
                                        flash = false
                                    )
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
                                    val count =
                                        surahs[surah]?.ayahCount ?: 1

                                    if (ayah >= count) {
                                        if (surah < 114) {
                                            startPlayback(surah + 1, 1)
                                            jumpTo(
                                                surah + 1,
                                                1,
                                                flash = false
                                            )
                                        }
                                    } else {
                                        audioController.skipAyah(1)
                                        jumpTo(
                                            surah,
                                            ayah + 1,
                                            flash = false
                                        )
                                    }
                                } else {
                                    val count =
                                        surahs[anchorSurah]?.ayahCount ?: 1

                                    if (
                                        anchorAyah >= count &&
                                        anchorSurah < 114
                                    ) {
                                        jumpTo(
                                            anchorSurah + 1,
                                            1,
                                            flash = false
                                        )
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
                                val surah =
                                    if (playback.hasSession) {
                                        playback.surahId
                                    } else {
                                        anchorSurah
                                    }

                                val ayah =
                                    if (playback.hasSession) {
                                        playback.ayahNumber
                                    } else {
                                        anchorAyah
                                    }

                                startPlayback(surah, ayah)
                                jumpTo(surah, ayah, flash = false)
                            },

                            onStop = {
                                audioController.stop()
                            },

                            onToggleExpand = {
                                scope.launch {
                                    prefsStore.setPlayerExpanded(
                                        !playerExpanded
                                    )
                                }
                            },

                            onHide = {
                                scope.launch {
                                    prefsStore.setPlayerVisible(false)
                                }
                            },

                            onReciter = { id ->
                                scope.launch {
                                    prefsStore.setReciterId(id)
                                }

                                if (playback.hasSession) {
                                    if (playback.isPlaying) {
                                        val selectedSurah =
                                            surahs[playback.surahId]

                                        if (selectedSurah != null) {
                                            audioController.play(
                                                PlayRequest(
                                                    playback.surahId,
                                                    surahTitle(playback.surahId),
                                                    selectedSurah.ayahCount,
                                                    id,
                                                    playback.ayahNumber,
                                                    repeat,
                                                    speed
                                                )
                                            )
                                        }
                                    } else {
                                        // A paused session retains its original
                                        // reciter. Clear it so the next Play
                                        // starts a fresh session with the new reciter.
                                        audioController.stop()
                                    }
                                }
                            },

                            onSpeed = { value ->
                                scope.launch {
                                    prefsStore.setPlaybackSpeed(value)
                                }
                                audioController.setSpeed(value)
                            },

                            onRepeat = { settings ->
                                scope.launch {
                                    prefsStore.setRepeat(
                                        settings.scope,
                                        settings.count,
                                        settings.pauseMs
                                    )
                                }
                            },

                            onFollow = { value ->
                                scope.launch {
                                    prefsStore.setFollowAlong(value)
                                }
                            },

                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // The Quran content always reserves the same combined height.
            // This value is not affected by player visibility, expansion,
            // or toolbar visibility.
            val reservedTop = with(density) {
                if (topChromeHeightPx > 0) {
                    topChromeHeightPx.toDp()
                } else {
                    120.dp
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = reservedTop)
            ) {
                if (
                    showFontSlider &&
                    mode == ReaderMode.AYAH_SCROLL
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            num(20),
                            style = MaterialTheme.typography.labelSmall
                        )

                        Slider(
                            value = fontSize,
                            onValueChange = { value ->
                                scope.launch {
                                    prefsStore.setFontSizeSp(value)
                                }
                            },
                            valueRange = 20f..44f,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            num(44),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                if (loadError != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp)
                    ) {
                        Text(
                            tr(
                                "Unable to load the Quran reader",
                                "تعذّر تحميل قارئ القرآن"
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            loadError.orEmpty(),
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Text(
                            tr(
                                "Technical details were written to Logcat under MawridReader.",
                                "تم تسجيل التفاصيل التقنية في سجل Logcat تحت الاسم MawridReader."
                            ),
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                } else if (idx == null || lay == null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (mode == ReaderMode.MUSHAF_PAGE) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        MadinahPager(
                            index = idx,
                            layout = lay,
                            surahs = surahs,
                            language = language,
                            startPage = anchorPage,
                            jumpTick = jumpTick,
                            anchorSurah = anchorSurah,
                            anchorAyah = anchorAyah,
                            tajweed = tajweed,
                            tajweedRepo = tajweedRepository,
                            madinahPack = madinahPack,
                            ornamentFonts = ornamentFonts,
                            pageFontOn = pageFontOn,
                            playback = playback,
                            playingKey = playingKey,
                            follow = follow,
                            highlight = highlight,
                            tints = tints,
                            onAnchor = { surah, ayah ->
                                anchorSurah = surah
                                anchorAyah = ayah
                            },
                            onWordTap = { surah, ayah, word ->
                                sheet = ReaderSheetTarget(
                                    surah,
                                    ayah,
                                    word
                                )
                            }
                        )
                    }
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        AyahListReader(
                            repository = repository,
                            index = idx,
                            surahs = surahs,
                            language = language,
                            anchorSurah = anchorSurah,
                            anchorAyah = anchorAyah,
                            jumpTick = jumpTick,
                            fontSizeSp = fontSize,
                            tajweed = tajweed,
                            tajweedRepo = tajweedRepository,
                            playback = playback,
                            follow = follow,
                            highlight = highlight,
                            tints = tints,
                            translations = translations,
                            translationOn = translationOn,
                            onAnchor = { surah, ayah ->
                                anchorSurah = surah
                                anchorAyah = ayah
                            },
                            onGoSurah = { surah ->
                                jumpTo(surah, 1, flash = false)
                            },
                            onTap = { surah, ayah, token ->
                                sheet = ReaderSheetTarget(
                                    surah,
                                    ayah,
                                    token
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    ReaderScreenOverlays(
        target = sheet,
        index = idx,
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
        onDismissSheet = {
            sheet = null
        },
        onStartPlayback = { surah, ayah, settings ->
            startPlayback(surah, ayah, settings)
        },
        onSaveBookmark = { surah, ayah, color, note ->
            scope.launch {
                repository.saveBookmark(
                    surah,
                    ayah,
                    color,
                    note
                )
            }
        },
        onRemoveBookmark = { surah, ayah ->
            scope.launch {
                repository.removeBookmark(surah, ayah)
            }
        },
        onJumpPick = { surah, ayah ->
            showJump = false
            jumpTo(surah, ayah)
        },
        onDismissJump = {
            showJump = false
        },
        onDismissLegend = {
            showLegend = false
        }
    )
}