package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/**
 * Decorative enclosure around existing Bismillah content.
 * Content is provided by the caller — this never owns Quran strings.
 */
@Composable
fun BasmalaOrnament(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val pad = 3.dp.toPx()
            val w = size.width - 2 * pad
            val h = size.height - 2 * pad
            if (w <= 0f || h <= 0f) return@Canvas
            val left = pad
            val top = pad
            val radius = CornerRadius(h * 0.22f, h * 0.22f)

            drawRoundRect(
                color = palette.fill,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = radius
            )
            drawRoundRect(
                color = palette.gold.copy(alpha = 0.8f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = radius,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawRoundRect(
                color = palette.accent.copy(alpha = 0.35f),
                topLeft = Offset(left + 2.dp.toPx(), top + 2.dp.toPx()),
                size = Size(w - 4.dp.toPx(), h - 4.dp.toPx()),
                cornerRadius = CornerRadius(h * 0.18f, h * 0.18f),
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Side floral ticks (symmetric)
            val midY = top + h / 2f
            val tick = 5.dp.toPx()
            listOf(left, left + w).forEachIndexed { i, x ->
                val dir = if (i == 0) 1f else -1f
                val path = Path().apply {
                    moveTo(x + dir * 1.dp.toPx(), midY - tick)
                    quadraticTo(
                        x + dir * tick * 1.2f,
                        midY,
                        x + dir * 1.dp.toPx(),
                        midY + tick
                    )
                }
                drawPath(
                    path,
                    color = palette.gold.copy(alpha = 0.7f),
                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
