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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.ui.screens.reader.QpcLineView
import com.mawrid.quran.ui.theme.mushafOrnamentPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Theme-aware Surah cartouche shared by Unicode and continuous reading.
 * The ornament is drawn natively so it scales cleanly with the available page width.
 */
@Composable
fun SurahBanner(
    surahNameAr: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    textColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground,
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
            if (w <= 0f || h <= 0f) return@Canvas

            val stroke = 1.dp.toPx().coerceAtLeast(1f)
            val inset = 2.dp.toPx()
            val outer = Size(w - inset * 2f, h - inset * 2f)
            val origin = Offset(inset, inset)
            val radius = CornerRadius(h * 0.22f, h * 0.22f)

            drawRoundRect(palette.fill.copy(alpha = 0.9f), origin, outer, radius)
            drawRoundRect(
                palette.frame.copy(alpha = 0.82f),
                origin,
                outer,
                radius,
                style = Stroke(stroke * 1.25f)
            )
            val innerInset = inset + h * 0.075f
            drawRoundRect(
                palette.frameInner.copy(alpha = 0.72f),
                Offset(innerInset, innerInset),
                Size(w - innerInset * 2f, h - innerInset * 2f),
                CornerRadius(h * 0.17f, h * 0.17f),
                style = Stroke(stroke * 0.7f)
            )

            // Mirrored eight-point rosettes form the side anchors of the cartouche.
            val rosetteRadius = h * 0.105f
            val centers = listOf(
                Offset(inset + h * 0.19f, h * 0.5f),
                Offset(w - inset - h * 0.19f, h * 0.5f)
            )
            centers.forEach { center ->
                drawCircle(palette.accent.copy(alpha = 0.16f), rosetteRadius * 1.35f, center)
                val star = Path()
                for (i in 0 until 16) {
                    val angle = -PI.toFloat() / 2f + i * PI.toFloat() / 8f
                    val r = if (i % 2 == 0) rosetteRadius else rosetteRadius * 0.48f
                    val point = Offset(center.x + cos(angle) * r, center.y + sin(angle) * r)
                    if (i == 0) star.moveTo(point.x, point.y) else star.lineTo(point.x, point.y)
                }
                star.close()
                drawPath(
                    star,
                    palette.gold.copy(alpha = 0.9f),
                    style = Stroke(stroke * 0.85f, cap = StrokeCap.Round)
                )
                drawCircle(palette.gold.copy(alpha = 0.78f), stroke * 1.25f, center)
            }

            // Segmented rules and diamond terminals frame the title without crossing it.
            val midY = h * 0.5f
            val leftStart = h * 0.34f
            val leftEnd = w * 0.34f
            val rightStart = w * 0.66f
            val rightEnd = w - h * 0.34f
            if (leftEnd > leftStart) {
                drawLine(palette.frameInner.copy(alpha = 0.72f), Offset(leftStart, midY), Offset(leftEnd, midY), stroke * 0.65f)
                drawLine(palette.gold.copy(alpha = 0.55f), Offset(leftStart, midY + h * 0.055f), Offset(leftEnd, midY + h * 0.055f), stroke * 0.45f)
            }
            if (rightEnd > rightStart) {
                drawLine(palette.frameInner.copy(alpha = 0.72f), Offset(rightStart, midY), Offset(rightEnd, midY), stroke * 0.65f)
                drawLine(palette.gold.copy(alpha = 0.55f), Offset(rightStart, midY + h * 0.055f), Offset(rightEnd, midY + h * 0.055f), stroke * 0.45f)
            }
            val diamondSize = h * 0.055f
            listOf(leftEnd, rightStart).forEach { x ->
                val diamond = Path().apply {
                    moveTo(x, midY - diamondSize)
                    lineTo(x + diamondSize, midY)
                    lineTo(x, midY + diamondSize)
                    lineTo(x - diamondSize, midY)
                    close()
                }
                drawPath(diamond, palette.accent.copy(alpha = 0.85f))
            }

            // Small paired leaves and beads finish the central axis.
            val centerX = w * 0.5f
            for (top in listOf(true, false)) {
                val y = if (top) h * 0.13f else h * 0.87f
                val direction = if (top) 1f else -1f
                val leaf = Path().apply {
                    moveTo(centerX, y - direction * h * 0.035f)
                    quadraticTo(centerX + h * 0.13f, y, centerX, y + direction * h * 0.035f)
                    quadraticTo(centerX - h * 0.13f, y, centerX, y - direction * h * 0.035f)
                }
                drawPath(leaf, palette.accent.copy(alpha = 0.6f), style = Stroke(stroke * 0.65f))
                drawCircle(palette.gold.copy(alpha = 0.72f), stroke * 0.8f, Offset(centerX, y))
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
