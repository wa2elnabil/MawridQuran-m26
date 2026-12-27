package com.mawrid.quran.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner radii for application chrome (not mushaf geometry).
 * Soft manuscript-card radii — never sharp Material rectangles.
 */
val MawridShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object MawridRadius {
    val card = 18.dp
    val panel = 20.dp
    val chip = 14.dp
    val pill = 999.dp
    val banner = 16.dp
    val dialog = 22.dp
}
