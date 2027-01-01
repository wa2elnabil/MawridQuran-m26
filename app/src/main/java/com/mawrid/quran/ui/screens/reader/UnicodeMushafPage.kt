
package com.mawrid.quran.ui.screens.reader

import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.data.entity.SurahEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.MushafLine
import com.mawrid.quran.data.mushaf.WordRef
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.data.tajweed.readableTajweed
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.QuranTextArtificialBoldFont
import com.mawrid.quran.ui.components.UnicodeQuranTypeface
import com.mawrid.quran.ui.components.MushafPageFrame
import com.mawrid.quran.ui.components.BasmalaOrnament
import com.mawrid.quran.ui.components.SurahBanner
import com.mawrid.quran.ui.theme.mushafOrnamentPalette
import kotlin.math.ceil

private data class UnicodeWordHit(
    val start: Int,
    val end: Int,
    val ref: WordRef
)

private data class UnicodeRenderedLine(
    val text: SpannableStringBuilder,
    val wordHits: List<UnicodeWordHit>
)

private fun buildUnicodeLine(
    line: MushafLine.Words,
    index: QuranIndex,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    pageBackground: Color,
    foreground: Color,
    playingAyahKey: Int,
    ayahHighlightColor: Color,
    wordHighlightColor: Color,
    ayahTints: Map<Int, Color>,
    activeWord0: Int
): UnicodeRenderedLine {
    val output = SpannableStringBuilder()
    val hits = ArrayList<UnicodeWordHit>(line.words.size)

    fun appendMarker(marker: String) {
        if (marker.isEmpty()) return

        if (output.isNotEmpty()) {
            output.append(' ')
        }

        val start = output.length
        output.append(marker)
        val end = output.length

        output.setSpan(
            RelativeSizeSpan(0.82f),
            start,
            end,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        output.setSpan(
            ForegroundColorSpan(foreground.toArgb()),
            start,
            end,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    line.leadingMarker?.let(::appendMarker)

    val highlightArgb = ayahHighlightColor.copy(alpha = 26f / 255f).toArgb()
    val wordHighlightArgb = wordHighlightColor.copy(alpha = 97f / 255f).toArgb()
    val ayahRanges = LinkedHashMap<Int, IntRange>()
    val activeWordRanges = ArrayList<IntRange>()

    for (ref in line.words) {
        val ayah = index.get(ref.surah, ref.ayah)
            ?: error("Missing Unicode ayah at ${ref.location}")

        val wordIndex = ref.word - 1

        val word = ayah.wordList.getOrNull(wordIndex)
            ?: error("Missing Unicode word at ${ref.location}")

        val sourceRange = ayah.words.tokenRanges.getOrNull(wordIndex)
            ?: error("Missing Unicode word range at ${ref.location}")

        val sourceWord = ayah.text.substring(
            sourceRange.first,
            sourceRange.last + 1
        )

        require(sourceWord == word) {
            "Unicode word/source mismatch at ${ref.location}"
        }

        // A rare QPC split boundary can map to a zero-length companion when
        // the official Unicode CSV writes the same word without that split.
        if (word.isEmpty()) {
            val at = output.length
            hits.add(UnicodeWordHit(at, at, ref))
            continue
        }

        if (output.isNotEmpty()) {
            output.append(' ')
        }

        val start = output.length
        // Append the exact fragment from the official Unicode CSV.
        output.append(word)
        val end = output.length

        hits.add(
            UnicodeWordHit(
                start = start,
                end = end,
                ref = ref
            )
        )

        // Apply original Tajweed offsets to the exact Unicode word.
        if (tajweed) {
            for (span in tajweedRepo.spansFor(ayah)) {
                val overlapStart = maxOf(
                    span.start,
                    sourceRange.first
                )

                val overlapEnd = minOf(
                    span.end,
                    sourceRange.last + 1
                )

                if (overlapStart >= overlapEnd) continue

                val color = readableTajweed(
                    span.rule,
                    pageBackground
                )

                if (color == Color.Unspecified) continue

                output.setSpan(
                    ForegroundColorSpan(color.toArgb()),
                    start + overlapStart - sourceRange.first,
                    start + overlapEnd - sourceRange.first,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }

        val ayahKey = ref.surah * 1000 + ref.ayah

        // Merge words from the same ayah into one range. This includes the
        // spaces between words while ending before the verse-number marker.
        val previous = ayahRanges[ayahKey]
        ayahRanges[ayahKey] = if (previous == null) {
            start until end
        } else {
            previous.first until end
        }

        if (
            ayahKey == playingAyahKey &&
            playingAyahKey > 0 &&
            activeWord0 >= 0 &&
            ref.word - 1 == activeWord0
        ) {
            activeWordRanges.add(start until end)
        }

        ref.markerAfter?.let(::appendMarker)
    }

    ayahRanges.forEach { (ayahKey, range) ->
        val color = if (ayahKey == playingAyahKey && playingAyahKey > 0) {
            highlightArgb
        } else {
            ayahTints[ayahKey]?.takeIf { it != Color.Transparent }?.toArgb()
        }
        if (color != null) {
            output.setSpan(
                BackgroundColorSpan(color),
                range.first,
                range.last + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    activeWordRanges.forEach { range ->
        output.setSpan(
            BackgroundColorSpan(wordHighlightArgb),
            range.first,
            range.last + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    return UnicodeRenderedLine(
        text = output,
        wordHits = hits
    )
}

/**
 * Unicode implementation of the Madinah 15-line page.
 *
 * QPC V4 supplies the page and line geometry.
 * QuranIndex supplies the exact Unicode Quranic words.
 *
 * Every Quran text line uses ONE common font size per page.
 * The widest line determines that size.
 *
 * Individual lines are never horizontally scaled.
 */

private object UnicodeMushafSizingCache {
    @Volatile
    var widestLineAtUnit: Float = 0f
}

@Composable
internal fun UnicodeMushafPage(
    page: Int,
    fontSizeSp: Float,
    index: QuranIndex,
    layout: MushafLayout,
    surahs: Map<Int, SurahEntity>,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    playingAyahKey: Int,
    activeWord0: Int,
    ayahHighlightColor: Color,
    wordHighlightColor: Color,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    onEmptyTap: () -> Unit,
    ayahTints: Map<Int, Color> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val foreground = MaterialTheme.colorScheme.onBackground
    val pageBackground = MaterialTheme.colorScheme.background
    val ornamentFonts = remember(context) { OrnamentFonts(context) }
    val ornamentTypeface = remember(ornamentFonts) { ornamentFonts.typefaceOrNull() }
    val ornamentPalette = mushafOrnamentPalette(MaterialTheme.colorScheme)

    // Official King Fahd Hafs Unicode 3.0 text and matching font.
    // No codepoint or per-character font substitution.
    val typeface = remember(context) {
        UnicodeQuranTypeface.get(context)
    }

    val pageLines = remember(page, index, layout) {
        layout.lines(page, index)
    }

    val renderedLines = remember(
        pageLines,
        index,
        tajweed,
        tajweedRepo,
        pageBackground,
        foreground,
        playingAyahKey,
        activeWord0,
        ayahHighlightColor,
        wordHighlightColor,
        ayahTints
    ) {
        pageLines.map { line ->
            when (line) {
                is MushafLine.Words -> buildUnicodeLine(
                    line = line,
                    index = index,
                    tajweed = tajweed,
                    tajweedRepo = tajweedRepo,
                    pageBackground = pageBackground,
                    foreground = foreground,
                    playingAyahKey = playingAyahKey,
                    ayahHighlightColor = ayahHighlightColor,
                    wordHighlightColor = wordHighlightColor,
                    ayahTints = ayahTints,
                    activeWord0 = activeWord0
                )

                else -> null
            }
        }
    }

    val slotCount = 15

    val isOpeningPage = page <= 2

    MushafPageFrame(palette = ornamentPalette, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            
    ) {
        val heightPx = with(density) {
            maxHeight.toPx()
        }

        val widthPx = with(density) {
            maxWidth.toPx()
        }

        val isLandscape = maxWidth > maxHeight

        // Use the full text-safe width inside the manuscript frame.
        val availableTextWidthPx = widthPx.coerceAtLeast(1f)

        // Use one Unicode font size for the entire Mushaf, not a page-local
        // width fit. This keeps every page visually consistent while the exact
        // QPC V4 line/word assignments remain authoritative.
        val globalWidestLineAtUnit by produceState(
            initialValue = UnicodeMushafSizingCache.widestLineAtUnit,
            key1 = layout,
            key2 = index,
            key3 = typeface
        ) {
            val cachedMetric = UnicodeMushafSizingCache.widestLineAtUnit
            if (cachedMetric > 0f && cachedMetric.isFinite()) {
                value = cachedMetric
            } else {
                val measuredMetric = withContext(Dispatchers.Default) {
                val paint = TextPaint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG or
                        android.graphics.Paint.SUBPIXEL_TEXT_FLAG or
                        android.graphics.Paint.LINEAR_TEXT_FLAG
                ).apply {
                    this.typeface = typeface
                    textSize = 1f
                }

                var widest = 1f
                for (pageNumber in 1..layout.pageCount) {
                    for (pageLine in layout.lines(pageNumber, index)) {
                        if (pageLine !is MushafLine.Words) continue

                        val lineText = StringBuilder()
                        fun appendPart(part: String) {
                            if (part.isEmpty()) return
                            if (lineText.isNotEmpty()) lineText.append(' ')
                            lineText.append(part)
                        }

                        pageLine.leadingMarker?.let(::appendPart)
                        for (ref in pageLine.words) {
                            val ayah = index.get(ref.surah, ref.ayah)
                                ?: error("Missing Unicode ayah at ${ref.location}")
                            val word = ayah.wordList.getOrNull(ref.word - 1)
                                ?: error("Missing Unicode word at ${ref.location}")
                            appendPart(word)
                            ref.markerAfter?.let(::appendPart)
                        }

                        if (lineText.isNotEmpty()) {
                            widest = maxOf(
                                widest,
                                Layout.getDesiredWidth(lineText, paint)
                            )
                        }
                    }
                }
                widest.coerceAtLeast(1f)
                }
                UnicodeMushafSizingCache.widestLineAtUnit = measuredMetric
                value = measuredMetric
            }
        }

        // Never render with a page-local estimate: it produces a visibly
        // oversized first frame, then shrinks when the global metric arrives.
        // Keep the page hidden until the single Mushaf-wide size is known.
        if (globalWidestLineAtUnit <= 0f || !globalWidestLineAtUnit.isFinite()) {
            return@BoxWithConstraints
        }

        val widthFitPx = (
            availableTextWidthPx * 1.16f / globalWidestLineAtUnit
        ).coerceAtLeast(1f)

        // Unicode line metrics at unit size (independent from QPC ink metrics).
        val lineHeightAtUnit = remember(typeface) {
            val paint = TextPaint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or
                    android.graphics.Paint.SUBPIXEL_TEXT_FLAG or
                    android.graphics.Paint.LINEAR_TEXT_FLAG
            ).apply {
                this.typeface = typeface
                textSize = 1f
            }
            val metrics = paint.fontMetrics
            (metrics.descent - metrics.ascent + metrics.leading)
                .coerceAtLeast(1f)
        }

        /*
         * Portrait: fit 15 lines in viewport (unchanged).
         * Landscape (Unicode): readable width-fit size; natural line pitch;
         *            vertical scroll — not crushed into short height/15.
         */
        val portraitSlotPx = heightPx / slotCount.toFloat()
        // In portrait, cap the common page font by both available width and
        // the fixed 15-line vertical grid. This prevents a tall Unicode line
        // box from spilling outside its slot and looking like an extra line.
        val portraitHeightFitPx =
            portraitSlotPx / lineHeightAtUnit * 1.04f
        val pageTextPx = if (isLandscape) {
            widthFitPx.coerceAtLeast(1f)
        } else {
            // Prefer full width; height cap only when it would overflow slots.
            if (widthFitPx <= portraitHeightFitPx) {
                widthFitPx.coerceAtLeast(1f)
            } else {
                // Soft compromise: stay close to width so long lines fill the row.
                (widthFitPx * 0.92f + portraitHeightFitPx * 0.08f).coerceAtLeast(1f)
            }
        }

        val slotPx = if (isLandscape) {
            // Unicode proportional metrics need more vertical air than QPC PUA.
            (pageTextPx * lineHeightAtUnit * 1.28f).coerceAtLeast(pageTextPx * 1.30f)
        } else {
            heightPx / slotCount.toFloat()
        }

        val landscapeScroll = rememberScrollState()
        LaunchedEffect(page, isLandscape) {
            if (isLandscape) landscapeScroll.scrollTo(0)
        }

        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl
        ) {
            Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isLandscape) {
                            Modifier.verticalScroll(landscapeScroll)
                        } else {
                            Modifier.fillMaxSize().clipToBounds()
                        }
                    ),
                verticalArrangement = if (isOpeningPage && !isLandscape) {
                    Arrangement.Center
                } else {
                    Arrangement.Top
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                pageLines.forEachIndexed { lineIndex, line ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                with(density) {
                                    slotPx.toDp()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when (line) {
                            is MushafLine.SurahHeader -> {
                                val name = surahs[line.surah]
                                    ?.nameAr
                                    .orEmpty()
                                    .ifBlank {
                                        "سورة"
                                    }

                                val glyph = ornamentFonts.surahHeaderGlyph(line.surah)
                                SurahBanner(
                                    surahNameAr = name,
                                    headerGlyph = glyph,
                                    ornamentTypeface = ornamentTypeface,
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            if (isOpeningPage) {
                                                0.92f
                                            } else {
                                                1f
                                            }
                                        )
                                        .height(
                                            with(density) {
                                                slotPx.toDp()
                                            }
                                        )
                                )
                            }

                            MushafLine.Basmala -> {
                                val glyphs = ornamentFonts.basmalaGlyphs()
                                if (ornamentTypeface != null && glyphs.isNotEmpty()) {
                                    val paint = remember(ornamentTypeface) {
                                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            this.typeface = ornamentTypeface
                                            textSize = 1f
                                        }
                                    }
                                    val unitWidth = paint.measureText(glyphs)
                                    val fm = paint.fontMetrics
                                    val unitHeight = fm.descent - fm.ascent
                                    val textPx = minOf(
                                        if (unitWidth > 0f) widthPx / unitWidth else pageTextPx,
                                        if (unitHeight > 0f) slotPx * 0.64f / unitHeight else pageTextPx,
                                        pageTextPx * 0.78f
                                    ).coerceAtLeast(1f)
                                    BasmalaOrnament(
                                        palette = ornamentPalette,
                                        modifier = Modifier.fillMaxWidth().height(
                                            with(density) { slotPx.toDp() }
                                        )
                                    ) {
                                        AndroidView(
                                            factory = { ctx -> QpcLineView(ctx) },
                                            update = { view ->
                                                view.bind(
                                                    text = glyphs,
                                                    face = ornamentTypeface,
                                                    textPx = textPx,
                                                    scaleX = 1f,
                                                    color = foreground.toArgb(),
                                                    onTapOffset = null,
                                                    opticalEmphasis = true
                                                )
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                        fontFamily = QuranTextArtificialBoldFont,
                                        fontSize = with(density) { (pageTextPx * 0.78f).toSp() },
                                        color = foreground,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            is MushafLine.Words -> {
                                val rendered = requireNotNull(
                                    renderedLines[lineIndex]
                                ) {
                                    "Missing rendered Unicode line on page $page"
                                }

                                val tapHandler: (Int, Float, Layout) -> Boolean = { offset, x, textLayout ->
                                    // Spaces and empty alignment companions are not word targets.
                                    val hit = rendered.wordHits.firstOrNull { candidate ->
                                        if (
                                            candidate.start >= candidate.end ||
                                            offset !in candidate.start until candidate.end
                                        ) {
                                            false
                                        } else {
                                            val left = minOf(
                                                textLayout.getPrimaryHorizontal(candidate.start),
                                                textLayout.getPrimaryHorizontal(candidate.end)
                                            )
                                            val right = maxOf(
                                                textLayout.getPrimaryHorizontal(candidate.start),
                                                textLayout.getPrimaryHorizontal(candidate.end)
                                            )
                                            x >= left && x <= right
                                        }
                                    }
                                    if (hit != null) {
                                        onWordTap(hit.ref.surah, hit.ref.ayah, hit.ref.word - 1)
                                        true
                                    } else {
                                        false
                                    }
                                }

                                AndroidView(
                                    factory = { ctx ->
                                        QpcLineView(ctx)
                                    },
                                    update = { view ->
                                        view.bind(
                                            text = rendered.text,
                                            face = typeface,
                                            textPx = pageTextPx,
                                            scaleX = 1f,
                                            color = foreground.toArgb(),
                                            onTapOffset = tapHandler,
                                            onEmptyTap = onEmptyTap,
                                            includeFontPad = false,
                                            opticalEmphasis = true
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight()
                                        .clipToBounds()
                                )
                            }
                        }
                    }
                }
            }
            if (isLandscape && landscapeScroll.maxValue > 0) {
                // The thumb is drawn inside a track inset by 6 dp at
                // both ends. Calculate its size and travel against that
                // actual drawable track, not the full viewport height.
                val trackH = with(density) {
                    (heightPx.toDp() - 12.dp).coerceAtLeast(0.dp)
                }
                val thumbRatio = (
                    heightPx / (heightPx + landscapeScroll.maxValue)
                ).coerceIn(0.12f, 1f)
                val thumbH = trackH * thumbRatio
                val travel = (trackH - thumbH).coerceAtLeast(0.dp)
                val thumbOffset = if (landscapeScroll.maxValue > 0) {
                    travel * (landscapeScroll.value.toFloat() / landscapeScroll.maxValue)
                } else {
                    0.dp
                }
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(4.dp)
                        .padding(vertical = 6.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                                RoundedCornerShape(2.dp)
                            )
                    )
                    Box(
                        Modifier
                            .offset(y = thumbOffset)
                            .fillMaxWidth()
                            .height(thumbH)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
            } // Box landscape host
        }
    }
    }
}
