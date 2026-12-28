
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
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
import kotlinx.coroutines.flow.collectLatest


/**
 * Fine manuscript frame confined to the page's outer margin. The Quran
 * glyphs and Tajweed spans remain rendered by the existing page views.
 */
@Composable
private fun MushafPageFrame(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val gold = scheme.tertiary.copy(alpha = 0.56f)
    val accent = scheme.primary.copy(alpha = 0.34f)
    val hairline = scheme.outline.copy(alpha = 0.24f)

    Box(modifier.padding(4.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 2.dp.toPx()
            val radius = 9.dp.toPx()
            drawRoundRect(
                color = hairline,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                style = Stroke(0.8.dp.toPx())
            )
            val inner = inset + 3.dp.toPx()
            drawRoundRect(
                color = gold.copy(alpha = 0.48f),
                topLeft = androidx.compose.ui.geometry.Offset(inner, inner),
                size = androidx.compose.ui.geometry.Size(size.width - inner * 2f, size.height - inner * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.72f, radius * 0.72f),
                style = Stroke(0.55.dp.toPx())
            )

            val cx = 11.dp.toPx()
            val cy = 11.dp.toPx()
            val centers = listOf(
                androidx.compose.ui.geometry.Offset(cx, cy),
                androidx.compose.ui.geometry.Offset(size.width - cx, cy),
                androidx.compose.ui.geometry.Offset(cx, size.height - cy),
                androidx.compose.ui.geometry.Offset(size.width - cx, size.height - cy)
            )
            centers.forEach { center ->
                for (i in 0 until 8) {
                    rotate(degrees = i * 45f, pivot = center) {
                        drawOval(
                            color = accent,
                            topLeft = androidx.compose.ui.geometry.Offset(
                                center.x - 1.45.dp.toPx(),
                                center.y - 7.2.dp.toPx()
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                2.9.dp.toPx(),
                                5.8.dp.toPx()
                            ),
                            style = Stroke(0.75.dp.toPx())
                        )
                    }
                }
                drawCircle(gold, radius = 1.35.dp.toPx(), center = center)
                val diamond = Path().apply {
                    moveTo(center.x, center.y - 2.1.dp.toPx())
                    lineTo(center.x + 2.1.dp.toPx(), center.y)
                    lineTo(center.x, center.y + 2.1.dp.toPx())
                    lineTo(center.x - 2.1.dp.toPx(), center.y)
                    close()
                }
                drawPath(diamond, gold.copy(alpha = 0.8f), style = Stroke(0.65.dp.toPx()))
            }

            val stem = 8.dp.toPx()
            val stems = listOf(
                Triple(1f, 1f, androidx.compose.ui.geometry.Offset(inset + 5.dp.toPx(), inset + 5.dp.toPx())),
                Triple(-1f, 1f, androidx.compose.ui.geometry.Offset(size.width - inset - 5.dp.toPx(), inset + 5.dp.toPx())),
                Triple(1f, -1f, androidx.compose.ui.geometry.Offset(inset + 5.dp.toPx(), size.height - inset - 5.dp.toPx())),
                Triple(-1f, -1f, androidx.compose.ui.geometry.Offset(size.width - inset - 5.dp.toPx(), size.height - inset - 5.dp.toPx()))
            )
            stems.forEach { (sx, sy, origin) ->
                val path = Path().apply {
                    moveTo(origin.x, origin.y + sy * stem)
                    quadraticTo(origin.x + sx * stem * 0.15f, origin.y + sy * stem * 0.2f, origin.x + sx * stem, origin.y)
                }
                drawPath(path, accent, style = Stroke(0.8.dp.toPx()))
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 22.dp)
        ) {
            content()
        }
    }
}

internal fun interface AnchorCallback {
    fun onAnchor(surah: Int, ayah: Int)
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
                mutableStateOf(
                    if (pageFontOn) {
                        applyQpcTheme(
                            pack = madinahPack.peek(
                                page,
                                tajweed,
                                monochromeForegroundArgb
                            ),
                            page = page,
                            tajweed = tajweed,
                            foregroundArgb = monochromeForegroundArgb
                        )
                    } else {
                        null
                    }
                )
            }

            var loadingPack by remember(page, pageFontOn) {
                mutableStateOf(pageFontOn && pack == null)
            }

            var pageLoadFailed by remember(page) {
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

                val candidate = applyQpcTheme(
                    pack = loaded,
                    page = page,
                    tajweed = tajweed,
                    foregroundArgb = monochromeForegroundArgb
                )

                val valid = candidate != null &&
                    candidate.page == page &&
                    madinahPack.integrityOk(
                        candidate,
                        page,
                        layout,
                        index
                    )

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

            MushafPageFrame(Modifier.fillMaxSize()) {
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

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.weight(1f))

                        Text(
                            if (language == "ar") {
                                "$surahName  ·  صفحة ${num(page)}  ·  جزء ${num(juz)}  ·  حزب ${num(hizb)}"
                            } else {
                                "$surahName · ${tr("Page", "صفحة")} ${num(page)} · " +
                                    "${tr("Juz", "جزء")} ${num(juz)} · " +
                                    "${tr("Hizb", "حزب")} ${num(hizb)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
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
                            activeWord0 = if (playback.wordSync) {
                                playback.activeWord
                            } else {
                                -1
                            },
                            activeColor = highlight,
                            ayahTints = tints,
                            loading = loadingPack,
                            loadFailed = pageLoadFailed,
                            onRetry = {
                                retryCount++
                            },
                            onWordTap = onWordTap
                        )
                    } else {
                        UnicodeMushafPage(
                            page = page,
                            index = index,
                            layout = layout,
                            surahs = surahs,
                            tajweed = tajweed,
                            tajweedRepo = tajweedRepo,
                            playingAyahKey = playingKey,
                            activeColor = highlight,
                            onWordTap = onWordTap
                        )
                    }
                }

                Text(
                    num(page),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontFamily = QuranTextFont,
                    style = MaterialTheme.typography.labelMedium,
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
                    .padding(horizontal = 12.dp)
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

            val activeWord = if (isPlaying) {
                playback.activeWord.coerceAtLeast(0)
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
                    .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                .padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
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
