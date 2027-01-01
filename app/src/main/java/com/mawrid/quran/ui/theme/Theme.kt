package com.mawrid.quran.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mawrid.quran.domain.model.AppTheme

private val ManuscriptScheme = lightColorScheme(
    primary = ManuscriptPrimary, onPrimary = ManuscriptOnPrimary,
    primaryContainer = Color(0xFFE3D4BB), onPrimaryContainer = Color(0xFF3A291D),
    secondary = ManuscriptSecondary, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8D9C2), onSecondaryContainer = Color(0xFF493622),
    tertiary = Color(0xFF73805B), onTertiary = Color.White,
    background = ManuscriptBg, onBackground = ManuscriptOnSurface,
    surface = ManuscriptSurface, onSurface = ManuscriptOnSurface,
    surfaceVariant = ManuscriptSurfaceVariant, onSurfaceVariant = ManuscriptOnSurfaceVariant,
    outline = ManuscriptOutline, outlineVariant = Color(0xFFCFC0A8),
    error = ManuscriptError, onError = Color.White,
    surfaceTint = ManuscriptPrimary
)

private val GardenNightScheme = darkColorScheme(
    primary = GardenNightPrimary, onPrimary = GardenNightOnPrimary,
    primaryContainer = Color(0xFF254638), onPrimaryContainer = Color(0xFFD3E8D5),
    secondary = GardenNightSecondary, onSecondary = Color(0xFF392D13),
    secondaryContainer = Color(0xFF51452B), onSecondaryContainer = Color(0xFFF0E1BC),
    tertiary = Color(0xFF9CB38B), onTertiary = Color(0xFF23351E),
    background = GardenNightBg, onBackground = GardenNightOnSurface,
    surface = GardenNightSurface, onSurface = GardenNightOnSurface,
    surfaceVariant = GardenNightSurfaceVariant, onSurfaceVariant = GardenNightOnSurfaceVariant,
    outline = GardenNightOutline, outlineVariant = Color(0xFF40594A),
    error = GardenNightError, onError = Color(0xFF690005),
    surfaceTint = GardenNightPrimary
)

private val MidnightScheme = darkColorScheme(
    primary = MidnightPrimary, onPrimary = MidnightOnPrimary,
    primaryContainer = Color(0xFF2A3C53), onPrimaryContainer = Color(0xFFE0EAF6),
    secondary = MidnightSecondary, onSecondary = Color(0xFF382D18),
    secondaryContainer = Color(0xFF4A402C), onSecondaryContainer = Color(0xFFE9DDBF),
    tertiary = Color(0xFFA7B8CE), onTertiary = Color(0xFF26374B),
    background = MidnightBg, onBackground = MidnightOnSurface,
    surface = MidnightSurface, onSurface = MidnightOnSurface,
    surfaceVariant = MidnightSurfaceVariant, onSurfaceVariant = MidnightOnSurfaceVariant,
    outline = MidnightOutline, outlineVariant = Color(0xFF45556B),
    error = MidnightError, onError = Color(0xFF690005),
    surfaceTint = MidnightPrimary
)

private val ObsidianScheme = darkColorScheme(
    primary = ObsidianPrimary, onPrimary = ObsidianOnPrimary,
    primaryContainer = Color(0xFF173D2B), onPrimaryContainer = Color(0xFFC6E9D2),
    secondary = ObsidianSecondary, onSecondary = Color(0xFF382D18),
    secondaryContainer = Color(0xFF453A26), onSecondaryContainer = Color(0xFFEADDBF),
    tertiary = Color(0xFF87AA8E), onTertiary = Color(0xFF1B3525),
    background = ObsidianBg, onBackground = ObsidianOnSurface,
    surface = ObsidianSurface, onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant, onSurfaceVariant = ObsidianOnSurfaceVariant,
    outline = ObsidianOutline, outlineVariant = Color(0xFF303B33),
    error = ObsidianError, onError = Color(0xFF690005),
    surfaceTint = ObsidianPrimary
)

fun highlightColorFor(theme: AppTheme): Color = when (theme) {
    AppTheme.MANUSCRIPT -> ManuscriptHighlight
    AppTheme.GARDEN_NIGHT -> GardenNightHighlight
    AppTheme.MIDNIGHT -> MidnightHighlight
    AppTheme.OBSIDIAN -> ObsidianHighlight
}

/** Base hues for the two distinct playback indicators in the Mushaf page. */
fun playbackAyahColorFor(theme: AppTheme): Color = when (theme) {
    AppTheme.MANUSCRIPT -> Color(0xFF745735)
    AppTheme.GARDEN_NIGHT -> Color(0xFFB4D2B9)
    AppTheme.MIDNIGHT -> Color(0xFFB8CBE5)
    AppTheme.OBSIDIAN -> Color(0xFF9AD6B4)
}

fun playbackWordColorFor(theme: AppTheme): Color = when (theme) {
    AppTheme.MANUSCRIPT -> Color(0xFFB18A43)
    AppTheme.GARDEN_NIGHT -> Color(0xFFD4B779)
    AppTheme.MIDNIGHT -> Color(0xFFC6A66A)
    AppTheme.OBSIDIAN -> Color(0xFFC7A65E)
}

@Composable
fun MawridQuranTheme(
    appTheme: AppTheme = AppTheme.MANUSCRIPT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (appTheme) {
        AppTheme.MANUSCRIPT -> ManuscriptScheme
        AppTheme.GARDEN_NIGHT -> GardenNightScheme
        AppTheme.MIDNIGHT -> MidnightScheme
        AppTheme.OBSIDIAN -> ObsidianScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MawridTypography,
        shapes = MawridShapes,
        content = content
    )
}
