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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.ui.screens.reader.QpcLineView

/**
 * Quiet, theme-native Surah cartouche shared by Unicode and continuous reading.
 * The title remains the focal point; decoration is deliberately restrained.
 */
@Composable
fun SurahBanner(
    surahNameAr: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    textColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onPrimaryContainer,
    headerGlyph: String = "",
    ornamentTypeface: Typeface? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val bannerFill = scheme.primaryContainer
    val bannerEnd = scheme.secondaryContainer
    val frameColor = color.copy(alpha = 0.72f)
    val innerFrameColor = scheme.outlineVariant.copy(alpha = 0.62f)
    val accentColor = scheme.secondary.copy(alpha = 0.82f)

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val hPx = with(density) { maxHeight.toPx() }

        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val inset = 2.dp.toPx()
            val outerSize = Size(w - inset * 2f, h - inset * 2f)
            val outerTopLeft = Offset(inset, inset)
            val radius = CornerRadius(h * 0.19f, h * 0.19f)

            // A single quiet, opaque surface gives the name a clear visual home.
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(bannerFill, bannerEnd),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                topLeft = outerTopLeft,
                size = outerSize,
                cornerRadius = radius
            )
            drawRoundRect(
                color = frameColor,
                topLeft = outerTopLeft,
                size = outerSize,
                cornerRadius = radius,
                style = Stroke(1.15.dp.toPx())
            )

            // One fine inset rule; no rosettes, stacked rules, leaves or bulky framing.
            val innerInset = inset + h * 0.075f
            drawRoundRect(
                color = innerFrameColor,
                topLeft = Offset(innerInset, innerInset),
                size = Size(w - innerInset * 2f, h - innerInset * 2f),
                cornerRadius = CornerRadius(h * 0.13f, h * 0.13f),
                style = Stroke(0.65.dp.toPx())
            )

            // Small terminal diamonds add a restrained manuscript detail.
            val diamondRadius = (h * 0.035f).coerceAtLeast(1.5.dp.toPx())
            listOf(w * 0.105f, w * 0.895f).forEach { x ->
                val y = h * 0.5f
                val diamond = Path().apply {
                    moveTo(x, y - diamondRadius)
                    lineTo(x + diamondRadius, y)
                    lineTo(x, y + diamondRadius)
                    lineTo(x - diamondRadius, y)
                    close()
                }
                drawPath(diamond, accentColor)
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
                            onTapOffset = null,
                            opticalEmphasis = true
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (surahNameAr.isNotBlank()) {
                val label =
                    if (surahNameAr.startsWith("سورة")) surahNameAr else "سورة $surahNameAr"
                Text(
                    text = label,
                    fontFamily = QuranTextArtificialBoldFont,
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
