package com.mawrid.quran.ui.screens.reader

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.GlyphWord
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.MushafLine
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.mushaf.PagePack
import com.mawrid.quran.data.mushaf.WordRef
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.SurahBanner
import com.mawrid.quran.ui.components.buildWordText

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
    modifier: Modifier = Modifier
) {
    var ornamentTf by remember {
        mutableStateOf<Typeface?>(ornamentFonts.typefaceOrNull())
    }

    LaunchedEffect(Unit) {
        ornamentTf = ornamentFonts.ensure()
    }

    if (pack != null && pack.page == page && isCompleteQpcPage(pack)) {
        key(pack.page, pack.colored) {
            GlyphPage(
                pack = pack,
                ornamentTf = ornamentTf,
                ornamentFonts = ornamentFonts,
                surahs = surahs,
                playingAyahKey = playingAyahKey,
                activeWord0 = activeWord0,
                activeColor = activeColor,
                onWordTap = onWordTap,
                modifier = modifier
            )
        }
    } else {
        UnicodeFallbackPage(
            page = page,
            index = index,
            layout = layout,
            surahs = surahs,
            language = language,
            tajweed = tajweed,
            tajweedRepo = tajweedRepo,
            playingAyahKey = playingAyahKey,
            activeWord0 = activeWord0,
            activeColor = activeColor,
            ayahTints = ayahTints,
            onWordTap = onWordTap,
            modifier = modifier
        )
    }
}

