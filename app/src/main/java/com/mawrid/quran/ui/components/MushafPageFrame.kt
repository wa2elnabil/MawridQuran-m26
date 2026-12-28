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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/**
 * Premium manuscript frame. Decoration is drawn behind the unchanged page
 * content: no padding, line-height, glyph, or Quran text changes are made here.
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
            val d = 1.dp.toPx()
            val outer = 2.5f * d
            val inset = 7f * d
            val corner = 5f * d
            val fine = palette.frameInner.copy(alpha = 0.62f)

            // Two continuous rules, with a fine gilt hairline between them.
            drawRoundRect(
                palette.frame.copy(alpha = 0.78f),
                Offset(outer, outer),
                Size(w - 2f * outer, h - 2f * outer),
                CornerRadius(corner, corner),
                style = Stroke(1.05f * d)
            )
            drawRoundRect(
                fine,
                Offset(inset, inset),
                Size(w - 2f * inset, h - 2f * inset),
                CornerRadius(corner * 0.72f, corner * 0.72f),
                style = Stroke(0.62f * d)
            )
            drawRoundRect(
                palette.gold.copy(alpha = 0.34f),
                Offset(inset + 2.2f * d, inset + 2.2f * d),
                Size(w - 2f * (inset + 2.2f * d), h - 2f * (inset + 2.2f * d)),
                CornerRadius(corner * 0.48f, corner * 0.48f),
                style = Stroke(0.42f * d)
            )

            // Corner cartouches: rosette, paired leaves and flowing arabesque.
            val reserve = 17f * d
            val centers = listOf(
                Offset(reserve, reserve),
                Offset(w - reserve, reserve),
                Offset(reserve, h - reserve),
                Offset(w - reserve, h - reserve)
            )
            centers.forEachIndexed { i, c ->
                val sx = if (i % 2 == 0) 1f else -1f
                val sy = if (i < 2) 1f else -1f
                drawRosette(c, palette.gold.copy(alpha = 0.82f), palette.accent.copy(alpha = 0.72f), d)
                drawArabesque(c, sx, sy, palette.accent.copy(alpha = 0.62f), palette.gold.copy(alpha = 0.52f), d)
            }

            // Mid-edge ornamental knots, kept outside the text block.
            val midX = w * 0.5f
            val midY = h * 0.5f
            drawEdgeKnot(Offset(midX, outer + 1.8f * d), palette.gold, d, 0f)
            drawEdgeKnot(Offset(midX, h - outer - 1.8f * d), palette.gold, d, 180f)
            drawEdgeKnot(Offset(outer + 1.8f * d, midY), palette.gold, d, 90f)
            drawEdgeKnot(Offset(w - outer - 1.8f * d, midY), palette.gold, d, -90f)

            // Short engraved corner ticks add depth without enclosing the page.
            val tick = 8f * d
            val tickColor = palette.frame.copy(alpha = 0.58f)
            listOf(
                Triple(Offset(inset + 4f*d, inset + 1f*d), 1f, 1f),
                Triple(Offset(w - inset - 4f*d, inset + 1f*d), -1f, 1f),
                Triple(Offset(inset + 4f*d, h - inset - 1f*d), 1f, -1f),
                Triple(Offset(w - inset - 4f*d, h - inset - 1f*d), -1f, -1f)
            ).forEach { (p, sx, sy) ->
                drawLine(tickColor, p, Offset(p.x + sx*tick, p.y), 0.65f*d)
                drawLine(tickColor, p, Offset(p.x, p.y + sy*tick), 0.65f*d)
            }
        }
        content()
    }
}

private fun DrawScope.drawRosette(
    center: Offset,
    gold: Color,
    green: Color,
    d: Float
) {
    val outer = 5.6f * d
    val width = 2.1f * d
    for (i in 0 until 8) {
        rotate(i * 45f, pivot = center) {
            drawOval(
                gold,
                Offset(center.x - width / 2f, center.y - outer * 0.88f),
                Size(width, outer),
                style = Stroke(0.72f * d)
            )
        }
    }
    drawCircle(green, 1.25f * d, center)
    drawCircle(gold.copy(alpha = 0.72f), 3.45f * d, center, style = Stroke(0.58f * d))
}

private fun DrawScope.drawArabesque(
    center: Offset,
    sx: Float,
    sy: Float,
    leafColor: Color,
    lineColor: Color,
    d: Float
) {
    val u = 7.8f * d
    val stem = Path().apply {
        moveTo(center.x + sx * 2.2f*d, center.y + sy * 2.0f*d)
        cubicTo(
            center.x + sx * 1.8f*d, center.y + sy * 10.5f*d,
            center.x + sx * 10.5f*d, center.y + sy * 10.2f*d,
            center.x + sx * 13.4f*d, center.y + sy * 4.0f*d
        )
        cubicTo(
            center.x + sx * 15.4f*d, center.y - sy * 0.5f*d,
            center.x + sx * 10.5f*d, center.y - sy * 1.0f*d,
            center.x + sx * 8.2f*d, center.y + sy * 2.4f*d
        )
    }
    drawPath(stem, lineColor, style = Stroke(0.82f*d, cap = StrokeCap.Round))
    val leaf1 = Path().apply {
        moveTo(center.x + sx*u*0.8f, center.y + sy*u*0.8f)
        cubicTo(
            center.x + sx*u*1.5f, center.y + sy*u*0.05f,
            center.x + sx*u*2.0f, center.y + sy*u*0.18f,
            center.x + sx*u*1.85f, center.y + sy*u*1.2f
        )
        cubicTo(
            center.x + sx*u*1.55f, center.y + sy*u*1.35f,
            center.x + sx*u*1.05f, center.y + sy*u*1.15f,
            center.x + sx*u*0.8f, center.y + sy*u*0.8f
        )
    }
    drawPath(leaf1, leafColor, style = Stroke(0.72f*d, cap = StrokeCap.Round))
    val leaf2 = Path().apply {
        moveTo(center.x + sx*u*1.7f, center.y + sy*u*1.25f)
        cubicTo(
            center.x + sx*u*2.55f, center.y + sy*u*1.15f,
            center.x + sx*u*2.65f, center.y + sy*u*2.0f,
            center.x + sx*u*1.8f, center.y + sy*u*2.05f
        )
        cubicTo(
            center.x + sx*u*1.45f, center.y + sy*u*1.85f,
            center.x + sx*u*1.48f, center.y + sy*u*1.45f,
            center.x + sx*u*1.7f, center.y + sy*u*1.25f
        )
    }
    drawPath(leaf2, leafColor.copy(alpha = 0.88f), style = Stroke(0.68f*d, cap = StrokeCap.Round))
}

private fun DrawScope.drawEdgeKnot(center: Offset, color: Color, d: Float, rotation: Float) {
    rotate(rotation, pivot = center) {
        val r = 3.3f*d
        val path = Path().apply {
            moveTo(center.x, center.y-r)
            lineTo(center.x+r*0.58f, center.y)
            lineTo(center.x, center.y+r)
            lineTo(center.x-r*0.58f, center.y)
            close()
        }
        drawPath(path, color.copy(alpha = 0.72f), style = Stroke(0.62f*d))
        drawCircle(color.copy(alpha = 0.58f), 0.75f*d, center)
    }
}
