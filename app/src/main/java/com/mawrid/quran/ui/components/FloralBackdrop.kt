package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/**
 * Atmospheric botanical paper texture for app chrome. Motifs are clipped to
 * the outer corners and never compete with interactive content.
 */
@Composable
fun FloralBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val surface = MaterialTheme.colorScheme.surface
    val gold = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
    val botanical = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
    Box(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(bg, surface.copy(alpha = 0.52f), bg))
        )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
            drawCornerSprig(Offset(0f, 0f), 1f, 1f, gold, botanical, stroke)
            drawCornerSprig(Offset(size.width, 0f), -1f, 1f, gold, botanical, stroke)
            drawCornerSprig(Offset(0f, size.height), 1f, -1f, gold, botanical, stroke)
            drawCornerSprig(Offset(size.width, size.height), -1f, -1f, gold, botanical, stroke)

            // Barely visible woven medallion, positioned high behind the hero area.
            val center = Offset(size.width * 0.5f, size.height * 0.09f)
            val radius = 54.dp.toPx()
            for (i in 0 until 8) {
                rotate(i * 45f, pivot = center) {
                    drawOval(
                        color = botanical,
                        topLeft = Offset(center.x - radius * 0.12f, center.y - radius),
                        size = androidx.compose.ui.geometry.Size(radius * 0.24f, radius * 0.76f),
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }
            }
            drawCircle(gold, radius = 1.4.dp.toPx(), center = center)
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerSprig(
    origin: Offset,
    sx: Float,
    sy: Float,
    gold: Color,
    leaf: Color,
    stroke: Stroke
) {
    val u = 24.dp.toPx()
    val vine = Path().apply {
        moveTo(origin.x + sx * 5.dp.toPx(), origin.y + sy * u * 3.2f)
        cubicTo(
            origin.x + sx * u * 0.2f, origin.y + sy * u * 1.5f,
            origin.x + sx * u * 1.3f, origin.y + sy * u * 0.15f,
            origin.x + sx * u * 3.1f, origin.y + sy * 5.dp.toPx()
        )
    }
    drawPath(vine, gold, style = stroke)
    for (i in 1..3) {
        val t = i / 4f
        val x = origin.x + sx * u * (0.35f + t * 2.15f)
        val y = origin.y + sy * u * (2.7f - t * 2.2f)
        val leafPath = Path().apply {
            moveTo(x, y)
            cubicTo(x + sx * u * 0.65f, y + sy * u * 0.08f, x + sx * u * 0.58f, y + sy * u * 0.72f, x, y + sy * u * 0.42f)
            cubicTo(x - sx * u * 0.18f, y + sy * u * 0.2f, x - sx * u * 0.12f, y + sy * u * 0.05f, x, y)
        }
        drawPath(leafPath, leaf, style = stroke)
    }
}
