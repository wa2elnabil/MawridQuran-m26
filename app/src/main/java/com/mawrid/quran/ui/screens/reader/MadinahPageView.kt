
package com.mawrid.quran.ui.screens.reader

import android.graphics.Typeface
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.PagePack
import com.mawrid.quran.data.mushaf.QpcFontPalette
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.ui.components.SurahBanner
import com.mawrid.quran.ui.theme.mushafOrnamentPalette
import com.mawrid.quran.ui.components.MushafPageFrame
import com.mawrid.quran.ui.components.BasmalaOrnament
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Uses the marker-specific typeface for ayah medallions while leaving
 * the surrounding Quran words in the selected monochrome/Tajweed font.
 */
private class AyahMarkerTypefaceSpan(
    private val markerTypeface: Typeface
) : MetricAffectingSpan() {

    override fun updateMeasureState(textPaint: TextPaint) {
        textPaint.typeface = markerTypeface
    }

    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.typeface = markerTypeface
    }
}

/**
 * Reject incomplete QPC pages before rendering.
 */
internal fun isCompleteQpcPage(pack: PagePack): Boolean {
    if (pack.page !in 1..604) return false
    if (pack.lines.isEmpty() || pack.lines.size > 15) return false

    var textLineCount = 0
    val displayedWords = HashSet<String>()

    for (line in pack.lines) {
        when (line.type) {
            "text" -> {
                textLineCount++

                if (line.lineText.isBlank() || line.words.isEmpty()) {
                    return false
                }

                if (
                    line.words.any {
                        it.glyph.isBlank() ||
                            it.glyph.any { c ->
                                c.isWhitespace() || c.isISOControl()
                            } ||
                            it.surah !in 1..114 ||
                            it.ayah <= 0 ||
                            it.word <= 0 ||
                            it.location != "${it.surah}:${it.ayah}:${it.word}"
                    }
                ) {
                    return false
                }

                if (
                    line.words.joinToString(" ") { it.glyph } !=
                    line.lineText
                ) {
                    return false
                }

                for (word in line.words) {
                    if (!displayedWords.add(word.location)) {
                        return false
                    }

                    if (pack.glyphs[word.location] != word.glyph) {
                        return false
                    }
                }
            }

            "basmala", "surah-header" -> Unit

            else -> return false
        }
    }

    return textLineCount > 0
}

