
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
import com.mawrid.quran.ui.components.toArabicIndic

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

                // lineText is built in MadinahPack with a single space
                // between words (see GlyphLine construction), so compare
                // against the same space-joined form.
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

/**
 * Build a readable fallback if the stored layout is empty.
 * This deliberately prioritizes displaying Quran text over preserving
 * the original printed line breaks.
 */
private fun buildFallbackPageLines(
    page: Int,
    index: QuranIndex
): List<MushafLine> {
    val result = ArrayList<MushafLine>()

    for (indexed in index.ayahsOnPage(page)) {
        val count = indexed.words.wordCount
        if (count <= 0) continue

        val words = (1..count).map { word ->
            WordRef(
                surah = indexed.ayah.surahId,
                ayah = indexed.ayah.ayahNumber,
                word = word
            )
        }

        result.add(MushafLine.Words(words))
    }

    return result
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

        // Uniform scaling: no horizontal stretching or artificial spacing.
        val widthLimit = availableTextWidthPx / widest
        val heightLimit = slotPx * 0.92f / unitHeight

        val fittedTextPx = minOf(
            widthLimit,
            heightLimit
        ).coerceAtLeast(1f)

        // The colored (tajweed) font should fill almost the whole
        // width of the screen; do not restrict it by slot height
        // (lines may overlap).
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

                                    // Basmala must remain visibly smaller than
                                    // the main Quran text.
                                    val basmalaTextPx = minOf(
                                        basmalaWidthLimit,
                                        basmalaHeightLimit,
                                        pageTextPx * 0.78f
                                    ).coerceAtLeast(1f)

                                    AndroidView(
                                        factory = { ctx ->
                                            TextView(ctx).apply {
                                                // Basmala calligraphic glyphs are
                                                // ordered for right-to-left reading.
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

                                        // Use the same centered alignment for
                                        // both colored and plain QPC fonts.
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

                                        if (!pack.colored) {
                                            tv.setTextColor(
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
                                            )
                                        }

                                        val spanned =
                                            android.text.SpannableString(
                                                line.lineText
                                            )

                                        var pos = 0

                                        for (word in line.words) {
                                            val end = (
                                                pos + word.glyph.length
                                            ).coerceAtMost(spanned.length)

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

                                            pos += word.glyph.length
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

                                                    for (word in line.words) {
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

    val lines = remember(page, storedLines, index) {
        if (storedLines.isNotEmpty()) {
            storedLines
        } else {
            buildFallbackPageLines(page, index)
        }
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

        data class WM(
            val ref: WordRef,
            val text: AnnotatedString,
            val em: Float
        )

        val models = remember(lines, tajweed, colorOf) {
            lines.map { line ->
                if (line !is MushafLine.Words) {
                    null
                } else {
                    line.words.mapNotNull { ref ->
                        val ia = index.get(ref.surah, ref.ayah)
                            ?: return@mapNotNull null

                        if (
                            ref.word !in 1..ia.words.wordCount
                        ) {
                            return@mapNotNull null
                        }

                        val base = buildWordText(
                            ia.text,
                            ia.words,
                            ref.word - 1,
                            tajweedRepo.spansFor(ia),
                            tajweed,
                            colorOf
                        )

                        val isLastWord =
                            ref.word == ia.words.wordCount

                        val text = if (isLastWord) {
                            buildAnnotatedString {
                                append(base)
                                append("\u00A0")

                                withStyle(
                                    SpanStyle(color = markerColor)
                                ) {
                                    append("۝")
                                    append(toArabicIndic(ref.ayah))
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

                        WM(
                            ref = ref,
                            text = text,
                            em = measured / basePx
                        )
                    }
                }
            }
        }

        val maxEm = models.filterNotNull().maxOfOrNull { row ->
            row.sumOf { it.em.toDouble() }.toFloat() +
                0.2f * (row.size - 1).coerceAtLeast(0)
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
                                val m = models[lineIdx]
                                    ?: return@Box

                                if (m.isEmpty()) {
                                    return@Box
                                }

                                val em = m.sumOf {
                                    it.em.toDouble()
                                }.toFloat()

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

                                // Non-opening lines still need a visible gap
                                // between words so Arabic letters don't run
                                // together (each word is its own Text).
                                val wordGap = with(density) {
                                    (lineFs.toPx() * 0.15f).toDp()
                                }

                                // Under RTL, Start is the right edge (mushaf start).
                                // End would pack to the left and look LTR.
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = if (isOpening) {
                                        Arrangement.spacedBy(
                                            openingWordGap,
                                            Alignment.CenterHorizontally
                                        )
                                    } else {
                                        Arrangement.spacedBy(
                                            wordGap,
                                            Alignment.Start
                                        )
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    m.forEach { wm ->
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
