package com.mawrid.quran.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Deliberate, consistent geometry for the app's editorial surfaces. */
val MawridShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

object MawridRadius {
    val card = 22.dp
    val panel = 26.dp
    val chip = 13.dp
    val pill = 999.dp
    val banner = 26.dp
    val dialog = 26.dp
}
