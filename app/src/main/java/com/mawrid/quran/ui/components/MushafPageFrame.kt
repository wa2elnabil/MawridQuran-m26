package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette
import kotlin.math.min

/**
 * Single illuminated manuscript border shared by QPC and Unicode pages.
 * The ornament is drawn behind the page; Quran text, glyphs and diacritics
 * are never painted over or modified.
 */
@Composable
fun MushafPageFrame(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val d = 1.dp.toPx()
            val w = size.width
            val h = size.height
            val band = 23.dp.toPx()
            val outer = 2.5f * d
            val gold = palette.gold.copy(alpha = 0.92f)
            val green = palette.accent.copy(alpha = 0.90f)
            val dark = palette.frame.copy(alpha = 0.88f)
            val pale = palette.frameInner.copy(alpha = 0.88f)

            // Softly tinted illuminated band with an open centre.
            val bandPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(outer, outer, w - outer, h - outer))
                addRect(Rect(band, band, w - band, h - band))
            }
            drawPath(bandPath, palette.gold.copy(alpha = 0.075f))

            // Engraved outer, gilt, and inner rules.
            drawRect(dark, Offset(outer, outer),
                androidx.compose.ui.geometry.Size(w - outer * 2f, h - outer * 2f),
                style = Stroke(1.05f * d))
            drawRect(gold.copy(alpha = 0.78f), Offset(5.5f * d, 5.5f * d),
                androidx.compose.ui.geometry.Size(w - 11f * d, h - 11f * d),
                style = Stroke(0.55f * d))
            drawRect(pale, Offset(band, band),
                androidx.compose.ui.geometry.Size(w - band * 2f, h - band * 2f),
                style = Stroke(0.8f * d))

            val midTop = band * 0.52f
            val midBottom = h - midTop
            val midLeft = band * 0.52f
            val midRight = w - midLeft
            val step = 39.dp.toPx()
            val radius = 6.2f * d
            val horizontalCount = ((w - 2f * band) / step).toInt().coerceAtLeast(1)
            for (i in 0..horizontalCount) {
                val x = band + (w - 2f * band) * i / horizontalCount
                if (x > 32.dp.toPx() && x < w - 32.dp.toPx()) {
                    drawFloralRosette(Offset(x, midTop), radius, gold, green, d)
                    drawFloralRosette(Offset(x, midBottom), radius, gold, green, d)
                }
            }

            val verticalCount = ((h - 2f * band) / step).toInt().coerceAtLeast(1)
            for (i in 0..verticalCount) {
                val y = band + (h - 2f * band) * i / verticalCount
                if (y > 32.dp.toPx() && y < h - 32.dp.toPx()) {
                    drawFloralRosette(Offset(midLeft, y), radius, gold, green, d)
                    drawFloralRosette(Offset(midRight, y), radius, gold, green, d)
                }
            }

            for (i in 0 until horizontalCount) {
                val x1 = band + (w - 2f * band) * i / horizontalCount
                val x2 = band + (w - 2f * band) * (i + 1) / horizontalCount
                if (x1 > 28.dp.toPx() && x2 < w - 28.dp.toPx()) {
                    drawVineLink(Offset((x1 + x2) / 2f, midTop), (x2 - x1) * 0.42f, gold, green, d)
                    drawVineLink(Offset((x1 + x2) / 2f, midBottom), (x2 - x1) * 0.42f, gold, green, d)
                }
            }
            for (i in 0 until verticalCount) {
                val y1 = band + (h - 2f * band) * i / verticalCount
                val y2 = band + (h - 2f * band) * (i + 1) / verticalCount
                if (y1 > 28.dp.toPx() && y2 < h - 28.dp.toPx()) {
                    val left = Offset(midLeft, (y1 + y2) / 2f)
                    val right = Offset(midRight, (y1 + y2) / 2f)
                    rotate(90f, pivot = left) {
                        drawVineLink(left, (y2 - y1) * 0.42f, gold, green, d)
                    }
                    rotate(90f, pivot = right) {
                        drawVineLink(right, (y2 - y1) * 0.42f, gold, green, d)
                    }
                }
            }

            val cornerInset = 13.2f * d
            val cornerRadius = min(12.5f * d, band * 0.55f)
            val corners = listOf(
                Triple(Offset(cornerInset, cornerInset), 1f, 1f),
                Triple(Offset(w - cornerInset, cornerInset), -1f, 1f),
                Triple(Offset(cornerInset, h - cornerInset), 1f, -1f),
                Triple(Offset(w - cornerInset, h - cornerInset), -1f, -1f)
            )
            corners.forEach { (center, sx, sy) ->
                drawCornerArabesque(center, sx, sy, cornerRadius, gold, green, dark, d)
            }
        }

        // Preserve the existing text-safe inset while letting the new frame
        // occupy the full page instead of being nested inside a second frame.
        Box(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 22.dp),
            content = content
        )
    }
}

