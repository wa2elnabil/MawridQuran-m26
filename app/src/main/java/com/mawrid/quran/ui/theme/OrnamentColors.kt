package com.mawrid.quran.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mawrid.quran.domain.model.AppTheme

/** A separate decorative palette; Quran glyph and Tajweed colours are never sourced here. */
data class MushafOrnamentPalette(
    val frame: Color,
    val frameInner: Color,
    val gold: Color,
    val accent: Color,
    val fill: Color
)

fun mushafOrnamentPalette(theme: AppTheme, scheme: ColorScheme): MushafOrnamentPalette {
    val light = scheme.background.luminance() > 0.4f
    val palette = when (theme) {
        AppTheme.MADINAH_CREAM -> MushafOrnamentPalette(
            frame = Color(0xFF8A7655), frameInner = Color(0xFFC3A875),
            gold = Color(0xFFAD8745), accent = Color(0xFF496E59), fill = Color(0x0DAD8745)
        )
        AppTheme.CLASSIC_WHITE -> MushafOrnamentPalette(
            frame = Color(0xFF718176), frameInner = Color(0xFFB5A477),
            gold = Color(0xFF9B7B43), accent = Color(0xFF527565), fill = Color(0x0C527565)
        )
        AppTheme.SEPIA -> MushafOrnamentPalette(
            frame = Color(0xFF79634A), frameInner = Color(0xFFB4976D),
            gold = Color(0xFFA77B3D), accent = Color(0xFF6A7650), fill = Color(0x0D79634A)
        )
        AppTheme.EMERALD_NIGHT -> MushafOrnamentPalette(
            frame = Color(0xFF668D76), frameInner = Color(0xFF9B8755),
            gold = Color(0xFFD0B574), accent = Color(0xFF8FB59B), fill = Color(0x0DD0B574)
        )
        AppTheme.SLATE_DARK -> MushafOrnamentPalette(
            frame = Color(0xFF78917F), frameInner = Color(0xFF9C895E),
            gold = Color(0xFFC9AD75), accent = Color(0xFF9AB6A0), fill = Color(0x0DC9AD75)
        )
        AppTheme.AMOLED_BLACK -> MushafOrnamentPalette(
            frame = Color(0xFF648C73), frameInner = Color(0xFF9C8550),
            gold = Color(0xFFC7A65E), accent = Color(0xFF83AE91), fill = Color(0x0CC7A65E)
        )
    }
    return if (light) palette else palette.copy(
        frame = palette.frame.copy(alpha = 0.88f),
        frameInner = palette.frameInner.copy(alpha = 0.76f),
        gold = palette.gold.copy(alpha = 0.88f),
        accent = palette.accent.copy(alpha = 0.8f)
    )
}

@Composable
@ReadOnlyComposable
fun rememberMushafOrnamentPalette(
    theme: AppTheme,
    scheme: ColorScheme
): MushafOrnamentPalette = mushafOrnamentPalette(theme, scheme)

fun mushafOrnamentPalette(scheme: ColorScheme): MushafOrnamentPalette {
    val light = scheme.background.luminance() > 0.4f
    return if (light) {
        MushafOrnamentPalette(
            frame = Color(0xFF8A7655), frameInner = Color(0xFFC3A875),
            gold = Color(0xFFAD8745), accent = Color(0xFF496E59), fill = Color(0x0DAD8745)
        )
    } else {
        MushafOrnamentPalette(
            frame = Color(0xFF668D76), frameInner = Color(0xFF9B8755),
            gold = Color(0xFFD0B574), accent = Color(0xFF8FB59B), fill = Color(0x0DD0B574)
        )
    }
}
