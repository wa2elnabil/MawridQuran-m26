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
            // Keep the page background quiet; the faint rosette carries the manuscript identity.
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

