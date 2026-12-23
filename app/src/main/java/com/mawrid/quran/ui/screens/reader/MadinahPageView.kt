
package com.mawrid.quran.ui.screens.reader

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.style.ReplacementSpan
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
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
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.ui.components.SurahBanner
import com.mawrid.quran.ui.components.num
import kotlin.math.ceil

/**
 * Draws ayah numbers independently of the QPC color-font palette.
 *
 * This prevents the printed ayah markers from becoming black or
 * otherwise invisible when the user selects a dark theme or disables
 * Tajweed colors.
 */
private class AyahNumberMarkerSpan(
    private val label: String,
    private val markerColor: Int
) : ReplacementSpan() {

    private fun markerWidth(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int
    ): Float {
        val originalWidth = paint.measureText(text, start, end)
        return maxOf(originalWidth, paint.textSize * 0.82f)
    }

    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        fm?.set(paint.fontMetricsInt)

        return ceil(
            markerWidth(paint, text, start, end)
        ).toInt()
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Float,
        bottom: Int,
        paint: Paint
    ) {
        val width = markerWidth(paint, text, start, end)
        val centerX = x + width / 2f
        val centerY = (top + bottom) / 2f

        val strokeWidth = (paint.textSize * 0.045f)
            .coerceAtLeast(1f)

        val radius = (
            minOf(width, paint.textSize * 0.88f) / 2f -
                strokeWidth
            ).coerceAtLeast(strokeWidth)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = markerColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        }

        canvas.drawCircle(
            centerX,
            centerY,
            radius,
            circlePaint
        )

        val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = markerColor
            style = Paint.Style.FILL
            typeface = Typeface.create(
                Typeface.DEFAULT,
                Typeface.NORMAL
            )
            textSize = minOf(
                paint.textSize * 0.34f,
                width / (label.length.coerceAtLeast(1) * 0.72f)
            )
            textAlign = Paint.Align.CENTER
        }

        val metrics = digitPaint.fontMetrics
        val digitBaseline = centerY -
            (metrics.ascent + metrics.descent) / 2f

        canvas.drawText(
            label,
            centerX,
            digitBaseline,
            digitPaint
        )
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
    activeColor: Color,
    ayahTints: Map<Int, Color>,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    loading: Boolean,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ornamentTf by remember {
        mutableStateOf<Typeface?>(ornamentFonts.typefaceOrNull())
    }

    LaunchedEffect(Unit) {
        ornamentTf = ornamentFonts.ensure()
    }

    val validPack = pack?.takeIf {
        it.page == page && isCompleteQpcPage(it)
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
                    activeColor = activeColor,
                    onWordTap = onWordTap,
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
                        text = "Unable to load this Quran page.",
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    OutlinedButton(onClick = onRetry) {
                        Text("Retry")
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
                        text = "Loading Quran page…",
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
                    text = "Quran page data is invalid.",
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
    activeColor: Color,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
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

    val highlightArgb = android.graphics.Color.argb(
        45,
        (activeColor.red * 255).toInt().coerceIn(0, 255),
        (activeColor.green * 255).toInt().coerceIn(0, 255),
        (activeColor.blue * 255).toInt().coerceIn(0, 255)
    )

    val wordArgb = android.graphics.Color.argb(
        140,
        (activeColor.red * 255).toInt().coerceIn(0, 255),
        (activeColor.green * 255).toInt().coerceIn(0, 255),
        (activeColor.blue * 255).toInt().coerceIn(0, 255)
    )

    val lineCount = pack.lines.size.coerceIn(1, 15)
    val slotCount = if (pack.page <= 2) lineCount else 15
    val isOpening = pack.page <= 2

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 3.dp)
    ) {
        val hPx = with(density) { maxHeight.toPx() }
        val wPx = with(density) { maxWidth.toPx() }

        val slotPx = hPx / slotCount.toFloat()

        val availableTextWidthPx =
            (wPx - with(density) { 8.dp.toPx() }).coerceAtLeast(1f)

        val unitPaint = android.graphics.Paint(
            android.graphics.Paint.ANTI_ALIAS_FLAG
        ).apply {
            typeface = pack.typeface
            textSize = 1f
        }

        val unitHeight = (
            unitPaint.fontMetrics.descent -
                unitPaint.fontMetrics.ascent
            ).coerceAtLeast(0.001f)

        val widest = pack.lines
            .filter { it.type == "text" && it.lineText.isNotEmpty() }
            .maxOfOrNull {
                unitPaint.measureText(it.lineText)
            }?.coerceAtLeast(0.001f) ?: 1f

        val widthLimit = availableTextWidthPx / widest
        val heightLimit = slotPx * 0.92f / unitHeight

        val fittedTextPx = minOf(
            widthLimit,
            heightLimit
        ).coerceAtLeast(1f)

        val pageTextPx = if (pack.colored) {
            (availableTextWidthPx * 0.985f / widest).coerceAtLeast(1f)
        } else {
            fittedTextPx
        }

        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = if (isOpening) {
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
                                            slotPx * 0.78f /
                                                unitBasmalaHeight
                                        } else {
                                            pageTextPx
                                        }

                                    val basmalaTextPx = minOf(
                                        basmalaWidthLimit,
                                        basmalaHeightLimit,
                                        pageTextPx * 0.78f
                                    ).coerceAtLeast(1f)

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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .wrapContentHeight(unbounded = true)
                                    )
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
                                val spanned = android.text.SpannableString(
                                    line.lineText
                                )

                                val ranges = ArrayList<IntRange>(
                                    line.words.size
                                )

                                var pos = 0

                                for (word in line.words) {
                                    val end = (
                                        pos + word.glyph.length
                                    ).coerceAtMost(spanned.length)

                                    ranges.add(pos until end)

                                    if (word.isMarker && pos < end) {
                                        spanned.setSpan(
                                            AyahNumberMarkerSpan(
												label = if (language.equals("English", ignoreCase = true) ||
												            language.equals("en", ignoreCase = true)) {
												    word.ayah.toString()
												} else {
												    num(word.ayah)
												},
                                                markerColor = foregroundArgb
                                            ),
                                            pos,
                                            end,
                                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                        )
                                    }

                                    if (
                                        !word.isMarker &&
                                        pos < end &&
                                        word.surah * 1000 + word.ayah ==
                                            playingAyahKey
                                    ) {
                                        spanned.setSpan(
                                            android.text.style.BackgroundColorSpan(
                                                if (
                                                    activeWord0 ==
                                                    word.word - 1
                                                ) {
                                                    wordArgb
                                                } else {
                                                    highlightArgb
                                                }
                                            ),
                                            pos,
                                            end,
                                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                        )
                                    }

                                    pos = end + 1
                                }

                                val onTap: (Int) -> Unit = { offset ->
                                    val words = line.words.filterNot {
                                        it.isMarker
                                    }

                                    if (words.isNotEmpty()) {
                                        val hit = ranges.indexOfFirst {
                                            offset >= it.first &&
                                                offset <= it.last + 1
                                        }

                                        val chosen = line.words
                                            .getOrNull(hit)
                                            ?.takeUnless { it.isMarker }
                                            ?: words.first()

                                        onWordTap(
                                            chosen.surah,
                                            chosen.ayah,
                                            chosen.word - 1
                                        )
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
                                            onTapOffset = onTap
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(unbounded = true)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
