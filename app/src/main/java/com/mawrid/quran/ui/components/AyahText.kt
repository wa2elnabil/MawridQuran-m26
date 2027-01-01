package com.mawrid.quran.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.mawrid.quran.data.tajweed.TajweedSpan
import com.mawrid.quran.data.tajweed.colorForRule
import com.mawrid.quran.data.words.WordMap

/**
 * Builds styled ayah text without mutating the verified Uthmani string.
 *
 * Tajweed colours and the recitation wash are style spans only.
 * When [activeWord] is non-negative the whole ayah body is washed continuously
 * (spaces included). The decorative ayah number is appended after the body
 * and is never part of the wash.
 */
fun buildAyahText(
    text: String,
    words: WordMap.AyahWords,
    spans: List<TajweedSpan>,
    tajweed: Boolean,
    activeWord: Int,
    highlight: Color,
    ayahNumber: Int?,
    markerColor: Color,
    fontSizeSp: Float,
    colorOf: (String) -> Color = ::colorForRule
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (tajweed) {
        for (sp in spans) {
            if (sp.start < 0 || sp.end > text.length || sp.start >= sp.end) continue
            val c = colorOf(sp.rule)
            if (c != Color.Unspecified) addStyle(SpanStyle(color = c), sp.start, sp.end)
        }
    }
    // Faint full-ayah wash + darker active-word wash while playing.
    // Ayah number marker is appended after this range and stays unhighlighted.
    if (activeWord >= 0 && text.length > 0) {
        val faint = highlight.copy(alpha = (highlight.alpha * 0.45f).coerceIn(0.12f, 0.28f))
        addStyle(SpanStyle(background = faint), 0, text.length)
        val toks = words.tokensOfWord(activeWord)
        if (!toks.isEmpty()) {
            val from = words.tokenRanges[toks.first].first
            val to = words.tokenRanges[toks.last].last + 1
            if (from in 0 until text.length && to in 1..text.length && from < to) {
                val dark = highlight.copy(alpha = (highlight.alpha * 1.35f).coerceIn(0.45f, 0.72f))
                addStyle(SpanStyle(background = dark), from, to)
            }
        }
    }
    if (ayahNumber != null) {
        append("\u00A0")
        withStyle(SpanStyle(color = markerColor, fontSize = (fontSizeSp * 0.85f).sp, fontWeight = FontWeight.SemiBold)) {
            append("۝")
            append(toArabicIndic(ayahNumber))
        }
    }
}

/** Substring of one word (merged tokens included) with tajweed colours re-based to the substring. */
fun buildWordText(
    ayahText: String,
    words: WordMap.AyahWords,
    word0: Int,
    spans: List<TajweedSpan>,
    tajweed: Boolean,
    colorOf: (String) -> Color = ::colorForRule
): AnnotatedString {
    val toks = words.tokensOfWord(word0)
    if (toks.isEmpty()) return AnnotatedString("")
    val from = words.tokenRanges[toks.first].first
    val to = words.tokenRanges[toks.last].last + 1
    return buildAnnotatedString {
        append(ayahText.substring(from, to))
        if (tajweed) {
            for (sp in spans) {
                val s = maxOf(sp.start, from)
                val e = minOf(sp.end, to)
                if (s >= e) continue
                val c = colorOf(sp.rule)
                if (c != Color.Unspecified) addStyle(SpanStyle(color = c), s - from, e - from)
            }
        }
    }
}

/** Ayah paragraph with tap-on-word and long-press; used by the ayah-list reader. */
@Composable
fun AyahArabicText(
    annotated: AnnotatedString,
    words: WordMap.AyahWords,
    fontSize: TextUnit,
    onWordTap: (tokenIndex: Int) -> Unit,
    onLongPress: () -> Unit,
    onEmptyTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = annotated,
        fontSize = fontSize,
        lineHeight = (fontSize.value * 2.05f).sp,
        fontFamily = QuranTextArtificialBoldFont,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground,
        onTextLayout = { layout = it },
        modifier = modifier.pointerInput(words) {
            detectTapGestures(
                onTap = { pos ->
                    val l = layout
                    if (l != null) {
                        val off = l.getOffsetForPosition(pos)
                        val token = words.tokenAtOffset(off)
                        if (token >= 0) {
                            val range = words.tokenRanges[token]
                            val glyphBounds = l.getBoundingBox(off)
                            val hitGlyph = pos.x >= glyphBounds.left &&
                                pos.x <= glyphBounds.right &&
                                pos.y >= glyphBounds.top &&
                                pos.y <= glyphBounds.bottom
                            if (off in range && hitGlyph) {
                                onWordTap(token)
                            } else {
                                onEmptyTap()
                            }
                        } else {
                            onEmptyTap()
                        }
                    } else {
                        onEmptyTap()
                    }
                },
                onLongPress = { onLongPress() }
            )
        }
    )
}
