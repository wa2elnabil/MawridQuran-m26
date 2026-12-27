package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.GoldAntique
import kotlin.math.cos
import kotlin.math.sin

/**
 * Soft, sparse floral wash for Home (and similar chrome screens).
 * Very low alpha so content stays primary.
 */
@Composable
fun FloralBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val gold = GoldAntique.copy(alpha = 0.11f)
    val leaf = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Corner vines only — ancient manuscript margin feel
            drawCornerVine(Offset(0f, 0f), 1f, 1f, gold, leaf)
            drawCornerVine(Offset(w, 0f), -1f, 1f, gold, leaf)
            drawCornerVine(Offset(0f, h), 1f, -1f, gold, leaf)
            drawCornerVine(Offset(w, h), -1f, -1f, gold, leaf)

            // Subtle center rosette watermark
            val cx = w * 0.5f
            val cy = h * 0.22f
            val r = 28.dp.toPx()
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                drawCircle(
                    color = outline,
                    radius = 2.dp.toPx(),
                    center = Offset(
                        cx + cos(a).toFloat() * r,
                        cy + sin(a).toFloat() * r
                    )
                )
            }
            drawCircle(color = gold, radius = 3.dp.toPx(), center = Offset(cx, cy))
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerVine(
    origin: Offset,
    sx: Float,
    sy: Float,
    gold: Color,
    leaf: Color
) {
    val u = 36.dp.toPx()
    val path = Path().apply {
        moveTo(origin.x + sx * 8.dp.toPx(), origin.y + sy * u * 2.4f)
        quadraticTo(
            origin.x + sx * u * 0.2f,
            origin.y + sy * u * 1.1f,
            origin.x + sx * u * 1.1f,
            origin.y + sy * u * 0.25f
        )
        quadraticTo(
            origin.x + sx * u * 1.8f,
            origin.y + sy * 6.dp.toPx(),
            origin.x + sx * u * 2.5f,
            origin.y + sy * 4.dp.toPx()
        )
    }
    drawPath(
        path,
        color = gold,
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    )
    // leaves
    for (i in 1..3) {
        val t = i / 4f
        val lx = origin.x + sx * u * t * 2f
        val ly = origin.y + sy * u * (2.2f - t * 1.8f)
        val leafPath = Path().apply {
            moveTo(lx, ly)
            quadraticTo(
                lx + sx * 12.dp.toPx(),
                ly + sy * 4.dp.toPx(),
                lx + sx * 4.dp.toPx(),
                ly + sy * 14.dp.toPx()
            )
            quadraticTo(lx - sx * 2.dp.toPx(), ly + sy * 6.dp.toPx(), lx, ly)
        }
        drawPath(
            leafPath,
            color = leaf,
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
