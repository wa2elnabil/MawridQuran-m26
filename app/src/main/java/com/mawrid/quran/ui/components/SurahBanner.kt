package com.mawrid.quran.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.ui.screens.reader.QpcLineView
import com.mawrid.quran.ui.theme.mushafOrnamentPalette

/**
 * Surah heading frame. Preserves QBSML header glyph or Unicode name; decoration is draw-only.
 */
@Composable
fun SurahBanner(
    surahNameAr: String,
    color: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    headerGlyph: String = "",
    ornamentTypeface: Typeface? = null,
    modifier: Modifier = Modifier
) {
    val palette = mushafOrnamentPalette(MaterialTheme.colorScheme)

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val hPx = with(density) { maxHeight.toPx() }

        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 1.5.dp.toPx()
            val rectSize = Size(w - 2 * pad, h - 2 * pad)
            val rectOffset = Offset(pad, pad)
            val radius = CornerRadius(h * 0.18f, h * 0.18f)

            drawRoundRect(palette.fill, rectOffset, rectSize, radius)
            drawRoundRect(
                palette.gold.copy(alpha = 0.85f),
                rectOffset,
                rectSize,
                radius,
                style = Stroke((1.4.dp.toPx()).coerceAtLeast(1f))
            )
            drawRoundRect(
                palette.accent.copy(alpha = 0.4f),
                Offset(pad + 2.dp.toPx(), pad + 2.dp.toPx()),
                Size(rectSize.width - 4.dp.toPx(), rectSize.height - 4.dp.toPx()),
                CornerRadius(h * 0.14f, h * 0.14f),
                style = Stroke(0.9.dp.toPx())
            )

            // Side geometric fins
            val midY = h / 2f
            val fin = h * 0.28f
            listOf(pad to 1f, w - pad to -1f).forEach { (x, dir) ->
                val path = Path().apply {
                    moveTo(x, midY - fin)
                    lineTo(x + dir * fin * 0.9f, midY)
                    lineTo(x, midY + fin)
                }
                drawPath(
                    path,
                    color = palette.gold.copy(alpha = 0.65f),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (ornamentTypeface != null && headerGlyph.isNotEmpty()) {
                AndroidView(
                    factory = { ctx -> QpcLineView(ctx) },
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
                    // Use a fresh Modifier — reusing the outer [modifier] here
                    // breaks centering inside BoxWithConstraints.
                    modifier = Modifier.fillMaxSize()
                )
            } else if (surahNameAr.isNotBlank()) {
                val label =
                    if (surahNameAr.startsWith("سورة")) surahNameAr else "سورة $surahNameAr"
                Text(
                    text = label,
                    fontFamily = QuranTextFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = with(density) { (hPx * 0.34f).toSp() },
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
