package com.mawrid.quran.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mawrid.quran.domain.model.AppTheme

/**
 * Theme-aware colours for Mushaf decoration only.
 * Never used to recolour Quran glyphs or Tajweed layers.
 */
data class MushafOrnamentPalette(
    val frame: Color,
    val frameInner: Color,
    val gold: Color,
    val accent: Color,
    val fill: Color
)

fun mushafOrnamentPalette(theme: AppTheme, scheme: ColorScheme): MushafOrnamentPalette {
    val light = scheme.background.luminance() > 0.4f
    return when (theme) {
        AppTheme.MADINAH_CREAM -> MushafOrnamentPalette(
            frame = Color(0xFF8B7355),
            frameInner = Color(0xFFC4A574),
            gold = Color(0xFFB8860B),
            accent = Color(0xFF2E6B5A),
            fill = Color(0x14B8860B)
        )
        AppTheme.CLASSIC_WHITE -> MushafOrnamentPalette(
            frame = Color(0xFF6B7280),
            frameInner = Color(0xFF9CA3AF),
            gold = Color(0xFFA67C00),
            accent = Color(0xFF0F766E),
            fill = Color(0x12A67C00)
        )
        AppTheme.SEPIA -> MushafOrnamentPalette(
            frame = Color(0xFF5D4037),
            frameInner = Color(0xFF8D6E63),
            gold = Color(0xFFA67C2A),
            accent = Color(0xFF4A6741),
            fill = Color(0x186D4C41)
        )
        AppTheme.EMERALD_NIGHT -> MushafOrnamentPalette(
            frame = Color(0xFF81C784),
            frameInner = Color(0xFF4CAF50),
            gold = Color(0xFFC9A227),
            accent = Color(0xFF80CBC4),
            fill = Color(0x224CAF50)
        )
        AppTheme.SLATE_DARK -> MushafOrnamentPalette(
            frame = Color(0xFF90CAF9),
            frameInner = Color(0xFF64B5F6),
            gold = Color(0xFFC9A227),
            accent = Color(0xFF80CBC4),
            fill = Color(0x2290CAF9)
        )
        AppTheme.AMOLED_BLACK -> MushafOrnamentPalette(
            frame = Color(0xFF69F0AE),
            frameInner = Color(0xFFC9A227),
            gold = Color(0xFFC9A227),
            accent = Color(0xFF4DB6AC),
            fill = Color(0x1869F0AE)
        )
    }.let { base ->
        if (light) base else base.copy(
            frame = base.frame.copy(alpha = 0.85f),
            frameInner = base.frameInner.copy(alpha = 0.7f)
        )
    }
}

@Composable
@ReadOnlyComposable
fun rememberMushafOrnamentPalette(
    theme: AppTheme,
    scheme: ColorScheme
): MushafOrnamentPalette = mushafOrnamentPalette(theme, scheme)


/** Infer decorative palette from the active Material colour scheme. */
fun mushafOrnamentPalette(scheme: ColorScheme): MushafOrnamentPalette {
    val light = scheme.background.luminance() > 0.4f
    return if (light) {
        MushafOrnamentPalette(
            frame = Color(0xFF5D4037).copy(alpha = 0.75f),
            frameInner = Color(0xFF8D6E63).copy(alpha = 0.55f),
            gold = Color(0xFFA67C2A),
            accent = Color(0xFF2E6B5A),
            fill = Color(0x146D4C41)
        )
    } else {
        MushafOrnamentPalette(
            frame = Color(0xFFC9A227).copy(alpha = 0.7f),
            frameInner = Color(0xFF81C784).copy(alpha = 0.45f),
            gold = Color(0xFFC9A227),
            accent = Color(0xFF80CBC4),
            fill = Color(0x22C9A227)
        )
    }
}
