
package com.mawrid.quran.ui.screens.reader

import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.MushafLine
import com.mawrid.quran.data.mushaf.WordRef
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.data.tajweed.readableTajweed
import com.mawrid.quran.ui.components.QuranTextFont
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

/**
 * Builds a line using the exact canonical Unicode words referenced
 * by QPC V4 layout metadata.
 *
 * No Arabic text is reconstructed, normalized, simplified or rewritten.
 */
private fun buildUnicodeLine(
    line: MushafLine.Words,
    index: QuranIndex,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    pageBackground: Color,
    foreground: Color,
    playingAyahKey: Int,
    activeColor: Color,
    ayahTints: Map<Int, Color>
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

    val highlightArgb = activeColor.copy(
        alpha = 32f / 255f
    ).toArgb()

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

        if (output.isNotEmpty()) {
            output.append(' ')
        }

        val start = output.length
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

        // Playback highlighting takes priority over ayah tint.
        if (ayahKey == playingAyahKey && playingAyahKey > 0) {
            output.setSpan(
                BackgroundColorSpan(highlightArgb),
                start,
                end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        } else {
            ayahTints[ayahKey]?.let { tint ->
                if (tint != Color.Transparent) {
                    output.setSpan(
                        BackgroundColorSpan(tint.toArgb()),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }

        ref.markerAfter?.let(::appendMarker)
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
@Composable
internal fun UnicodeMushafPage(
    page: Int,
    index: QuranIndex,
    layout: MushafLayout,
    surahs: Map<Int, SurahEntity>,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    playingAyahKey: Int,
    activeColor: Color,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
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

    val typeface = remember(context) {
        Typeface.createFromAsset(
            context.assets,
            "fonts/kfgqpc_uthmani.ttf"
        )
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
        activeColor,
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
                    activeColor = activeColor,
                    ayahTints = ayahTints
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
            .padding(vertical = 3.dp)
    ) {
        val heightPx = with(density) {
            maxHeight.toPx()
        }

        val widthPx = with(density) {
            maxWidth.toPx()
        }

        val slotPx = heightPx / slotCount.toFloat()

        // Account for the horizontal padding around each AndroidView.
        val availableTextWidthPx = (
            widthPx - with(density) {
                8.dp.toPx()
            }
        ).coerceAtLeast(1f)

        /*
         * Measure all complete shaped Unicode lines using the same
         * Typeface and text measurement engine used by QpcLineView.
         *
         * Spannable metric spans, including the smaller verse markers,
         * are included in the width calculation.
         */
        val measurePaint = remember(typeface) {
            TextPaint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or
                    android.graphics.Paint.SUBPIXEL_TEXT_FLAG or
                    android.graphics.Paint.LINEAR_TEXT_FLAG
            ).apply {
                this.typeface = typeface
                textSize = 1f
            }
        }

        val widestLine = renderedLines
            .filterNotNull()
            .maxOfOrNull { line ->
                ceil(
                    Layout.getDesiredWidth(
                        line.text,
                        measurePaint
                    )
                ).toFloat() + 2f
            }
            ?.coerceAtLeast(1f)
            ?: 1f

        /*
         * One common font size for every Quran text line.
         *
         * No per-line scaling.
         * No per-line font-size adjustment.
         */
        val pageTextPx = (
            availableTextWidthPx * 0.985f / widestLine
        ).coerceAtLeast(1f)

        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                verticalArrangement = if (isOpeningPage) {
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
                            )
                            .clipToBounds(),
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
                                                (slotPx * 0.88f).toDp()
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
                                        if (unitHeight > 0f) slotPx * 0.76f / unitHeight else pageTextPx,
                                        pageTextPx * 0.78f
                                    ).coerceAtLeast(1f)
                                    BasmalaOrnament(
                                        palette = ornamentPalette,
                                        modifier = Modifier.fillMaxWidth().height(
                                            with(density) { (slotPx * 0.88f).toDp() }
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
                                                    onTapOffset = null
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                        fontFamily = QuranTextFont,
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

                                val tapHandler: (Int) -> Unit = { offset ->
                                    if (rendered.wordHits.isNotEmpty()) {
                                        val hit = rendered.wordHits.firstOrNull {
                                            offset >= it.start &&
                                                offset < it.end
                                        } ?: rendered.wordHits.minByOrNull {
                                            when {
                                                offset < it.start ->
                                                    it.start - offset

                                                offset >= it.end ->
                                                    offset - it.end + 1

                                                else -> 0
                                            }
                                        }

                                        hit?.let {
                                            onWordTap(
                                                it.ref.surah,
                                                it.ref.ayah,
                                                it.ref.word - 1
                                            )
                                        }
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
                                            onTapOffset = tapHandler
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(
                                            unbounded = true
                                        )
                                        .padding(horizontal = 4.dp)
                                        .clipToBounds()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