private fun DrawScope.drawFloralRosette(
    center: Offset, radius: Float, gold: Color, green: Color, d: Float
) {
    for (i in 0 until 8) {
        rotate(i * 45f, pivot = center) {
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.30f)
                cubicTo(center.x + radius * 0.54f, center.y - radius * 0.52f,
                    center.x + radius * 0.53f, center.y - radius * 1.05f,
                    center.x, center.y - radius * 1.28f)
                cubicTo(center.x - radius * 0.53f, center.y - radius * 1.05f,
                    center.x - radius * 0.54f, center.y - radius * 0.52f,
                    center.x, center.y - radius * 0.30f)
                close()
            }
            drawPath(petal, gold.copy(alpha = 0.86f), style = Stroke(0.78f * d))
        }
    }
    drawCircle(green.copy(alpha = 0.90f), radius * 0.30f, center)
    drawCircle(gold, radius * 0.53f, center, style = Stroke(0.62f * d))
    drawCircle(gold.copy(alpha = 0.70f), radius * 1.42f, center, style = Stroke(0.48f * d))
}

private fun DrawScope.drawVineLink(
    center: Offset, halfLength: Float, gold: Color, green: Color, d: Float
) {
    val x = center.x
    val y = center.y
    val path = Path().apply {
        moveTo(x - halfLength, y)
        cubicTo(x - halfLength * 0.52f, y - 5.4f * d,
            x - halfLength * 0.28f, y + 5.4f * d, x, y)
        cubicTo(x + halfLength * 0.28f, y - 5.4f * d,
            x + halfLength * 0.52f, y + 5.4f * d, x + halfLength, y)
    }
    drawPath(path, gold.copy(alpha = 0.82f), style = Stroke(0.78f * d))

    for (side in listOf(-1f, 1f)) {
        val leaf = Path().apply {
            moveTo(x + side * halfLength * 0.35f, y)
            cubicTo(x + side * halfLength * 0.48f, y - 7.5f * d,
                x + side * halfLength * 0.70f, y - 7.8f * d,
                x + side * halfLength * 0.74f, y - 1.2f * d)
            cubicTo(x + side * halfLength * 0.62f, y + 2.6f * d,
                x + side * halfLength * 0.45f, y + 2f * d,
                x + side * halfLength * 0.35f, y)
            close()
        }
        drawPath(leaf, green.copy(alpha = 0.78f), style = Stroke(0.68f * d))
    }
}

private fun DrawScope.drawCornerArabesque(
    center: Offset, sx: Float, sy: Float, radius: Float,
    gold: Color, green: Color, dark: Color, d: Float
) {
    drawFloralRosette(center, radius * 0.78f, gold, green, d)
    val flourish = Path().apply {
        moveTo(center.x + sx * radius * 0.20f, center.y + sy * radius * 0.20f)
        cubicTo(center.x + sx * radius * 0.35f, center.y + sy * radius * 1.65f,
            center.x + sx * radius * 1.60f, center.y + sy * radius * 1.72f,
            center.x + sx * radius * 1.82f, center.y + sy * radius * 0.62f)
        cubicTo(center.x + sx * radius * 2.08f, center.y - sy * radius * 0.62f,
            center.x + sx * radius * 1.02f, center.y - sy * radius * 0.90f,
            center.x + sx * radius * 0.90f, center.y + sy * radius * 0.12f)
    }
    drawPath(flourish, gold, style = Stroke(0.95f * d))
    val leaf = Path().apply {
        moveTo(center.x + sx * radius * 1.25f, center.y + sy * radius * 1.08f)
        cubicTo(center.x + sx * radius * 2.10f, center.y + sy * radius * 1.05f,
            center.x + sx * radius * 2.28f, center.y + sy * radius * 1.72f,
            center.x + sx * radius * 1.42f, center.y + sy * radius * 1.88f)
        cubicTo(center.x + sx * radius * 1.08f, center.y + sy * radius * 1.66f,
            center.x + sx * radius * 1.08f, center.y + sy * radius * 1.30f,
            center.x + sx * radius * 1.25f, center.y + sy * radius * 1.08f)
        close()
    }
    drawPath(leaf, green.copy(alpha = 0.88f), style = Stroke(0.82f * d))
    drawCircle(dark.copy(alpha = 0.70f), radius * 0.14f, center)
}
