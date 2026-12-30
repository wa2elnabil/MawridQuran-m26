
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.util.MawridDebug
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.PagePack
import com.mawrid.quran.data.mushaf.QpcFontPalette
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.ui.components.AyahArabicText
import com.mawrid.quran.ui.components.SurahHeaderDecoration
import com.mawrid.quran.ui.components.buildAyahText
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext



internal fun interface AnchorCallback {
    fun onAnchor(surah: Int, ayah: Int)
}

/** Word wash is shown only while exact timing data identifies a live word. */
internal fun activeWordForRendering(playback: PlaybackState): Int =
    if (playback.isPlaying && playback.wordSync && playback.activeWord >= 0) {
        playback.activeWord
    } else {
        -1
    }

/**
 * Applies the theme foreground to the dark neutral layers in a colored
 * QPC font, while preserving the original Tajweed colors.
 */
private fun applyQpcTheme(
    pack: PagePack?,
    page: Int,
    tajweed: Boolean,
    foregroundArgb: Int
): PagePack? {
    if (pack == null || !tajweed) return pack

    val fontFile = pack.fontFile ?: return pack

    val themedTypeface = QpcFontPalette.tajweedTypeface(
        page = page,
        fontFile = fontFile,
        foregroundArgb = foregroundArgb
    ) ?: return pack

    return pack.copy(
        colored = true,
        typeface = themedTypeface
    )
}

