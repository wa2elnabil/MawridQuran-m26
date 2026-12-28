
package com.mawrid.quran.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mawrid.quran.domain.model.AppTheme

private val MadinahCreamScheme = lightColorScheme(
    primary = CreamPrimary,
    onPrimary = CreamOnPrimary,
    primaryContainer = Color(0xFFD5EBE0),
    onPrimaryContainer = Color(0xFF002116),

    secondary = CreamSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2E2B9),
    onSecondaryContainer = Color(0xFF291B00),

    background = CreamBg,
    onBackground = CreamOnSurface,

    surface = CreamSurface,
    onSurface = CreamOnSurface,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = CreamOnSurfaceVariant,

    outline = CreamOutline,
    outlineVariant = Color(0xFFD2C9BB),

    error = CreamError,
    onError = Color.White,

    surfaceTint = CreamPrimary
)

private val ClassicWhiteScheme = lightColorScheme(
    primary = WhitePrimary,
    onPrimary = WhiteOnPrimary,
    primaryContainer = Color(0xFFD6EADF),
    onPrimaryContainer = Color(0xFF002116),

    secondary = WhiteSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E6D4),
    onSecondaryContainer = Color(0xFF2A1C10),

    background = WhiteBg,
    onBackground = WhiteOnSurface,

    surface = WhiteSurface,
    onSurface = WhiteOnSurface,
    surfaceVariant = WhiteSurfaceVariant,
    onSurfaceVariant = WhiteOnSurfaceVariant,

    outline = WhiteOutline,
    outlineVariant = Color(0xFFC5C6CE),

    error = WhiteError,
    onError = Color.White,

    surfaceTint = WhitePrimary
)

private val SepiaScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    primaryContainer = Color(0xFFD4B8A0),
    onPrimaryContainer = Color(0xFF2B160F),

    secondary = SepiaSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8C4B0),
    onSecondaryContainer = Color(0xFF2C160F),

    background = SepiaBg,
    onBackground = SepiaOnSurface,

    surface = SepiaSurface,
    onSurface = SepiaOnSurface,
    surfaceVariant = SepiaSurfaceVariant,
    onSurfaceVariant = SepiaOnSurfaceVariant,

    outline = SepiaOutline,
    outlineVariant = Color(0xFFB8A68E),

    error = SepiaError,
    onError = Color.White,

    surfaceTint = SepiaPrimary
)

private val EmeraldNightScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = Color(0xFF245B3A),
    onPrimaryContainer = Color(0xFFB8F2C0),

    secondary = EmeraldSecondary,
    onSecondary = Color(0xFF183A20),
    secondaryContainer = Color(0xFF345B3C),
    onSecondaryContainer = Color(0xFFD8F5D9),

    background = EmeraldBg,
    onBackground = EmeraldOnSurface,

    surface = EmeraldSurface,
    onSurface = EmeraldOnSurface,
    surfaceVariant = EmeraldSurfaceVariant,
    onSurfaceVariant = EmeraldOnSurfaceVariant,

    outline = EmeraldOutline,
    outlineVariant = Color(0xFF52685B),

    error = EmeraldError,
    onError = Color(0xFF690005),

    surfaceTint = EmeraldPrimary
)

private val SlateDarkScheme = darkColorScheme(
    primary = SlatePrimary,
    onPrimary = SlateOnPrimary,
    primaryContainer = Color(0xFF25483A),
    onPrimaryContainer = Color(0xFFD7E9DE),

    secondary = SlateSecondary,
    onSecondary = Color(0xFF263238),
    secondaryContainer = Color(0xFF3B453E),
    onSecondaryContainer = Color(0xFFE7E0CF),

    background = SlateBg,
    onBackground = SlateOnSurface,

    surface = SlateSurface,
    onSurface = SlateOnSurface,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SlateOnSurfaceVariant,

    outline = SlateOutline,
    outlineVariant = Color(0xFF555B66),

    error = SlateError,
    onError = Color(0xFF690005),

    surfaceTint = SlatePrimary
)

private val AmoledBlackScheme = darkColorScheme(
    primary = AmoledPrimary,
    onPrimary = AmoledOnPrimary,
    primaryContainer = Color(0xFF174B34),
    onPrimaryContainer = Color(0xFFB5F2D0),

    secondary = AmoledSecondary,
    onSecondary = Color(0xFF263238),
    secondaryContainer = Color(0xFF3B4145),
    onSecondaryContainer = Color(0xFFE0E5E8),

    background = AmoledBg,
    onBackground = AmoledOnSurface,

    surface = AmoledSurface,
    onSurface = AmoledOnSurface,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = AmoledOnSurfaceVariant,

    outline = AmoledOutline,
    outlineVariant = Color(0xFF484848),

    error = AmoledError,
    onError = Color(0xFF690005),

    surfaceTint = AmoledPrimary
)

fun highlightColorFor(theme: AppTheme): Color = when (theme) {
    AppTheme.MADINAH_CREAM -> CreamHighlight
    AppTheme.CLASSIC_WHITE -> WhiteHighlight
    AppTheme.SEPIA -> SepiaHighlight
    AppTheme.EMERALD_NIGHT -> EmeraldHighlight
    AppTheme.SLATE_DARK -> SlateHighlight
    AppTheme.AMOLED_BLACK -> AmoledHighlight
}

/**
 * Applies the selected application theme.
 *
 * Quran fonts and QPC Tajweed palette rendering remain independent
 * of the Material typography and color scheme.
 */
@Composable
fun MawridQuranTheme(
    appTheme: AppTheme = AppTheme.SEPIA,
    content: @Composable () -> Unit
) {
    val colorScheme = when (appTheme) {
        AppTheme.MADINAH_CREAM -> MadinahCreamScheme
        AppTheme.CLASSIC_WHITE -> ClassicWhiteScheme
        AppTheme.SEPIA -> SepiaScheme
        AppTheme.EMERALD_NIGHT -> EmeraldNightScheme
        AppTheme.SLATE_DARK -> SlateDarkScheme
        AppTheme.AMOLED_BLACK -> AmoledBlackScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MawridTypography,
        shapes = MawridShapes,
        content = content
    )
}
