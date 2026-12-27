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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/**
 * Decorative outer frame behind Mushaf content.
 * Does not alter text metrics or layout slots — pure draw layer.
 */
@Composable
fun MushafPageFrame(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.matchParentSize()) {
            val inset = 5.dp.toPx()
            val inset2 = 8.dp.toPx()
            val strokeOuter = 1.4.dp.toPx()
            val strokeInner = 0.9.dp.toPx()
            val corner = 6.dp.toPx()
            val w = size.width
            val h = size.height

            // Outer double frame
            drawRoundRect(
                color = palette.frame.copy(alpha = 0.55f),
                topLeft = Offset(inset, inset),
                size = Size(w - 2 * inset, h - 2 * inset),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokeOuter)
            )
            drawRoundRect(
                color = palette.frameInner.copy(alpha = 0.45f),
                topLeft = Offset(inset2, inset2),
                size = Size(w - 2 * inset2, h - 2 * inset2),
                cornerRadius = CornerRadius(corner * 0.85f, corner * 0.85f),
                style = Stroke(width = strokeInner)
            )

            // Corner flourishes (geometric L-motifs)
            val arm = 14.dp.toPx()
            val tip = 3.dp.toPx()
            val gold = palette.gold.copy(alpha = 0.75f)
            val corners = listOf(
                Offset(inset2, inset2),
                Offset(w - inset2, inset2),
                Offset(inset2, h - inset2),
                Offset(w - inset2, h - inset2)
            )
            corners.forEachIndexed { i, origin ->
                val sx = if (i == 0 || i == 2) 1f else -1f
                val sy = if (i == 0 || i == 1) 1f else -1f
                val path = Path().apply {
                    moveTo(origin.x, origin.y + sy * arm)
                    lineTo(origin.x, origin.y)
                    lineTo(origin.x + sx * arm, origin.y)
                }
                drawPath(
                    path,
                    color = gold,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
                // small diamond tip
                drawCircle(
                    color = palette.accent.copy(alpha = 0.7f),
                    radius = tip,
                    center = Offset(origin.x + sx * arm * 0.55f, origin.y + sy * arm * 0.55f)
                )
            }
        }
        content()
    }
}
