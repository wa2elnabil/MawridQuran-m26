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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Decorative outer frame behind Mushaf content.
 * Floral / manuscript corner vines — draw only. Does not alter text metrics.
 */
@Composable
fun MushafPageFrame(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.matchParentSize()) {
            val inset = 4.dp.toPx()
            val inset2 = 9.dp.toPx()
            val strokeOuter = 1.2.dp.toPx()
            val strokeInner = 0.75.dp.toPx()
            val corner = 8.dp.toPx()
            val w = size.width
            val h = size.height

            // Soft parchment edge (outer)
            drawRoundRect(
                color = palette.frame.copy(alpha = 0.50f),
                topLeft = Offset(inset, inset),
                size = Size(w - 2 * inset, h - 2 * inset),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokeOuter)
            )
            // Inner fine rule
            drawRoundRect(
                color = palette.frameInner.copy(alpha = 0.40f),
                topLeft = Offset(inset2, inset2),
                size = Size(w - 2 * inset2, h - 2 * inset2),
                cornerRadius = CornerRadius(corner * 0.8f, corner * 0.8f),
                style = Stroke(width = strokeInner)
            )

            val gold = palette.gold.copy(alpha = 0.72f)
            val leaf = palette.accent.copy(alpha = 0.55f)
            val vineStroke = Stroke(
                width = 1.15.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            // Four floral corner motifs (rosette + curling vines)
            drawFloralCorner(
                origin = Offset(inset2 + 2.dp.toPx(), inset2 + 2.dp.toPx()),
                sx = 1f,
                sy = 1f,
                gold = gold,
                leaf = leaf,
                stroke = vineStroke
            )
            drawFloralCorner(
                origin = Offset(w - inset2 - 2.dp.toPx(), inset2 + 2.dp.toPx()),
                sx = -1f,
                sy = 1f,
                gold = gold,
                leaf = leaf,
                stroke = vineStroke
            )
            drawFloralCorner(
                origin = Offset(inset2 + 2.dp.toPx(), h - inset2 - 2.dp.toPx()),
                sx = 1f,
                sy = -1f,
                gold = gold,
                leaf = leaf,
                stroke = vineStroke
            )
            drawFloralCorner(
                origin = Offset(w - inset2 - 2.dp.toPx(), h - inset2 - 2.dp.toPx()),
                sx = -1f,
                sy = -1f,
                gold = gold,
                leaf = leaf,
                stroke = vineStroke
            )

            // Mid-edge floral buds (top / bottom only — light touch)
            val midX = w / 2f
            drawEdgeBud(
                center = Offset(midX, inset2 + 1.dp.toPx()),
                gold = gold,
                leaf = leaf
            )
            drawEdgeBud(
                center = Offset(midX, h - inset2 - 1.dp.toPx()),
                gold = gold,
                leaf = leaf
            )
        }
        content()
    }
}

private fun DrawScope.drawFloralCorner(
    origin: Offset,
    sx: Float,
    sy: Float,
    gold: androidx.compose.ui.graphics.Color,
    leaf: androidx.compose.ui.graphics.Color,
    stroke: Stroke
) {
    val unit = 11.dp.toPx()

    // Main vine along edges
    val vine = Path().apply {
        moveTo(origin.x, origin.y + sy * unit * 2.2f)
        quadraticTo(
            origin.x + sx * unit * 0.15f,
            origin.y + sy * unit * 0.9f,
            origin.x + sx * unit * 0.9f,
            origin.y + sy * unit * 0.15f
        )
        quadraticTo(
            origin.x + sx * unit * 1.5f,
            origin.y,
            origin.x + sx * unit * 2.2f,
            origin.y
        )
    }
    drawPath(vine, color = gold, style = stroke)

    // Secondary curling tendril
    val curl = Path().apply {
        moveTo(origin.x + sx * unit * 0.4f, origin.y + sy * unit * 0.4f)
        quadraticTo(
            origin.x + sx * unit * 1.1f,
            origin.y + sy * unit * 1.0f,
            origin.x + sx * unit * 1.6f,
            origin.y + sy * unit * 0.55f
        )
        quadraticTo(
            origin.x + sx * unit * 1.9f,
            origin.y + sy * unit * 0.25f,
            origin.x + sx * unit * 1.35f,
            origin.y + sy * unit * 0.2f
        )
    }
    drawPath(curl, color = leaf, style = stroke)

    // Small leaf lobes
    for (i in 0..2) {
        val t = 0.35f + i * 0.25f
        val lx = origin.x + sx * unit * t * 1.6f
        val ly = origin.y + sy * unit * (1.1f - t * 0.6f)
        val leafPath = Path().apply {
            moveTo(lx, ly)
            quadraticTo(
                lx + sx * unit * 0.35f,
                ly + sy * unit * 0.15f,
                lx + sx * unit * 0.15f,
                ly + sy * unit * 0.4f
            )
            quadraticTo(
                lx - sx * unit * 0.05f,
                ly + sy * unit * 0.2f,
                lx,
                ly
            )
        }
        drawPath(leafPath, color = leaf.copy(alpha = 0.45f), style = stroke)
    }

    // Corner rosette
    val rose = unit * 0.42f
    val cx = origin.x + sx * unit * 0.55f
    val cy = origin.y + sy * unit * 0.55f
    for (p in 0 until 6) {
        val a = Math.toRadians((p * 60).toDouble())
        val px = cx + cos(a).toFloat() * rose
        val py = cy + sin(a).toFloat() * rose
        drawCircle(
            color = gold.copy(alpha = 0.55f),
            radius = 1.4.dp.toPx(),
            center = Offset(px, py)
        )
    }
    drawCircle(
        color = leaf.copy(alpha = 0.65f),
        radius = 2.2.dp.toPx(),
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawEdgeBud(
    center: Offset,
    gold: androidx.compose.ui.graphics.Color,
    leaf: androidx.compose.ui.graphics.Color
) {
    val r = 3.2.dp.toPx()
    drawCircle(color = gold.copy(alpha = 0.55f), radius = r, center = center)
    drawCircle(color = leaf.copy(alpha = 0.5f), radius = r * 0.45f, center = center)
    // tiny side leaves
    val dx = 7.dp.toPx()
    listOf(-1f, 1f).forEach { s ->
        val path = Path().apply {
            moveTo(center.x + s * dx * 0.3f, center.y)
            quadraticTo(
                center.x + s * dx * 0.7f,
                center.y - 4.dp.toPx(),
                center.x + s * dx,
                center.y
            )
            quadraticTo(
                center.x + s * dx * 0.7f,
                center.y + 4.dp.toPx(),
                center.x + s * dx * 0.3f,
                center.y
            )
        }
        drawPath(
            path,
            color = leaf.copy(alpha = 0.4f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
