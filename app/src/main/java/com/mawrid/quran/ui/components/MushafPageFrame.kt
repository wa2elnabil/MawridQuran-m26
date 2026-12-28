package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/**
 * Draw-only manuscript border. All ornament is confined to the four outer
 * corner reserves; no vines, medallions or lines cross the reading column.
 * The content slot and its measurement are intentionally unchanged.
 */
@Composable
fun MushafPageFrame(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val edge = 2.5.dp.toPx()
            val inner = 7.dp.toPx()
            val corner = 5.dp.toPx()

            drawRoundRect(
                color = palette.frame.copy(alpha = 0.46f),
                topLeft = Offset(edge, edge),
                size = Size(w - edge * 2f, h - edge * 2f),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(0.9.dp.toPx())
            )
            drawRoundRect(
                color = palette.frameInner.copy(alpha = 0.32f),
                topLeft = Offset(inner, inner),
                size = Size(w - inner * 2f, h - inner * 2f),
                cornerRadius = CornerRadius(corner * 0.65f, corner * 0.65f),
                style = Stroke(0.55.dp.toPx())
            )

            val reserve = 19.dp.toPx()
            val centers = listOf(
                Offset(reserve, reserve),
                Offset(w - reserve, reserve),
                Offset(reserve, h - reserve),
                Offset(w - reserve, h - reserve)
            )
            centers.forEachIndexed { index, center ->
                drawCornerRosette(center, palette.gold.copy(alpha = 0.66f), palette.accent.copy(alpha = 0.56f))
                val sx = if (index % 2 == 0) 1f else -1f
                val sy = if (index < 2) 1f else -1f
                drawCornerTendril(center, sx, sy, palette.accent.copy(alpha = 0.42f))
            }

            // Tiny centered lozenges on the outer edge, not in the text area.
            val mid = w / 2f
            drawDiamond(Offset(mid, edge + 1.dp.toPx()), palette.gold.copy(alpha = 0.48f), 2.2.dp.toPx())
            drawDiamond(Offset(mid, h - edge - 1.dp.toPx()), palette.gold.copy(alpha = 0.48f), 2.2.dp.toPx())
        }
        content()
    }
}

private fun DrawScope.drawCornerRosette(center: Offset, gold: androidx.compose.ui.graphics.Color, leaf: androidx.compose.ui.graphics.Color) {
    val petalLong = 5.8.dp.toPx()
    val petalWide = 2.1.dp.toPx()
    for (i in 0 until 8) {
        rotate(i * 45f, pivot = center) {
            drawOval(
                color = gold,
                topLeft = Offset(center.x - petalWide / 2f, center.y - petalLong * 0.9f),
                size = Size(petalWide, petalLong),
                style = Stroke(0.7.dp.toPx())
            )
        }
    }
    drawCircle(leaf, 1.15.dp.toPx(), center)
    drawCircle(gold.copy(alpha = 0.65f), 3.9.dp.toPx(), center, style = Stroke(0.55.dp.toPx()))
}

private fun DrawScope.drawCornerTendril(center: Offset, sx: Float, sy: Float, color: androidx.compose.ui.graphics.Color) {
    val u = 8.dp.toPx()
    val path = Path().apply {
        moveTo(center.x + sx * u * 0.45f, center.y + sy * u * 0.55f)
        cubicTo(
            center.x + sx * u * 1.2f, center.y + sy * u * 1.45f,
            center.x + sx * u * 2.2f, center.y + sy * u * 1.1f,
            center.x + sx * u * 2.7f, center.y + sy * 0.2f
        )
    }
    drawPath(path, color, style = Stroke(0.75.dp.toPx(), cap = StrokeCap.Round))
    val leaf = Path().apply {
        moveTo(center.x + sx * u * 1.25f, center.y + sy * u * 1.15f)
        quadraticTo(
            center.x + sx * u * 2.1f, center.y + sy * u * 1.7f,
            center.x + sx * u * 2.0f, center.y + sy * u * 0.85f
        )
        quadraticTo(
            center.x + sx * u * 1.6f, center.y + sy * u * 0.9f,
            center.x + sx * u * 1.25f, center.y + sy * u * 1.15f
        )
    }
    drawPath(leaf, color.copy(alpha = 0.8f), style = Stroke(0.65.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawDiamond(center: Offset, color: androidx.compose.ui.graphics.Color, radius: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(path, color, style = Stroke(0.65.dp.toPx()))
}
