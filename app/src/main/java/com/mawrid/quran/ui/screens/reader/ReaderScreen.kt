package com.mawrid.quran.ui.screens.reader

/**
 * Reader screen: Madinah mushaf pager or continuous ayah list.
 *
 * Chrome (top toolbar) and the bottom player are overlays. They do not
 * reserve layout height, so the mushaf keeps a fixed geometry whether
 * chrome is shown or hidden. Last page/ayah is written to DataStore.
 *
 * While audio plays, the active ayah is washed with a continuous background
 * (spaces included; ayah-number markers excluded).
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mawrid.quran.BuildConfig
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
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.theme.highlightColorFor
import com.mawrid.quran.util.MawridDebug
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
    val readingProgressStore = remember(ctx) {
        ReadingProgressStore(ctx)
    }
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

    // Prefer QPC page fonts when enabled; false forces Unicode Uthmani fallback.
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
    var showNabatFontTest by remember {
        mutableStateOf(false)
    }
    var chromeVisible by remember {
        mutableStateOf(true)
    }

    /** Bumps on user interaction so auto-hide timers reset. */
    var chromeActivityTick by remember {
        mutableIntStateOf(0)
    }

    fun bumpChromeActivity() {
        chromeActivityTick++
        if (!chromeVisible) {
            chromeVisible = true
        }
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

    /*
     * Immersive chrome: after idle, hide the top toolbar.
     * auto_toolbar keeps the bottom player (listening / hifz).
     * auto_all also hides the player for seamless reading.
     * Bars overlay the Mushaf; they never reserve layout height.
     */
    LaunchedEffect(
        chromeMode,
        chromeHideSeconds,
        chromeVisible,
        chromeActivityTick,
        menu,
        showJump,
        showLegend,
        showFontSlider
    ) {
        if (chromeMode == "always") return@LaunchedEffect
        if (!chromeVisible) return@LaunchedEffect
        if (menu || showJump || showLegend || showFontSlider) return@LaunchedEffect

        delay(chromeHideSeconds.coerceIn(2, 30) * 1_000L)
        chromeVisible = false
        if (chromeMode == "auto_all") {
            prefsStore.setPlayerVisible(false)
        }
    }

    LaunchedEffect(anchorSurah, anchorAyah, index) {
        val idx = index ?: return@LaunchedEffect

        val currentPage = idx.pageOf(anchorSurah, anchorAyah)

        prefsStore.setLastPosition(
            currentPage,
            anchorSurah,
            anchorAyah
        )

        readingProgressStore.recordPageVisited(currentPage)

        onAnchorPersist(anchorSurah, anchorAyah)
    }

    val view = LocalView.current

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

        // Listening / hifz: surface the bottom player without touching the toolbar.
        scope.launch {
            prefsStore.setPlayerVisible(true)
        }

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

    Scaffold(topBar = {}) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!chromeVisible) {
                Surface(
                    onClick = { bumpChromeActivity() },
                    shape = CircleShape,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .zIndex(20f)
                        .size(40.dp)
                ) {
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = tr(
                                "Show toolbar",
                                "إظهار الشريط"
                            ),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (chromeVisible) {
                val anchorAyahEntity = idx
                    ?.get(anchorSurah, anchorAyah)
                    ?.ayah
                val currentJuz = anchorAyahEntity?.juz ?: 1
                val currentHizb = anchorAyahEntity?.hizb ?: 0
                val progress = when (mode) {
                    ReaderMode.MUSHAF_PAGE ->
                        (anchorPage.coerceIn(1, 604) / 604f)
                    ReaderMode.AYAH_SCROLL ->
                        ((anchorSurah - 1) / 113f).coerceIn(0f, 1f)
                }
                val isBookmarked = bookmarks.any {
                    it.surahId == anchorSurah && it.ayahNumber == anchorAyah
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(7f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 2.dp,
                        shadowElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Compact ~56dp reader bar: Back | Location | Search | Audio | Bookmark | More
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = tr("Back", "رجوع")
                                    )
                                }

                                ReaderLocationHeader(
                                    surahName = surahTitle(anchorSurah),
                                    page = anchorPage,
                                    juz = currentJuz,
                                    hizb = currentHizb,
                                    onOpenNavigation = {
                                        bumpChromeActivity()
                                        showJump = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 0.dp)
                                )

                                IconButton(onClick = onOpenSearch) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = tr("Search", "بحث")
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        bumpChromeActivity()
                                        scope.launch {
                                            prefsStore.setPlayerVisible(!playerVisible)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Headphones,
                                        contentDescription = tr(
                                            "Audio player",
                                            "مشغّل التلاوة"
                                        ),
                                        tint = when {
                                            playback.isPlaying ->
                                                MaterialTheme.colorScheme.primary
                                            playback.hasSession ->
                                                MaterialTheme.colorScheme.tertiary
                                            else ->
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        bumpChromeActivity()
                                        scope.launch {
                                            if (isBookmarked) {
                                                repository.removeBookmark(
                                                    anchorSurah,
                                                    anchorAyah
                                                )
                                            } else {
                                                repository.saveBookmark(
                                                    anchorSurah,
                                                    anchorAyah,
                                                    color = 0,
                                                    note = ""
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) {
                                            Icons.Default.Bookmark
                                        } else {
                                            Icons.Default.BookmarkBorder
                                        },
                                        contentDescription = tr(
                                            "Bookmark ayah",
                                            "إشارة الآية"
                                        ),
                                        tint = if (isBookmarked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                Box {
                                    IconButton(onClick = { menu = true }) {
                                        Icon(
                                            Icons.Default.MoreVert,
                                            contentDescription = tr(
                                                "More options",
                                                "المزيد"
                                            )
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = menu,
                                        onDismissRequest = { menu = false }
                                    ) {
                                        // —— Reading ——
                                        Text(
                                            tr("Reading", "القراءة"),
                                            modifier = Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (mode == ReaderMode.MUSHAF_PAGE) {
                                                        tr(
                                                            "Mode: Mushaf pages",
                                                            "الوضع: صفحات المصحف"
                                                        )
                                                    } else {
                                                        tr(
                                                            "Mode: Continuous ayahs",
                                                            "الوضع: آيات متصلة"
                                                        )
                                                    }
                                                )
                                            },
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
                                                menu = false
                                            }
                                        )

                                        if (mode == ReaderMode.AYAH_SCROLL) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        tr("Text size", "حجم الخط")
                                                    )
                                                },
                                                onClick = {
                                                    showFontSlider = !showFontSlider
                                                    menu = false
                                                }
                                            )
                                        }

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Tajweed colours",
                                                        "ألوان التجويد"
                                                    )
                                                )
                                            },
                                            trailingIcon = {
                                                if (tajweed) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            onClick = {
                                                scope.launch {
                                                    prefsStore.setTajweedEnabled(!tajweed)
                                                }
                                                menu = false
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Tajweed legend",
                                                        "دليل التجويد"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                showLegend = true
                                                menu = false
                                            }
                                        )

                                        if (BuildConfig.DEBUG) {
                                            HorizontalDivider()

                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        tr(
                                                            "Nabat font preview",
                                                            "معاينة خط نبات"
                                                        )
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    showNabatFontTest = true
                                                }
                                            )
                                        }

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Translation under ayah",
                                                        "الترجمة تحت الآية"
                                                    )
                                                )
                                            },
                                            trailingIcon = {
                                                if (translationOn) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            onClick = {
                                                scope.launch {
                                                    prefsStore.setTranslationOn(!translationOn)
                                                }
                                                menu = false
                                            }
                                        )

                                        HorizontalDivider()

                                        // —— Listening ——
                                        Text(
                                            tr("Listening", "الاستماع"),
                                            modifier = Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Follow audio",
                                                        "متابعة التلاوة"
                                                    )
                                                )
                                            },
                                            trailingIcon = {
                                                if (follow) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            onClick = {
                                                scope.launch {
                                                    prefsStore.setFollowAlong(!follow)
                                                }
                                                menu = false
                                            }
                                        )

                                        HorizontalDivider()

                                        // —— Display ——
                                        Text(
                                            tr("Display", "العرض"),
                                            modifier = Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Immersive reading",
                                                        "قراءة غامرة"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                chromeVisible = false
                                                menu = false
                                                scope.launch {
                                                    prefsStore.setPlayerVisible(false)
                                                }
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    tr(
                                                        "Hide toolbar now",
                                                        "إخفاء الشريط الآن"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                chromeVisible = false
                                                menu = false
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                val label = when (chromeMode) {
                                                    "auto_toolbar" -> tr(
                                                        "Auto-hide: toolbar",
                                                        "إخفاء تلقائي: الشريط"
                                                    )
                                                    "auto_all" -> tr(
                                                        "Auto-hide: toolbar + player",
                                                        "إخفاء تلقائي: الشريط والمشغّل"
                                                    )
                                                    else -> tr(
                                                        "Toolbar: always show",
                                                        "الشريط: إظهار دائم"
                                                    )
                                                }
                                                Text(label)
                                            },
                                            onClick = {
                                                scope.launch {
                                                    val next = when (chromeMode) {
                                                        "always" -> "auto_toolbar"
                                                        "auto_toolbar" -> "auto_all"
                                                        else -> "always"
                                                    }
                                                    prefsStore.setChromeMode(next)
                                                }
                                                menu = false
                                            }
                                        )

                                        HorizontalDivider()

                                        // —— Application ——
                                        Text(
                                            tr("Application", "التطبيق"),
                                            modifier = Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        DropdownMenuItem(
                                            text = {
                                                Text(tr("Settings", "الإعدادات"))
                                            },
                                            onClick = {
                                                menu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }

                            // Subtle reading progress — 2dp, not a second toolbar row
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = 0.35f
                                )
                            )
                        }
                    }
                }
            }


            if (debugOverlay) {
                val engine by MawridDebug.engine.collectAsState()
                val logs by MawridDebug.lines.collectAsState()
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(8.dp)
                        .zIndex(9f)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            "engine=$engine  pageFont=$pageFontOn",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        logs.takeLast(6).forEach { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Bottom player — separate from the top toolbar. Overlay only;
            // never resizes the Mushaf. Headphones toggles it; seamless hides it.
            if (playerVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .zIndex(8f)
                ) {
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

            // Mushaf uses the full viewport. Top toolbar and player overlay
            // the page (zIndex) so line pitch is never tied to chrome height.
            Column(
                Modifier.fillMaxSize()
            ) {
                if (
                    showFontSlider &&
                    mode == ReaderMode.AYAH_SCROLL
                ) {
                    ReaderFontSizeControl(
                        fontSize = fontSize,
                        onFontSizeChange = { value ->
                            scope.launch {
                                prefsStore.setFontSizeSp(value)
                            }
                        }
                    )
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

    if (showNabatFontTest && BuildConfig.DEBUG) {
        Dialog(
            onDismissRequest = {
                showNabatFontTest = false
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                NabatFontTest()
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