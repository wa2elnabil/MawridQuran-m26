package com.mawrid.quran.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mawrid.quran.domain.model.AppTheme

private val MadinahCreamScheme = lightColorScheme(
    primary = CreamPrimary, onPrimary = CreamOnPrimary,
    primaryContainer = Color(0xFFDCE8DC), onPrimaryContainer = Color(0xFF183B30),
    secondary = CreamSecondary, onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E5CB), onSecondaryContainer = Color(0xFF44341C),
    tertiary = Color(0xFF7B8760), onTertiary = Color.White,
    background = CreamBg, onBackground = CreamOnSurface,
    surface = CreamSurface, onSurface = CreamOnSurface,
    surfaceVariant = CreamSurfaceVariant, onSurfaceVariant = CreamOnSurfaceVariant,
    outline = CreamOutline, outlineVariant = Color(0xFFD8D0C1),
    error = CreamError, onError = Color.White,
    surfaceTint = CreamPrimary
)

private val ClassicWhiteScheme = lightColorScheme(
    primary = WhitePrimary, onPrimary = WhiteOnPrimary,
    primaryContainer = Color(0xFFDCE9E1), onPrimaryContainer = Color(0xFF183B30),
    secondary = WhiteSecondary, onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE8DC), onSecondaryContainer = Color(0xFF40372A),
    tertiary = Color(0xFF75866F), onTertiary = Color.White,
    background = WhiteBg, onBackground = WhiteOnSurface,
    surface = WhiteSurface, onSurface = WhiteOnSurface,
    surfaceVariant = WhiteSurfaceVariant, onSurfaceVariant = WhiteOnSurfaceVariant,
    outline = WhiteOutline, outlineVariant = Color(0xFFD9DED8),
    error = WhiteError, onError = Color.White,
    surfaceTint = WhitePrimary
)

private val SepiaScheme = lightColorScheme(
    primary = SepiaPrimary, onPrimary = SepiaOnPrimary,
    primaryContainer = Color(0xFFE3D4BB), onPrimaryContainer = Color(0xFF3A291D),
    secondary = SepiaSecondary, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8D9C2), onSecondaryContainer = Color(0xFF493622),
    tertiary = Color(0xFF73805B), onTertiary = Color.White,
    background = SepiaBg, onBackground = SepiaOnSurface,
    surface = SepiaSurface, onSurface = SepiaOnSurface,
    surfaceVariant = SepiaSurfaceVariant, onSurfaceVariant = SepiaOnSurfaceVariant,
    outline = SepiaOutline, outlineVariant = Color(0xFFCFC0A8),
    error = SepiaError, onError = Color.White,
    surfaceTint = SepiaPrimary
)

private val EmeraldNightScheme = darkColorScheme(
    primary = EmeraldPrimary, onPrimary = EmeraldOnPrimary,
    primaryContainer = Color(0xFF254638), onPrimaryContainer = Color(0xFFD3E8D5),
    secondary = EmeraldSecondary, onSecondary = Color(0xFF392D13),
    secondaryContainer = Color(0xFF51452B), onSecondaryContainer = Color(0xFFF0E1BC),
    tertiary = Color(0xFF9CB38B), onTertiary = Color(0xFF23351E),
    background = EmeraldBg, onBackground = EmeraldOnSurface,
    surface = EmeraldSurface, onSurface = EmeraldOnSurface,
    surfaceVariant = EmeraldSurfaceVariant, onSurfaceVariant = EmeraldOnSurfaceVariant,
    outline = EmeraldOutline, outlineVariant = Color(0xFF40594A),
    error = EmeraldError, onError = Color(0xFF690005),
    surfaceTint = EmeraldPrimary
)

private val SlateDarkScheme = darkColorScheme(
    primary = SlatePrimary, onPrimary = SlateOnPrimary,
    primaryContainer = Color(0xFF2A4437), onPrimaryContainer = Color(0xFFD8E8DC),
    secondary = SlateSecondary, onSecondary = Color(0xFF382D18),
    secondaryContainer = Color(0xFF4A402C), onSecondaryContainer = Color(0xFFE9DDBF),
    tertiary = Color(0xFF9CAB91), onTertiary = Color(0xFF293526),
    background = SlateBg, onBackground = SlateOnSurface,
    surface = SlateSurface, onSurface = SlateOnSurface,
    surfaceVariant = SlateSurfaceVariant, onSurfaceVariant = SlateOnSurfaceVariant,
    outline = SlateOutline, outlineVariant = Color(0xFF3D4A42),
    error = SlateError, onError = Color(0xFF690005),
    surfaceTint = SlatePrimary
)

private val AmoledBlackScheme = darkColorScheme(
    primary = AmoledPrimary, onPrimary = AmoledOnPrimary,
    primaryContainer = Color(0xFF173D2B), onPrimaryContainer = Color(0xFFC6E9D2),
    secondary = AmoledSecondary, onSecondary = Color(0xFF382D18),
    secondaryContainer = Color(0xFF453A26), onSecondaryContainer = Color(0xFFEADDBF),
    tertiary = Color(0xFF87AA8E), onTertiary = Color(0xFF1B3525),
    background = AmoledBg, onBackground = AmoledOnSurface,
    surface = AmoledSurface, onSurface = AmoledOnSurface,
    surfaceVariant = AmoledSurfaceVariant, onSurfaceVariant = AmoledOnSurfaceVariant,
    outline = AmoledOutline, outlineVariant = Color(0xFF303B33),
    error = AmoledError, onError = Color(0xFF690005),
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

@Composable
fun MawridQuranTheme(
    appTheme: AppTheme = AppTheme.EMERALD_NIGHT,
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
