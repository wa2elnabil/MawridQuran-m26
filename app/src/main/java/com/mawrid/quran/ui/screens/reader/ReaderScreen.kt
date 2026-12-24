package com.mawrid.quran.ui.screens.reader

/**
 * Reader: top app bar, optional audio bar, mushaf pager or ayah list.
 *
 * Toolbar and player are stacked in one measured layout.
 * The page area reserves their combined collapsed height permanently.
 * Expanding the player overlays the Quran content.
 * Last position is written to DataStore.
 */

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.CompositionLocalProvider
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.audio.PlayRequest
import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.PagePack
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.AyahArabicText
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.SurahHeaderDecoration
import com.mawrid.quran.ui.components.buildAyahText
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.theme.highlightColorFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private class SheetTarget(val surah: Int, val ayah: Int, val token: Int)

/** Keep the on-screen error useful; full stack traces belong in Logcat, not in the Quran reader. */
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

    val mode by prefsStore.readerMode.collectAsState(initial = ReaderMode.MUSHAF_PAGE)
    val fontSize by prefsStore.fontSizeSp.collectAsState(initial = 28f)
    val reciterId by prefsStore.reciterId.collectAsState(initial = "husary_murattal")
    val speed by prefsStore.playbackSpeed.collectAsState(initial = 1f)
    val theme by prefsStore.theme.collectAsState(initial = AppTheme.MADINAH_CREAM)
    val tajweed by prefsStore.tajweedEnabled.collectAsState(initial = true)

    // QPC V4 fonts are bundled in the APK and installed automatically offline.
    val pageFontOn = true

    val follow by prefsStore.followAlong.collectAsState(initial = true)
    val playerVisible by prefsStore.playerVisible.collectAsState(initial = true)
    val playerExpanded by prefsStore.playerExpanded.collectAsState(initial = false)
    val translationOn by prefsStore.translationOn.collectAsState(initial = false)
    val translationId by prefsStore.translationId.collectAsState(initial = UserPrefsStore.DEFAULT_TRANSLATION)

    // The selected tafsir is an edition slug. Null means no tafsir is selected.
    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsState(initial = null)

    val keepOn by prefsStore.keepScreenOn.collectAsState(initial = false)
    val playback by audioController.state.collectAsState()

    val bookmarks by repository.observeBookmarks().collectAsState(initial = emptyList())

    var loadError by remember { mutableStateOf<String?>(null) }

    val index by produceState<QuranIndex?>(null) {
        try {
            value = repository.index()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            android.util.Log.e("MawridReader", "Quran index loading failed", t)
            loadError = "Quran text/index: ${readerErrorSummary(t)}"
        }
    }

    val layout by produceState<MushafLayout?>(null) {
        try {
            value = MushafLayout.load(ctx)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            android.util.Log.e("MawridReader", "Madinah page layout loading failed", t)
            loadError = "Madinah page layout: ${readerErrorSummary(t)}"
        }
    }

    val surahList by produceState<List<SurahEntity>>(emptyList()) {
        value = repository.getSurahs()
    }

    val surahs = remember(surahList) { surahList.associateBy { it.id } }

    fun surahTitle(id: Int) =
        surahs[id]?.let { if (ar) it.nameAr else it.nameEn } ?: digits(id, ar)

    var repeat by remember { mutableStateOf(RepeatSettings()) }

    LaunchedEffect(Unit) {
        repeat = RepeatSettings(
            prefsStore.repeatScope.first(),
            prefsStore.repeatCount.first(),
            prefsStore.repeatPauseMs.first()
        )
        if (showPlayer) prefsStore.setPlayerVisible(true)
    }

    var anchorSurah by remember { mutableIntStateOf(surahId) }
    var anchorAyah by remember { mutableIntStateOf(initialAyah) }
    var jumpTick by remember { mutableIntStateOf(0) }

    var flashKey by remember {
        mutableIntStateOf(if (initialAyah > 1) surahId * 1000 + initialAyah else -1)
    }

    var sheet by remember { mutableStateOf<SheetTarget?>(null) }
    var showJump by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var showFontSlider by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }

    // Permanent reservation for the combined toolbar + collapsed player.
    // Update it only when both are visible and the player is collapsed.
    // Hiding either one or expanding the player must not change this value.
    var topChromeHeightPx by remember { mutableIntStateOf(0) }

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
        HashMap<Int, Color>().also { m ->
            bookmarks.forEach { b ->
                m[b.surahId * 1000 + b.ayahNumber] =
                    BookmarkColors[b.color.coerceIn(0, BookmarkColors.lastIndex)]
                        .copy(alpha = 0.22f)
            }
            if (flashKey > 0) m[flashKey] = highlight.copy(alpha = 0.6f)
        }
    }

    fun jumpTo(s: Int, a: Int, flash: Boolean = true) {
        anchorSurah = s
        anchorAyah = a
        jumpTick++
        if (flash) flashKey = s * 1000 + a
    }

    fun startPlayback(s: Int, a: Int, rs: RepeatSettings = repeat) {
        val sur = surahs[s] ?: return
        audioController.play(
            PlayRequest(s, surahTitle(s), sur.ayahCount, reciterId, a, rs, speed)
        )
    }

    fun updateRepeat(r: RepeatSettings) {
        repeat = r
        scope.launch {
            prefsStore.setRepeat(r.scope, r.count, r.pauseMs)
        }
        if (playback.hasSession && playback.isPlaying) {
            startPlayback(playback.surahId, playback.ayahNumber, r)
        }
    }

    val translationSurah =
        if (mode == ReaderMode.AYAH_SCROLL) anchorSurah
        else if (playback.hasSession) playback.surahId else anchorSurah

    var translations by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }

    LaunchedEffect(translationSurah, translationOn, translationId) {
        translations = if (translationOn) {
            repository.translationsOfSurah(translationId, translationSurah)
        } else {
            emptyMap()
        }
    }

    val idx = index
    val lay = layout
    val anchorPage = idx?.pageOf(anchorSurah, anchorAyah) ?: 1

    val playingKey =
        if (playback.hasSession) playback.surahId * 1000 + playback.ayahNumber else -1

    Scaffold(topBar = {}) { _ ->
        Box(Modifier.fillMaxSize()) {

            // Restore button when the toolbar/player are hidden.
            if (!chromeVisible) {
                Surface(
                    onClick = { chromeVisible = true },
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
                            contentDescription = tr("Show bars", "إظهار الشريطين"),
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
                        .onSizeChanged { size ->
                            // Capture only the combined collapsed height.
                            // Never overwrite it when the player is hidden
                            // or expanded.
                            if (playerVisible && !playerExpanded) {
                                topChromeHeightPx = size.height
                            }
                        }
                ) {
                    TopAppBar(
                        title = {},
                        navigationIcon = {},
                        actions = {
                            IconButton(onClick = onOpenSearch) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = tr("Search", "بحث")
                                )
                            }

                            IconButton(onClick = { showJump = true }) {
                                Icon(
                                    Icons.Default.FormatListNumbered,
                                    contentDescription = tr("Go to", "انتقال")
                                )
                            }

                            IconButton(onClick = {
                                scope.launch {
                                    prefsStore.setReaderMode(
                                        if (mode == ReaderMode.AYAH_SCROLL)
                                            ReaderMode.MUSHAF_PAGE
                                        else
                                            ReaderMode.AYAH_SCROLL
                                    )
                                }
                                jumpTick++
                            }) {
                                Icon(
                                    if (mode == ReaderMode.MUSHAF_PAGE)
                                        Icons.Default.ViewAgenda
                                    else
                                        Icons.Default.ViewDay,
                                    contentDescription = tr("Switch mushaf", "تبديل المصحف")
                                )
                            }

                            IconButton(onClick = {
                                scope.launch {
                                    prefsStore.setPlayerVisible(!playerVisible)
                                }
                            }) {
                                Icon(
                                    Icons.Default.Headphones,
                                    contentDescription = tr("Player", "المشغّل"),
                                    tint = if (playerVisible)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = tr("Settings", "الإعدادات")
                                )
                            }

                            IconButton(onClick = { chromeVisible = false }) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = tr("Hide bars", "إخفاء الشريطين")
                                )
                            }

                            Box {
                                IconButton(onClick = { menu = true }) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = tr("More options", "خيارات إضافية")
                                    )
                                }

                                DropdownMenu(
                                    expanded = menu,
                                    onDismissRequest = { menu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${tr("Tajweed colours", "ألوان التجويد")}: " +
                                                    if (tajweed)
                                                        tr("on", "تشغيل")
                                                    else
                                                        tr("off", "إيقاف")
                                            )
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
                                            Text(tr("Tajweed legend", "دليل الألوان"))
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
                                                    if (translationOn)
                                                        tr("on", "تشغيل")
                                                    else
                                                        tr("off", "إيقاف")
                                            )
                                        },
                                        onClick = {
                                            scope.launch {
                                                prefsStore.setTranslationOn(!translationOn)
                                            }
                                            menu = false
                                        }
                                    )

                                    if (mode == ReaderMode.AYAH_SCROLL) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(tr("Text size", "حجم الخط"))
                                            },
                                            onClick = {
                                                showFontSlider = !showFontSlider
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
                                if (playback.hasSession)
                                    playback.surahId
                                else
                                    anchorSurah
                            ),
                            ayahCount = surahs[
                                if (playback.hasSession)
                                    playback.surahId
                                else
                                    anchorSurah
                            ]?.ayahCount ?: 1,
                            currentAyah = if (playback.hasSession)
                                playback.ayahNumber
                            else
                                anchorAyah,
                            reciterId = reciterId,
                            expanded = playerExpanded,
                            repeat = repeat,
                            followAlong = follow,

                            onPlayPause = {
                                if (playback.hasSession) {
                                    audioController.playPause()
                                } else {
                                    startPlayback(anchorSurah, anchorAyah)
                                }
                            },

                            onPrev = {
                                if (playback.hasSession) {
                                    val s = playback.surahId
                                    val a = playback.ayahNumber

                                    if (a <= 1) {
                                        if (s > 1) {
                                            val previousAyah =
                                                surahs[s - 1]?.ayahCount ?: 1
                                            startPlayback(s - 1, previousAyah)
                                            jumpTo(s - 1, previousAyah, flash = false)
                                        }
                                    } else {
                                        audioController.skipAyah(-1)
                                        jumpTo(s, a - 1, flash = false)
                                    }
                                } else if (anchorAyah <= 1 && anchorSurah > 1) {
                                    val previousAyah =
                                        surahs[anchorSurah - 1]?.ayahCount ?: 1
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
                                    val s = playback.surahId
                                    val a = playback.ayahNumber
                                    val count = surahs[s]?.ayahCount ?: 1

                                    if (a >= count) {
                                        if (s < 114) {
                                            startPlayback(s + 1, 1)
                                            jumpTo(s + 1, 1, flash = false)
                                        }
                                    } else {
                                        audioController.skipAyah(1)
                                        jumpTo(s, a + 1, flash = false)
                                    }
                                } else {
                                    val count =
                                        surahs[anchorSurah]?.ayahCount ?: 1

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
                                val s = if (playback.hasSession)
                                    playback.surahId
                                else
                                    anchorSurah

                                val a = if (playback.hasSession)
                                    playback.ayahNumber
                                else
                                    anchorAyah

                                startPlayback(s, a)
                                jumpTo(s, a, flash = false)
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
                                }
                            },

                            onReciter = { id ->
                                scope.launch {
                                    prefsStore.setReciterId(id)
                                }

                                if (playback.hasSession) {
                                    if (playback.isPlaying) {
                                        val sur = surahs[playback.surahId]
                                        if (sur != null) {
                                            audioController.play(
                                                PlayRequest(
                                                    playback.surahId,
                                                    surahTitle(playback.surahId),
                                                    sur.ayahCount,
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
                                        // starts a fresh session with the newly
                                        // selected reciter.
                                        audioController.stop()
                                    }
                                }
                            },

                            onSpeed = { v ->
                                scope.launch {
                                    prefsStore.setPlaybackSpeed(v)
                                }
                                audioController.setSpeed(v)
                            },

                            onRepeat = { r ->
                                scope.launch {
                                    prefsStore.setRepeat(
                                        r.scope,
                                        r.count,
                                        r.pauseMs
                                    )
                                }
                            },

                            onFollow = { v ->
                                scope.launch {
                                    prefsStore.setFollowAlong(v)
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
                if (showFontSlider && mode == ReaderMode.AYAH_SCROLL) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(num(20), style = MaterialTheme.typography.labelSmall)

                        Slider(
                            value = fontSize,
                            onValueChange = { v ->
                                scope.launch {
                                    prefsStore.setFontSizeSp(v)
                                }
                            },
                            valueRange = 20f..44f,
                            modifier = Modifier.weight(1f)
                        )

                        Text(num(44), style = MaterialTheme.typography.labelSmall)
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
                            tr("Unable to load the Quran reader", "تعذّر تحميل قارئ القرآن"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            loadError.orEmpty(),
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            tr("Technical details were written to Logcat under MawridReader.", "تم تسجيل التفاصيل التقنية في سجل Logcat تحت الاسم MawridReader."),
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
                            onAnchor = { s, a ->
                                anchorSurah = s
                                anchorAyah = a
                            },
                            onWordTap = { s, a, w ->
                                sheet = SheetTarget(s, a, w)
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
                            onAnchor = { s, a ->
                                anchorSurah = s
                                anchorAyah = a
                            },
                            onGoSurah = { s ->
                                jumpTo(s, 1, flash = false)
                            },
                            onTap = { s, a, token ->
                                sheet = SheetTarget(s, a, token)
                            }
                        )
                    }
                }
            }
        }
    }

    // ---- sheets -----------------------------------------------------------------------------------

    sheet?.let { t ->
        val ia = idx?.get(t.surah, t.ayah)

        if (ia != null) {
            val bookmark by repository
                .observeBookmark(t.surah, t.ayah)
                .collectAsState(initial = null)

            val word0 =
                if (t.token >= 0)
                    ia.words.tokenToWord.getOrNull(t.token) ?: -1
                else
                    -1

            var wordInfo by remember(t.surah, t.ayah, t.token) {
                mutableStateOf<WordInfo?>(null)
            }

            var sheetTranslation by remember(t.surah, t.ayah) {
                mutableStateOf<String?>(null)
            }

            var sheetTafsir by remember(t.surah, t.ayah, selectedTafsirId) {
                mutableStateOf<String?>(null)
            }

            LaunchedEffect(
                t.surah,
                t.ayah,
                t.token,
                translationOn,
                translationId,
                selectedTafsirId
            ) {
                if (word0 >= 0) {
                    val toks = ia.words.tokensOfWord(word0)
                    val arabic = if (toks.isEmpty()) "" else ia.wordList[word0]
                    val m = repository.wordMeanings(t.surah, t.ayah)
                        .firstOrNull { it.word == word0 + 1 }

                    wordInfo = WordInfo(arabic, m?.gloss, m?.translit)
                } else {
                    wordInfo = null
                }

                sheetTranslation = if (translationOn) {
                    repository.translationsOfSurah(translationId, t.surah)[t.ayah]
                } else {
                    null
                }

                sheetTafsir = selectedTafsirId?.let { tafsirId ->
                    repository.tafsirOfAyah(tafsirId, t.surah, t.ayah)
                }
            }

            AyahSheet(
                surahName = surahTitle(t.surah),
                surah = t.surah,
                ayah = t.ayah,
                page = ia.ayah.page,
                juz = ia.ayah.juz,
                ayahText = ia.text,
                word = wordInfo,
                translation = sheetTranslation,
                tafsir = sheetTafsir,
                bookmark = bookmark,

                onPlayFromHere = {
                    startPlayback(
                        t.surah,
                        t.ayah,
                        repeat.copy(
                            scope = if (repeat.scope == RepeatScope.RANGE)
                                RepeatScope.OFF
                            else
                                repeat.scope
                        )
                    )
                    sheet = null
                },

                onPlayOnly = {
                    startPlayback(
                        t.surah,
                        t.ayah,
                        RepeatSettings(RepeatScope.AYAH, 1, 0)
                    )
                    sheet = null
                },

                onPlayWord = {
                    if (word0 >= 0) {
                        val surah = surahs[t.surah]
                        if (surah != null) {
                            audioController.playWord(
                                PlayRequest(
                                    t.surah,
                                    surahTitle(t.surah),
                                    surah.ayahCount,
                                    reciterId,
                                    t.ayah,
                                    RepeatSettings(RepeatScope.AYAH, 1, 0),
                                    speed
                                ),
                                wordNumber = word0 + 1
                            )
                            sheet = null
                        }
                    }
                },

                onSaveBookmark = { c, n ->
                    scope.launch {
                        repository.saveBookmark(t.surah, t.ayah, c, n)
                    }
                    sheet = null
                },

                onRemoveBookmark = {
                    scope.launch {
                        repository.removeBookmark(t.surah, t.ayah)
                    }
                    sheet = null
                },

                onCopy = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                        as ClipboardManager
                    cm.setPrimaryClip(
                        ClipData.newPlainText("ayah", ia.text)
                    )
                    sheet = null
                },

                onDismiss = { sheet = null }
            )
        } else {
            sheet = null
        }
    }

    if (showJump) {
        JumpSheet(
            repository = repository,
            surahs = surahList,
            onPick = { s, a ->
                showJump = false
                jumpTo(s, a)
            },
            onDismiss = { showJump = false }
        )
    }

    if (showLegend) {
        TajweedLegendDialog {
            showLegend = false
        }
    }
}