@Composable
private fun GlyphPage(
    pack: PagePack,
    ornamentTf: Typeface?,
    ornamentFonts: OrnamentFonts,
    surahs: Map<Int, SurahEntity>,
    playingAyahKey: Int,
    activeWord0: Int,
    activeColor: Color,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground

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
                                        factory = { ctx ->
                                            TextView(ctx).apply {
                                                textDirection =
                                                    TextView.TEXT_DIRECTION_RTL
                                                textAlignment =
                                                    TextView.TEXT_ALIGNMENT_CENTER
                                                gravity = Gravity.CENTER
                                                includeFontPadding = false
                                                maxLines = 1
                                                isSingleLine = true
                                                setPadding(0, 0, 0, 0)
                                            }
                                        },
                                        update = { tv ->
                                            tv.typeface = basmalaTypeface
                                            tv.text = basmalaText
                                            tv.setTextSize(
                                                TypedValue.COMPLEX_UNIT_PX,
                                                basmalaTextPx
                                            )
                                            tv.gravity = Gravity.CENTER
                                            tv.textAlignment =
                                                TextView.TEXT_ALIGNMENT_CENTER
                                            tv.includeFontPadding = false
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Text(
                                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                        fontFamily = QuranTextFont,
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
                                AndroidView(
                                    factory = { ctx ->
                                        TextView(ctx).apply {
                                            textDirection =
                                                TextView.TEXT_DIRECTION_RTL
                                            textAlignment =
                                                TextView.TEXT_ALIGNMENT_CENTER
                                            gravity = Gravity.CENTER
                                            includeFontPadding = false
                                            maxLines = 1
                                            isSingleLine = true
                                            ellipsize = null
                                            setPadding(0, 0, 0, 0)
                                        }
                                    },
                                    update = { tv ->
                                        tv.typeface = pack.typeface

                                        tv.gravity = Gravity.CENTER
                                        tv.textAlignment =
                                            TextView.TEXT_ALIGNMENT_CENTER

                                        tv.layoutParams =
                                            android.widget.FrameLayout.LayoutParams(
                                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                            )

                                        tv.setTextSize(
                                            TypedValue.COMPLEX_UNIT_PX,
                                            pageTextPx
                                        )

                                        tv.setLineSpacing(0f, 1f)
                                        tv.includeFontPadding = false

                                        val foregroundArgb =
                                            android.graphics.Color.argb(
                                                255,
                                                (onBg.red * 255)
                                                    .toInt()
                                                    .coerceIn(0, 255),
                                                (onBg.green * 255)
                                                    .toInt()
                                                    .coerceIn(0, 255),
                                                (onBg.blue * 255)
                                                    .toInt()
                                                    .coerceIn(0, 255)
                                            )

                                        if (!pack.colored) {
                                            tv.setTextColor(foregroundArgb)
                                            tv.setLayerType(
                                                android.view.View.LAYER_TYPE_SOFTWARE,
                                                null
                                            )
                                            tv.paint.colorFilter =
                                                android.graphics.PorterDuffColorFilter(
                                                    foregroundArgb,
                                                    android.graphics.PorterDuff.Mode.SRC_IN
                                                )
                                        } else {
                                            tv.paint.colorFilter = null
                                            tv.setLayerType(
                                                android.view.View.LAYER_TYPE_HARDWARE,
                                                null
                                            )
                                        }

                                        val spanned =
                                            android.text.SpannableString(
                                                line.lineText
                                            )

                                        // The line text is words joined by one
                                        // space. Include that separator in every
                                        // following word's start offset.
                                        var pos = 0

                                        line.words.forEachIndexed { wordIndex, word ->
                                            val end = (
                                                pos + word.glyph.length
                                            ).coerceAtMost(spanned.length)

                                            if (
                                                !word.isMarker &&
                                                pos < end &&
                                                word.surah * 1000 + word.ayah ==                                                playingAyahKey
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

                                            pos = end

                                            if (wordIndex < line.words.lastIndex) {
                                                pos = (pos + 1).coerceAtMost(
                                                    spanned.length
                                                )
                                            }
                                        }

                                        tv.text = spanned

                                        tv.setOnTouchListener { v, event ->
                                            if (
                                                event.action ==
                                                android.view.MotionEvent.ACTION_UP
                                            ) {
                                                val textView = v as TextView
                                                val textLayout = textView.layout

                                                val words =
                                                    line.words.filterNot {
                                                        it.isMarker
                                                    }

                                                if (
                                                    textLayout != null &&
                                                    words.isNotEmpty() &&
                                                    spanned.isNotEmpty()
                                                ) {
                                                    val offset =
                                                        textLayout.getOffsetForHorizontal(
                                                            0,
                                                            event.x
                                                        ).coerceIn(
                                                            0,
                                                            spanned.length
                                                        )

                                                    var cursor = 0
                                                    var selected: GlyphWord? = null

                                                    for ((wordIndex, word) in
                                                        line.words.withIndex()
                                                    ) {
                                                        val glyphEnd = (
                                                            cursor + word.glyph.length
                                                        ).coerceAtMost(
                                                            spanned.length
                                                        )

                                                        if (
                                                            offset in
                                                            cursor until glyphEnd
                                                        ) {
                                                            selected = word
                                                            break
                                                        }

                                                        cursor = glyphEnd

                                                        if (
                                                            wordIndex <
                                                            line.words.lastIndex
                                                        ) {
                                                            cursor = (
                                                                cursor + 1
                                                            ).coerceAtMost(
                                                                spanned.length
                                                            )
                                                        }
                                                    }

                                                    val chosen =
                                                        selected?.takeUnless {
                                                            it.isMarker
                                                        } ?: words.first()

                                                    onWordTap(
                                                        chosen.surah,
                                                        chosen.ayah,
                                                        chosen.word - 1
                                                    )
                                                }
                                            }

                                            false
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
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

/**
 * Model used by the Unicode fallback renderer.
 *
 * A leading marker is separate from the Quran words so it can
 * be displayed at the beginning of its original printed line.
 */
private data class UnicodeLineModel(
    val words: List<UnicodeWordModel>,
    val leadingMarker: AnnotatedString?,
    val leadingMarkerEm: Float
)

private data class UnicodeWordModel(
    val ref: WordRef,
    val text: AnnotatedString,
    val em: Float
)

@Composable
private fun UnicodeFallbackPage(
    page: Int,
    index: QuranIndex,
    layout: MushafLayout,
    surahs: Map<Int, SurahEntity>,
    language: String,
    tajweed: Boolean,
    tajweedRepo: TajweedRepository,
    playingAyahKey: Int,
    activeWord0: Int,
    activeColor: Color,
    ayahTints: Map<Int, Color>,
    onWordTap: (surah: Int, ayah: Int, word0: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val storedLines = remember(page, index, layout) {
        layout.lines(page, index)
    }

    val lines = remember(page, storedLines) {
        check(storedLines.isNotEmpty()) {
            "Missing exact QPC V4 layout for page $page"
        }
        storedLines
    }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val markerColor = Color(0xFF2E7D32)

    val noIndication = remember {
        MutableInteractionSource()
    }

    val pageBg = MaterialTheme.colorScheme.background

    val colorOf = remember(pageBg) {
        { rule: String ->
            com.mawrid.quran.data.tajweed.readableTajweed(
                rule,
                pageBg
            )
        }
    }

    val serif = QuranTextFont

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }

        val slotCount = if (page <= 2) {
            lines.size.coerceIn(1, 15)
        } else {
            15
        }

        val isOpening = page <= 2
        val slotPx = hPx / slotCount.toFloat()
        val basePx = with(density) { 100.sp.toPx() }

        val models = remember(
            lines,
            tajweed,
            colorOf,
            basePx,
            density
        ) {
            lines.map { line ->
                if (line !is MushafLine.Words) {
                    null
                } else {
                    val wordModels = line.words.map { ref ->
                        val ia = index.get(ref.surah, ref.ayah)
                            ?: error(
                                "Missing Unicode ayah at ${ref.location}"
                            )

                        require(ref.word in 1..ia.words.wordCount) {
                            "Invalid Unicode word reference at ${ref.location}"
                        }

                        val base = buildWordText(
                            ia.text,
                            ia.words,
                            ref.word - 1,
                            tajweedRepo.spansFor(ia),
                            tajweed,
                            colorOf
                        )

                        val text = if (ref.markerAfter != null) {
                            buildAnnotatedString {
                                append(base)
                                append("\u00A0")

                                withStyle(
                                    SpanStyle(color = markerColor)
                                ) {
                                    val marker = ref.markerAfter
                                    if (!marker.startsWith("۝")) {
                                        append("۝")
                                    }
                                    append(marker)
                                }
                            }
                        } else {
                            base
                        }

                        val measured = measurer.measure(
                            text,
                            TextStyle(
                                fontFamily = serif,
                                fontSize = with(density) {
                                    basePx.toSp()
                                }
                            ),
                            maxLines = 1,
                            softWrap = false
                        ).size.width

                        UnicodeWordModel(
                            ref = ref,
                            text = text,
                            em = measured / basePx
                        )
                    }

                    val leadingMarker = line.leadingMarker?.let { marker ->
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(color = markerColor)
                            ) {
                                if (!marker.startsWith("۝")) {
                                    append("۝")
                                }
                                append(marker)
                            }
                        }
                    }

                    val leadingMarkerEm = leadingMarker?.let { marker ->
                        val measured = measurer.measure(
                            marker,
                            TextStyle(
                                fontFamily = serif,
                                fontSize = with(density) {
                                    basePx.toSp()
                                }
                            ),
                            maxLines = 1,
                            softWrap = false
                        ).size.width

                        measured / basePx
                    } ?: 0f

                    UnicodeLineModel(
                        words = wordModels,
                        leadingMarker = leadingMarker,
                        leadingMarkerEm = leadingMarkerEm
                    )
                }
            }
        }

        val maxEm = models.filterNotNull().maxOfOrNull { row ->
            row.words.sumOf {
                it.em.toDouble()
            }.toFloat() +
                row.leadingMarkerEm +
                0.2f * (
                    row.words.size +
                        if (row.leadingMarker != null) 1 else 0
                ).minus(1).coerceAtLeast(0)
        } ?: 1f

        val fsPx = minOf(
            (wPx * 0.96f) / maxEm.coerceAtLeast(0.01f),
            slotPx / 1.5f
        )

        val slotDp = with(density) { slotPx.toDp() }

        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalArrangement = if (isOpening) {
                    Arrangement.Center
                } else {
                    Arrangement.Top
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                lines.forEachIndexed { lineIdx, line ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(slotDp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (line) {
                            is MushafLine.SurahHeader -> {
                                SurahBanner(
                                    surahNameAr =
                                        surahs[line.surah]?.nameAr.orEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(slotDp * 0.9f)
                                )
                            }

                            is MushafLine.Basmala -> {
                                val bas = index.get(1, 1)?.text.orEmpty()

                                Text(
                                    text = bas,
                                    fontFamily = serif,
                                    fontSize = with(density) {
                                        (fsPx * 0.78f).toSp()
                                    },
                                    color = onBg,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            is MushafLine.Words -> {
                                val model = models[lineIdx]
                                    ?: return@Box

                                if (
                                    model.words.isEmpty() &&
                                    model.leadingMarker == null
                                ) {
                                    return@Box
                                }

                                val em =
                                    model.words.sumOf {
                                        it.em.toDouble()
                                    }.toFloat() +
                                        model.leadingMarkerEm

                                val itemCount =
                                    model.words.size +
                                        if (model.leadingMarker != null) 1 else 0

                                val lineFs = with(density) {
                                    minOf(
                                        wPx * 0.96f /
                                            em.coerceAtLeast(0.01f),
                                        fsPx
                                    ).toSp()
                                }

                                val openingWordGap = with(density) {
                                    (lineFs.toPx() * 0.12f).toDp()
                                }

                                val wordGap = with(density) {
                                    (lineFs.toPx() * 0.15f).toDp()
                                }

                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        if (isOpening) openingWordGap else wordGap,
                                        if (line.centered) {
                                            Alignment.CenterHorizontally
                                        } else {
                                            Alignment.Start
                                        }
                                    ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    /*
                                     * RTL layout:
                                     * The first child is placed at the right.
                                     * Therefore the leading ayah marker appears
                                     * at the beginning of this printed line.
                                     */
                                    model.leadingMarker?.let { marker ->
                                        Text(
                                            text = marker,
                                            fontFamily = serif,
                                            fontSize = lineFs,
                                            color = Color.Unspecified,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Start
                                        )
                                    }

                                    model.words.forEach { wm ->
                                        val key =
                                            wm.ref.surah * 1000 +
                                                wm.ref.ayah

                                        val isWord =
                                            key == playingAyahKey &&
                                                activeWord0 ==
                                                wm.ref.word - 1

                                        val bg = when {
                                            isWord -> activeColor

                                            key == playingAyahKey ->
                                                activeColor.copy(alpha = 0.3f)

                                            else ->
                                                ayahTints[key]
                                                    ?: Color.Transparent
                                        }

                                        Text(
                                            text = wm.text,
                                            fontFamily = serif,
                                            fontSize = lineFs,
                                            color = Color.Unspecified,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.clickable(
                                                interactionSource = noIndication,
                                                indication = null
                                            ) {
                                                onWordTap(
                                                    wm.ref.surah,
                                                    wm.ref.ayah,
                                                    wm.ref.word - 1
                                                )
                                            }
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
}