@Composable
fun MadinahPageView(
    page: Int,
    index: QuranIndex,
    layout: MushafLayout,
    surahs: Map<Int, SurahEntity>,
    language: String,
    pack: PagePack?,
    ornamentFonts: OrnamentFonts,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    playingAyahKey: Int,
    activeWord0: Int,
    ayahHighlightColor: Color,
    wordHighlightColor: Color,
    ayahTints: Map<Int, Color>,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    onEmptyTap: () -> Unit,
    loading: Boolean,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    globalWidestLineAtUnit: Float? = null
) {
    val isArabic = language == "ar"

    var ornamentTf by remember {
        mutableStateOf<Typeface?>(ornamentFonts.typefaceOrNull())
    }

    LaunchedEffect(Unit) {
        ornamentTf = ornamentFonts.ensure()
    }

    // A page pack is immutable after loading. Its structural integrity
    // must not be re-scanned on every word-highlight/player recomposition.
    val validPack = remember(page, pack) {
        pack?.takeIf { it.page == page && isCompleteQpcPage(it) }
    }

    when {
        validPack != null -> {
            key(validPack.page, validPack.colored) {
                GlyphPage(
                    pack = validPack,
                    ornamentTf = ornamentTf,
                    ornamentFonts = ornamentFonts,
                    surahs = surahs,
                    language = language,
                    playingAyahKey = playingAyahKey,
                    activeWord0 = activeWord0,
                    ayahHighlightColor = ayahHighlightColor,
                    wordHighlightColor = wordHighlightColor,
                    onWordTap = onWordTap,
                    onEmptyTap = onEmptyTap,
                    globalWidestLineAtUnit = globalWidestLineAtUnit,
                    modifier = modifier
                )
            }
        }

        loadFailed -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isArabic) {
                            "تعذّر تحميل صفحة القرآن."
                        } else {
                            "Unable to load this Quran page."
                        },
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    OutlinedButton(onClick = onRetry) {
                        Text(
                            if (isArabic) {
                                "إعادة المحاولة"
                            } else {
                                "Retry"
                            }
                        )
                    }
                }
            }
        }

        loading || pack == null -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()

                    Text(
                        text = if (isArabic) {
                            "جارٍ تحميل صفحة القرآن…"
                        } else {
                            "Loading Quran page…"
                        },
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        else -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isArabic) {
                        "بيانات صفحة القرآن غير صالحة."
                    } else {
                        "Quran page data is invalid."
                    },
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun GlyphPage(
    pack: PagePack,
    ornamentTf: Typeface?,
    ornamentFonts: OrnamentFonts,
    surahs: Map<Int, SurahEntity>,
    language: String,
    playingAyahKey: Int,
    activeWord0: Int,
    ayahHighlightColor: Color,
    wordHighlightColor: Color,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    onEmptyTap: () -> Unit,
    globalWidestLineAtUnit: Float?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground

    val foregroundArgb = android.graphics.Color.argb(
        255,
        (onBg.red * 255).toInt().coerceIn(0, 255),
        (onBg.green * 255).toInt().coerceIn(0, 255),
        (onBg.blue * 255).toInt().coerceIn(0, 255)
    )

    // Build a marker-specific font off the UI thread.
    // It preserves the marker's original decorative colours,
    // retints dark neutral layers for the active theme, and
    // forces all marker layers to full opacity.
    var markerTypeface by remember(
        pack.page,
        pack.fontFile,
        foregroundArgb
    ) {
        mutableStateOf<Typeface?>(null)
    }

    LaunchedEffect(pack.page, pack.fontFile, foregroundArgb) {
        markerTypeface = withContext(Dispatchers.IO) {
            pack.fontFile?.let { fontFile ->
                QpcFontPalette.markerTypeface(
                    page = pack.page,
                    fontFile = fontFile,
                    foregroundArgb = foregroundArgb
                )
            } ?: pack.typeface
        }
    }

    // Continuous ayah wash is faint; the active word uses a darker wash on top.
    // Markers stay unhighlighted.
    fun colorWithAlpha(color: Color, alpha: Int): Int =
        android.graphics.Color.argb(
            alpha,
            (color.red * 255).toInt().coerceIn(0, 255),
            (color.green * 255).toInt().coerceIn(0, 255),
            (color.blue * 255).toInt().coerceIn(0, 255)
        )

    val highlightArgb = colorWithAlpha(ayahHighlightColor, 26) // 10% ayah wash
    val wordHighlightArgb = colorWithAlpha(wordHighlightColor, 97) // 38% word wash

    val slotCount = 15
    val isOpening = pack.page <= 2

    val ornamentPalette = mushafOrnamentPalette(MaterialTheme.colorScheme)

    MushafPageFrame(
        palette = ornamentPalette,
        modifier = modifier.fillMaxSize()
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            
    ) {
        val hPx = with(density) { maxHeight.toPx() }
        val wPx = with(density) { maxWidth.toPx() }
        val isLandscape = maxWidth > maxHeight

        // Keep text width budget; frame sits in outer padding only.
        val availableTextWidthPx =
            (wPx - with(density) { 2.dp.toPx() }).coerceAtLeast(1f)

        // Text-width measurement depends on the loaded page font/data, not
        // playback position. Cache it so 80 ms word-sync updates stay cheap.
        val widest = remember(pack) {
            val unitPaint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG
            ).apply {
                typeface = pack.typeface
                textSize = 1f
            }

            pack.lines
                .asSequence()
                .filter { it.type == "text" && it.lineText.isNotEmpty() }
                .maxOfOrNull { unitPaint.measureText(it.lineText) }
                ?.coerceAtLeast(0.001f) ?: 1f
        }

        // Use the QPC font's actual line metrics for landscape pitch.
        // Individual word ink bounds can be much taller than a printed line
        // (especially with stacked tashkeel), so using their maximum creates
        // excessive blank space between otherwise normally-spaced lines.
        val qpcLineHeightAtUnit = remember(pack) {
            val metricsPaint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG
            ).apply {
                typeface = pack.typeface
                textSize = 1f
            }
            val metrics = metricsPaint.fontMetrics
            (metrics.descent - metrics.ascent + metrics.leading)
                .coerceAtLeast(1f)
        }

        // Width-led size (same idea as portrait).
        // A single global scale prevents page-to-page font-size jumps.
        // The fallback is used only while the all-page measurement loads.
        val scaleWidth = globalWidestLineAtUnit
            ?.takeIf { it > 0f && it.isFinite() }
            ?: widest
        val widthLimitedTextPx =
            availableTextWidthPx * 0.985f / scaleWidth

        /*
         * Portrait: fit all 15 lines in the viewport (existing behaviour — do not change).
         * Landscape (QPC): use readable width-fit size; do NOT crush to viewport/15.
         *            Page becomes taller than the screen → vertical scroll + scrollbar.
         */
        val pageTextPx = if (isLandscape) {
            widthLimitedTextPx.coerceAtLeast(1f)
        } else {
            widthLimitedTextPx.coerceAtLeast(1f)
        }

        val slotPx = if (isLandscape) {
            // Match the font's natural line box with only a small interline gap.
            (pageTextPx * qpcLineHeightAtUnit * 1.02f)
                .coerceAtLeast(pageTextPx)
        } else {
            hPx / slotCount.toFloat()
        }

        val landscapeScroll = rememberScrollState()
        LaunchedEffect(pack.page, isLandscape) {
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
                            Modifier.fillMaxSize()
                        }
                    ),
                verticalArrangement = if (isOpening && !isLandscape) {
                    Arrangement.Center
                } else {
                    Arrangement.Top
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                pack.lines.forEach { line ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { slotPx.toDp() }),
                        contentAlignment = Alignment.Center
                    ) {
                        when (line.type) {
                            "surah-header" -> {
                                val name = surahs[line.surahId]?.nameAr
                                    .orEmpty()
                                    .ifBlank { line.lineText }
                                    .ifBlank { "سورة" }

                                val glyph = if (line.surahId in 1..114) {
                                    ornamentFonts.surahHeaderGlyph(line.surahId)
                                } else {
                                    ""
                                }

                                SurahBanner(
                                    surahNameAr = name,
                                    headerGlyph = glyph,
                                    ornamentTypeface = ornamentTf,
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            if (isOpening) 0.92f else 1f
                                        )
                                        .height(
                                            with(density) {
                                                (slotPx * 0.88f).toDp()
                                            }
                                        )
                                )
                            }

                            "basmala" -> {
                                val qbsmlBas = ornamentFonts.basmalaGlyphs()

                                val pageBas = line.lineText.ifBlank {
                                    pack.basmala.firstOrNull().orEmpty()
                                }

                                val useQbsml =
                                    ornamentTf != null &&
                                        qbsmlBas.isNotEmpty()

                                val usePage =
                                    !useQbsml && pageBas.isNotEmpty()

                                if (useQbsml || usePage) {
                                    val basmalaTypeface = if (useQbsml) {
                                        ornamentTf
                                    } else {
                                        pack.typeface
                                    }

                                    val basmalaText =
                                        if (useQbsml) qbsmlBas else pageBas

                                    val paint = android.graphics.Paint(
                                        android.graphics.Paint.ANTI_ALIAS_FLAG
                                    ).apply {
                                        typeface = basmalaTypeface
                                        textSize = 1f
                                    }

                                    val unitWidth =
                                        paint.measureText(basmalaText)

                                    val metrics = paint.fontMetrics
                                    val unitBasmalaHeight =
                                        metrics.descent - metrics.ascent

                                    val basmalaWidthLimit =
                                        if (unitWidth > 0f) {
                                            availableTextWidthPx / unitWidth
                                        } else {
                                            pageTextPx
                                        }

                                    val basmalaHeightLimit =
                                        if (unitBasmalaHeight > 0f) {
                                            slotPx * 0.64f /
                                                unitBasmalaHeight
                                        } else {
                                            pageTextPx
                                        }

                                    val basmalaTextPx = minOf(
                                        basmalaWidthLimit,
                                        basmalaHeightLimit,
                                        pageTextPx * 0.78f
                                    ).coerceAtLeast(1f)

                                    BasmalaOrnament(
                                        palette = ornamentPalette,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(
                                                with(density) {
                                                    slotPx.toDp()
                                                }
                                            )
                                    ) {
                                        AndroidView(
                                            factory = { ctx -> QpcLineView(ctx) },
                                            update = { view ->
                                                view.bind(
                                                    text = basmalaText,
                                                    face = basmalaTypeface,
                                                    textPx = basmalaTextPx,
                                                    scaleX = 1f,
                                                    color = foregroundArgb,
                                                    onTapOffset = null
                                                )
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                        fontSize = with(density) {
                                            (pageTextPx * 0.78f).toSp()
                                        },
                                        color = onBg,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            "text" -> {
                                // [start, end) of each word; lineText has one space between words.
                                // The glyph string and marker spans are static while
                                // playback advances. Cache them; only the lightweight
                                // highlight ranges below change with the current word.
                                val (spanned, ranges) = remember(line, markerTypeface) {
                                    val text = android.text.SpannableString(line.lineText)
                                    val wordRanges = ArrayList<IntRange>(line.words.size)
                                    var textPosition = 0

                                    for (word in line.words) {
                                        val end = (
                                            textPosition + word.glyph.length
                                        ).coerceAtMost(text.length)
                                        wordRanges.add(textPosition until end)

                                        if (word.isMarker && textPosition < end) {
                                            markerTypeface?.let { markerFace ->
                                                text.setSpan(
                                                    AyahMarkerTypefaceSpan(markerFace),
                                                    textPosition,
                                                    end,
                                                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                                )
                                            }
                                        }
                                        textPosition = end + 1
                                    }
                                    text to wordRanges
                                }

                                var ayahHighlightStart = -1
                                var ayahHighlightEnd = -1
                                var wordHighlightStart = -1
                                var wordHighlightEnd = -1
                                var textPosition = 0

                                for (word in line.words) {
                                    val end = (
                                        textPosition + word.glyph.length
                                    ).coerceAtMost(spanned.length)

                                    if (
                                        !word.isMarker &&
                                        textPosition < end &&
                                        playingAyahKey > 0 &&
                                        word.surah * 1000 + word.ayah == playingAyahKey
                                    ) {
                                        if (ayahHighlightStart < 0) {
                                            ayahHighlightStart = textPosition
                                        }
                                        ayahHighlightEnd = end
                                        if (activeWord0 >= 0 && word.word - 1 == activeWord0) {
                                            wordHighlightStart = textPosition
                                            wordHighlightEnd = end
                                        }
                                    }
                                    textPosition = end + 1
                                }

                                val onTap: (Int, Float, android.text.Layout) -> Boolean = { offset, x, textLayout ->
                                    // Only taps inside the actual word glyph range select it.
                                    val chosenIndex = line.words.indices.firstOrNull { index ->
                                        val word = line.words[index]
                                        val range = ranges.getOrNull(index)
                                        if (
                                            word.isMarker ||
                                            range == null ||
                                            range.first >= range.last + 1 ||
                                            offset !in range.first..range.last
                                        ) {
                                            false
                                        } else {
                                            val left = minOf(
                                                textLayout.getPrimaryHorizontal(range.first),
                                                textLayout.getPrimaryHorizontal(range.last + 1)
                                            )
                                            val right = maxOf(
                                                textLayout.getPrimaryHorizontal(range.first),
                                                textLayout.getPrimaryHorizontal(range.last + 1)
                                            )
                                            x >= left && x <= right
                                        }
                                    }
                                    val chosen = chosenIndex?.let(line.words::get)
                                    if (chosen != null) {
                                        onWordTap(chosen.surah, chosen.ayah, chosen.word - 1)
                                        true
                                    } else {
                                        false
                                    }
                                }

                                AndroidView(
                                    factory = { ctx -> QpcLineView(ctx) },
                                    update = { view ->
                                        view.bind(
                                            text = spanned,
                                            face = pack.typeface,
                                            textPx = pageTextPx,
                                            scaleX = 1f,
                                            color = foregroundArgb,
                                            onTapOffset = onTap,
                                            onEmptyTap = onEmptyTap,
                                            highlightStart = ayahHighlightStart,
                                            highlightEnd = ayahHighlightEnd,
                                            highlightColor = if (
                                                ayahHighlightStart >= 0 &&
                                                    ayahHighlightEnd > ayahHighlightStart
                                            ) highlightArgb else 0,
                                            wordHighlightStart = wordHighlightStart,
                                            wordHighlightEnd = wordHighlightEnd,
                                            wordHighlightColor = if (
                                                wordHighlightStart >= 0 &&
                                                    wordHighlightEnd > wordHighlightStart
                                            ) wordHighlightArgb else 0
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(unbounded = true)
                                        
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
                    (hPx.toDp() - 12.dp).coerceAtLeast(0.dp)
                }
                val thumbRatio = (
                    hPx / (hPx + landscapeScroll.maxValue)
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
                        .padding(vertical = 6.dp, horizontal = 0.dp)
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
            } // Box (landscape scroll host)
        }
    }
    }
}
