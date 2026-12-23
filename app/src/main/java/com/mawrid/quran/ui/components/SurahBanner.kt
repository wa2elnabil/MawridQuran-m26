package com.mawrid.quran.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Surah title band.
 * Prefer [headerGlyph] + [ornamentTypeface] (QCF4 QBSML ligature) for Madinah calligraphy;
 * fall back to Unicode "سورة …" with [QuranTextFont].
 */
@Composable
fun SurahBanner(
    surahNameAr: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    headerGlyph: String = "",
    ornamentTypeface: Typeface? = null
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val hPx = with(density) { maxHeight.toPx() }

        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val stroke = (1.3.dp.toPx()).coerceAtLeast(1f)
            val ink = color.copy(alpha = 0.9f)
            val fill = color.copy(alpha = 0.05f)
            val pad = 1.5.dp.toPx()
            val rectSize = Size(w - 2 * pad, h - 2 * pad)
            val rectOffset = Offset(pad, pad)
            val radius = CornerRadius(h * 0.12f)
            drawRoundRect(fill, rectOffset, rectSize, radius)
            drawRoundRect(ink, rectOffset, rectSize, radius, style = Stroke(stroke))
        }

        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
            if (ornamentTypeface != null && headerGlyph.isNotEmpty()) {
                AndroidView(
                    factory = { ctx -> com.mawrid.quran.ui.screens.reader.QpcLineView(ctx) },
                    update = { view ->
                        view.bind(
                            text = headerGlyph,
                            face = ornamentTypeface,
                            textPx = hPx * 0.55f,
                            scaleX = 1f,
                            color = android.graphics.Color.argb(
                                255,
                                (textColor.red * 255).toInt().coerceIn(0, 255),
                                (textColor.green * 255).toInt().coerceIn(0, 255),
                                (textColor.blue * 255).toInt().coerceIn(0, 255)
                            ),
                            onTapOffset = null
                        )
                    },
                    modifier = Modifier.matchParentSize()
                )
            } else if (surahNameAr.isNotBlank()) {
                val label = if (surahNameAr.startsWith("سورة")) surahNameAr else "سورة $surahNameAr"
                Text(
                    text = label,
                    fontFamily = QuranTextFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = with(density) { (hPx * 0.34f).toSp() },
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