@Composable
internal fun MadinahPager(
    index: QuranIndex,
    layout: MushafLayout,
    surahs: Map<Int, SurahEntity>,
    language: String,
    startPage: Int,
    jumpTick: Int,
    anchorSurah: Int,
    anchorAyah: Int,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    madinahPack: MadinahPack,
    ornamentFonts: OrnamentFonts,
    pageFontOn: Boolean,
    fontSizeSp: Float,
    playback: PlaybackState,
    playingKey: Int,
    follow: Boolean,
    highlight: Color,
    tints: Map<Int, Color>,
    onAnchor: (Int, Int) -> Unit,
    onWordTap: (Int, Int, Int) -> Unit
) {
    val total = layout.pageCount

    val monochromeForegroundArgb =
        MaterialTheme.colorScheme.onBackground.toArgb()

    // Use one text-width reference for the whole QPC Mushaf. MadinahPack
    // measures only body-text lines on pages 3–604, not opening ornaments.
    val globalWidestLineAtUnit by produceState<Float?>(
        initialValue = null,
        key1 = madinahPack,
        key2 = pageFontOn
    ) {
        if (!pageFontOn) {
            value = null
        } else {
            value = runCatching {
                withContext(Dispatchers.IO) {
                    madinahPack.globalWidestTextLineAtUnit()
                }
            }.onFailure {
                android.util.Log.e("MawridReader", "Global QPC text sizing failed", it)
            }.getOrNull()
        }
    }

    val pagerState = rememberPagerState(
        initialPage = (startPage - 1).coerceIn(0, total - 1)
    ) { total }

    LaunchedEffect(jumpTick) {
        val target = (index.pageOf(anchorSurah, anchorAyah) - 1)
            .coerceIn(0, total - 1)

        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { pageIndex ->
            if (index.pageOf(anchorSurah, anchorAyah) != pageIndex + 1) {
                index.firstOnPage(pageIndex + 1)?.let {
                    onAnchor(it.surahId, it.ayahNumber)
                }
            }
        }
    }

    LaunchedEffect(
        playback.surahId,
        playback.ayahNumber,
        playback.isPlaying,
        follow,
        anchorSurah
    ) {
        if (follow && playback.isPlaying) {
            val targetPage =
                index.pageOf(playback.surahId, playback.ayahNumber) - 1

            if (
                targetPage != pagerState.currentPage &&
                !pagerState.isScrollInProgress
            ) {
                pagerState.animateScrollToPage(
                    targetPage.coerceIn(0, total - 1)
                )
            }

            onAnchor(playback.surahId, playback.ayahNumber)
        }
    }

    // Prefetch QPC pages only when the QPC renderer is enabled.
    LaunchedEffect(
        pagerState,
        tajweed,
        pageFontOn,
        monochromeForegroundArgb
    ) {
        if (pageFontOn) {
            snapshotFlow { pagerState.currentPage }
                .collectLatest { pageIndex ->
                    madinahPack.prefetchAround(
                        page = pageIndex + 1,
                        wantColored = tajweed,
                        radius = 2,
                        foregroundArgb = monochromeForegroundArgb
                    )
                }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        HorizontalPager(
            state = pagerState,
            reverseLayout = true,
            beyondViewportPageCount = 3,
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            val page = pageIndex + 1

            var pack by remember(
                page,
                tajweed,
                monochromeForegroundArgb,
                pageFontOn
            ) {
                // Palette generation reads and rewrites font files; defer it
                // to the page-loading effect instead of doing disk I/O here.
                mutableStateOf<PagePack?>(null)
            }

            var loadingPack by remember(
                page,
                tajweed,
                monochromeForegroundArgb,
                pageFontOn
            ) {
                mutableStateOf(pageFontOn && pack == null)
            }

            var pageLoadFailed by remember(
                page,
                tajweed,
                monochromeForegroundArgb,
                pageFontOn
            ) {
                mutableStateOf(false)
            }

            var retryCount by remember(page) {
                mutableIntStateOf(0)
            }

            LaunchedEffect(
                pack,
                pageFontOn,
                page,
                pageLoadFailed
            ) {
                when {
                    !pageFontOn -> MawridDebug.setEngine("unicode")
                    pack != null -> MawridDebug.setEngine("qpc")
                    pageLoadFailed ->
                        MawridDebug.setEngine("unicode-fallback")
                    else -> MawridDebug.setEngine("loading")
                }
            }

            LaunchedEffect(
                page,
                tajweed,
                pageFontOn,
                monochromeForegroundArgb,
                retryCount
            ) {
                if (!pageFontOn) {
                    pack = null
                    loadingPack = false
                    pageLoadFailed = false
                    return@LaunchedEffect
                }

                val hadPack = pack != null

                if (!hadPack) {
                    loadingPack = true
                }

                pageLoadFailed = false

                val (candidate, valid) = withContext(Dispatchers.IO) {
                    val cached = madinahPack.peek(
                        page,
                        tajweed,
                        monochromeForegroundArgb
                    )

                    val loaded = cached ?: madinahPack.ensure(
                        page,
                        tajweed,
                        monochromeForegroundArgb
                    )

                    val themed = applyQpcTheme(
                        pack = loaded,
                        page = page,
                        tajweed = tajweed,
                        foregroundArgb = monochromeForegroundArgb
                    )

                    val isValid = themed != null &&
                        themed.page == page &&
                        madinahPack.integrityOk(
                            themed,
                            page,
                            layout,
                            index
                        )

                    themed to isValid
                }

                if (valid) {
                    pack = candidate
                    pageLoadFailed = false
                } else if (!hadPack) {
                    pack = null
                    pageLoadFailed = true
                    madinahPack.invalidatePage(page)
                }

                loadingPack = false
            }

            val first = index.firstOnPage(page)

            Column(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (language == "ar") {
                            LayoutDirection.Rtl
                        } else {
                            LayoutDirection.Ltr
                        }
                ) {
                    val surahName = first?.let {
                        surahs[it.surahId]?.let { surah ->
                            if (language == "ar") {
                                surah.nameAr
                            } else {
                                surah.nameEn
                            }
                        }
                    }.orEmpty()

                    val juz = first?.juz ?: 0

                    val hizb = first?.let {
                        index.get(it.surahId, it.ayahNumber)?.ayah?.hizb
                    } ?: 0

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            if (language == "ar") {
                                "$surahName  ·  جزء ${num(juz)}  ·  حزب ${num(hizb)}"
                            } else {
                                "$surahName · ${tr("Juz", "جزء")} ${num(juz)} · " +
                                    "${tr("Hizb", "حزب")} ${num(hizb)}"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Box(Modifier.weight(1f)) {
                    if (pageFontOn) {
                        MadinahPageView(
                            page = page,
                            index = index,
                            layout = layout,
                            surahs = surahs,
                            language = language,
                            pack = pack,
                            ornamentFonts = ornamentFonts,
                            tajweed = tajweed,
                            tajweedRepo = tajweedRepo,
                            playingAyahKey = playingKey,
                            activeWord0 = activeWordForRendering(playback),
                            activeColor = highlight,
                            ayahTints = tints,
                            loading = loadingPack,
                            loadFailed = pageLoadFailed,
                            onRetry = {
                                retryCount++
                            },
                            globalWidestLineAtUnit = globalWidestLineAtUnit,
                            onWordTap = onWordTap
                        )
                    } else {
                        UnicodeMushafPage(
                            page = page,
                            fontSizeSp = fontSizeSp,
                            index = index,
                            layout = layout,
                            surahs = surahs,
                            tajweed = tajweed,
                            tajweedRepo = tajweedRepo,
                            playingAyahKey = playingKey,
                            activeWord0 = activeWordForRendering(playback),
                            activeColor = highlight,
                            onWordTap = onWordTap
                        )
                    }
                }

                // A dedicated, prominent page medallion below the page.
                // It is outside the 15-line viewport and does not affect Mushaf geometry.
                val pageNumberOrnament = MaterialTheme.colorScheme.secondary
                val pageNumberAccent = MaterialTheme.colorScheme.tertiary
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val centerY = size.height / 2f
                        val centerX = size.width / 2f
                        val ornament = pageNumberOrnament
                        val accent = pageNumberAccent
                        val halfRule = size.width * 0.31f
                        drawLine(
                            ornament.copy(alpha = 0.46f),
                            Offset(size.width * 0.08f, centerY),
                            Offset(centerX - 31.dp.toPx(), centerY),
                            strokeWidth = 0.8.dp.toPx()
                        )
                        drawLine(
                            ornament.copy(alpha = 0.46f),
                            Offset(centerX + 31.dp.toPx(), centerY),
                            Offset(size.width * 0.92f, centerY),
                            strokeWidth = 0.8.dp.toPx()
                        )
                        for (side in listOf(-1f, 1f)) {
                            val x = centerX + side * halfRule
                            drawCircle(ornament.copy(alpha = 0.78f), 2.2.dp.toPx(), Offset(x, centerY))
                            drawCircle(accent.copy(alpha = 0.72f), 4.1.dp.toPx(), Offset(x, centerY),
                                style = Stroke(0.75.dp.toPx()))
                        }
                        drawCircle(ornament.copy(alpha = 0.68f), 19.dp.toPx(),
                            Offset(centerX, centerY), style = Stroke(0.8.dp.toPx()))
                        drawCircle(accent.copy(alpha = 0.52f), 22.dp.toPx(),
                            Offset(centerX, centerY), style = Stroke(0.45.dp.toPx()))
                    }
                    Text(
                        num(page),
                        textAlign = TextAlign.Center,
                        fontFamily = QuranTextFont,
                        fontSize = 23.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                }
        }
    }
}

// ===============================================================================================
// Simple ayah list mushaf
// ===============================================================================================

@Composable
internal fun AyahListReader(
    repository: QuranRepository,
    index: QuranIndex,
    surahs: Map<Int, SurahEntity>,
    language: String,
    anchorSurah: Int,
    anchorAyah: Int,
    jumpTick: Int,
    fontSizeSp: Float,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    playback: PlaybackState,
    follow: Boolean,
    highlight: Color,
    tints: Map<Int, Color>,
    translations: Map<Int, String>,
    translationOn: Boolean,
    onAnchor: (Int, Int) -> Unit,
    onGoSurah: (Int) -> Unit,
    onTap: (surah: Int, ayah: Int, token: Int) -> Unit
) {
    var ayahs by remember {
        mutableStateOf<List<AyahEntity>>(emptyList())
    }

    var loadedSurah by remember {
        mutableIntStateOf(-1)
    }

    LaunchedEffect(anchorSurah) {
        if (anchorSurah != loadedSurah) {
            ayahs = repository.getAyahsBySurah(anchorSurah)
            loadedSurah = anchorSurah
        }
    }

    val listState = rememberLazyListState()
    val listBackground = MaterialTheme.colorScheme.background

    val colorOf = remember(listBackground) {
        { rule: String ->
            com.mawrid.quran.data.tajweed.readableTajweed(
                rule,
                listBackground
            )
        }
    }

    LaunchedEffect(loadedSurah, ayahs, jumpTick) {
        if (ayahs.isEmpty() || loadedSurah != anchorSurah) {
            return@LaunchedEffect
        }

        val targetIndex = ayahs.indexOfFirst {
            it.ayahNumber == anchorAyah
        }

        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex + 1)
        }
    }

    LaunchedEffect(ayahs) {
        snapshotFlow {
            listState.firstVisibleItemIndex
        }.collect { visibleIndex ->
            val ayah = ayahs.getOrNull(
                (visibleIndex - 1).coerceAtLeast(0)
            ) ?: return@collect

            if (
                ayah.surahId == anchorSurah &&
                ayah.ayahNumber != anchorAyah
            ) {
                onAnchor(ayah.surahId, ayah.ayahNumber)
            }
        }
    }

    LaunchedEffect(
        playback.surahId,
        playback.ayahNumber,
        playback.isPlaying,
        follow,
        ayahs
    ) {
        if (!follow || !playback.isPlaying) return@LaunchedEffect

        if (playback.surahId != anchorSurah) {
            onGoSurah(playback.surahId)
            onAnchor(playback.surahId, playback.ayahNumber)
            return@LaunchedEffect
        }

        val targetIndex = ayahs.indexOfFirst {
            it.ayahNumber == playback.ayahNumber
        }

        if (targetIndex >= 0 && !listState.isScrollInProgress) {
            listState.animateScrollToItem(targetIndex + 1)
        }

        onAnchor(playback.surahId, playback.ayahNumber)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            SurahHeaderDecoration(
                name = surahs[anchorSurah]?.let {
                    if (language == "ar") it.nameAr else it.nameEn
                } ?: "$anchorSurah",
                arName = surahs[anchorSurah]?.nameAr.orEmpty(),
                surahNumber = anchorSurah,
                language = language,
                basmala = if (anchorSurah != 1 && anchorSurah != 9) {
                    index.get(1, 1)?.text
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        itemsIndexed(
            ayahs,
            key = { _, ayah -> ayah.id }
        ) { _, ayah ->
            val indexedAyah = index.get(
                ayah.surahId,
                ayah.ayahNumber
            ) ?: return@itemsIndexed

            val key = ayah.surahId * 1000 + ayah.ayahNumber

            val isPlaying =
                playback.hasSession &&
                    playback.surahId == ayah.surahId &&
                    playback.ayahNumber == ayah.ayahNumber

            // Word highlighting is meaningful only when exact timing data
            // is active. Do not coerce -1 to zero: that falsely highlights
            // the first word during timing gaps or ayah-only playback.
            val activeWord = if (
                isPlaying &&
                playback.wordSync &&
                playback.activeWord >= 0
            ) {
                playback.activeWord
            } else {
                -1
            }

            val marker = MaterialTheme.colorScheme.onBackground

            val annotated = remember(
                key,
                tajweed,
                activeWord,
                highlight,
                fontSizeSp,
                marker,
                colorOf
            ) {
                buildAyahText(
                    indexedAyah.text,
                    indexedAyah.words,
                    tajweedRepo.spansFor(indexedAyah),
                    tajweed,
                    activeWord,
                    highlight,
                    ayah.ayahNumber,
                    marker,
                    fontSizeSp,
                    colorOf
                )
            }

            val background = when {
                isPlaying -> highlight.copy(
                    alpha = highlight.alpha * 0.35f
                )
                else -> tints[key] ?: Color.Transparent
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(background)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AyahArabicText(
                    annotated = annotated,
                    words = indexedAyah.words,
                    fontSize = fontSizeSp.sp,
                    onWordTap = { token ->
                        onTap(
                            ayah.surahId,
                            ayah.ayahNumber,
                            token
                        )
                    },
                    onLongPress = {
                        onTap(
                            ayah.surahId,
                            ayah.ayahNumber,
                            -1
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (translationOn) {
                    translations[ayah.ayahNumber]?.let { translation ->
                        Text(
                            translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                @Composable
                fun PreviousSurahButton() {
                    OutlinedButton(
                        onClick = {
                            if (anchorSurah > 1) {
                                onGoSurah(anchorSurah - 1)
                            }
                        },
                        enabled = anchorSurah > 1
                    ) {
                        Text(tr("Previous surah", "السورة السابقة"))
                    }
                }

                @Composable
                fun NextSurahButton() {
                    OutlinedButton(
                        onClick = {
                            if (anchorSurah < 114) {
                                onGoSurah(anchorSurah + 1)
                            }
                        },
                        enabled = anchorSurah < 114
                    ) {
                        Text(tr("Next surah", "السورة التالية"))
                    }
                }

                if (language == "ar") {
                    NextSurahButton()
                    PreviousSurahButton()
                } else {
                    PreviousSurahButton()
                    NextSurahButton()
                }
            }
        }
    }
}
