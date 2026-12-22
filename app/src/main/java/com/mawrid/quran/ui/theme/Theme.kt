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
    secondary = CreamSecondary,
    background = CreamBg,
    surface = CreamSurface,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F)
)

private val ClassicWhiteScheme = lightColorScheme(
    primary = WhitePrimary,
    onPrimary = WhiteOnPrimary,
    secondary = WhiteSecondary,
    background = WhiteBg,
    surface = WhiteSurface,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F)
)

private val SepiaScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    secondary = SepiaSecondary,
    background = SepiaBg,
    surface = SepiaSurface,
    onBackground = Color(0xFF3E2723),
    onSurface = Color(0xFF3E2723)
)

private val EmeraldNightScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    secondary = EmeraldSecondary,
    background = EmeraldBg,
    surface = EmeraldSurface,
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0)
)

private val SlateDarkScheme = darkColorScheme(
    primary = SlatePrimary,
    onPrimary = SlateOnPrimary,
    secondary = SlateSecondary,
    background = SlateBg,
    surface = SlateSurface,
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0)
)

private val AmoledBlackScheme = darkColorScheme(
    primary = AmoledPrimary,
    onPrimary = AmoledOnPrimary,
    secondary = AmoledSecondary,
    background = AmoledBg,
    surface = AmoledSurface,
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0)
)

fun highlightColorFor(theme: AppTheme): Color = when (theme) {
    AppTheme.MADINAH_CREAM -> CreamHighlight
    AppTheme.CLASSIC_WHITE -> WhiteHighlight
    AppTheme.SEPIA -> SepiaHighlight
    AppTheme.EMERALD_NIGHT -> EmeraldHighlight
    AppTheme.SLATE_DARK -> SlateHighlight
    AppTheme.AMOLED_BLACK -> AmoledHighlight
}

@Composable
/**
 * Themes use paper-like backgrounds so QPC V4 COLR tajweed colours stay legible.
 * Avoid pure white high-glare and avoid near-black text forced over colour fonts.
 */
fun MawridQuranTheme(
    appTheme: AppTheme = AppTheme.MADINAH_CREAM,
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
        content = content
    )
}
