package com.mawrid.quran.ui.theme

import androidx.compose.ui.graphics.Color
import com.mawrid.quran.domain.model.AppTheme

/**
 * Semantic colours used by theme-aware artwork surfaces.
 * Quran glyph colours and Tajweed annotations are intentionally separate.
 */
data class ThemeArtworkTokens(
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val heroScrimTop: Color,
    val heroScrimMiddle: Color,
    val heroScrimBottom: Color,
    val continueReadingGradient: List<Color>,
    val settingsIcon: Color,
    val brandTitle: Color,
    val brandSubtitle: Color,
    val greetingTitle: Color,
    val greetingBody: Color,
    val continueTitle: Color,
    val continueSubtitle: Color
)

fun themeArtworkTokens(theme: AppTheme): ThemeArtworkTokens = when (theme) {
    AppTheme.MANUSCRIPT -> ThemeArtworkTokens(
        heroGradientStart = Color(0xFF493528),
        heroGradientEnd = Color(0xFF30251C),
        heroScrimTop = Color(0xAA30251C),
        heroScrimMiddle = Color(0xB3493528),
        heroScrimBottom = Color(0xF030251C),
        continueReadingGradient = listOf(
            Color(0xE830251C), Color(0xB3493528), Color(0x55533D2B)
        ),
        settingsIcon = Color(0xFFE8D5A6),
        brandTitle = Color(0xFFE5C783),
        brandSubtitle = Color(0xFFD7BC80),
        greetingTitle = Color(0xFFFFF8E9),
        greetingBody = Color(0xFFE2D9C4),
        continueTitle = Color(0xFFFFF6E4),
        continueSubtitle = Color(0xFFE9DDBF)
    )
    AppTheme.EMERALD_NIGHT -> ThemeArtworkTokens(
        heroGradientStart = Color(0xFF123C30),
        heroGradientEnd = Color(0xFF09251D),
        heroScrimTop = Color(0xAA09251D),
        heroScrimMiddle = Color(0xB309261D),
        heroScrimBottom = Color(0xF009261D),
        continueReadingGradient = listOf(
            Color(0xE809261D), Color(0xB309261D), Color(0x552D2414)
        ),
        settingsIcon = Color(0xFFD4B779),
        brandTitle = Color(0xFFE5C783),
        brandSubtitle = Color(0xFFD7BC80),
        greetingTitle = Color(0xFFFFF8E9),
        greetingBody = Color(0xFFE2D9C4),
        continueTitle = Color(0xFFFFF6E4),
        continueSubtitle = Color(0xFFE9DDBF)
    )
    AppTheme.SLATE_DARK -> ThemeArtworkTokens(
        heroGradientStart = Color(0xFF26364A),
        heroGradientEnd = Color(0xFF101722),
        heroScrimTop = Color(0xAA101722),
        heroScrimMiddle = Color(0xB3192333),
        heroScrimBottom = Color(0xF0101722),
        continueReadingGradient = listOf(
            Color(0xE6101722), Color(0xB3192333), Color(0x552D3A50)
        ),
        settingsIcon = Color(0xFFC6B58F),
        brandTitle = Color(0xFFE5C783),
        brandSubtitle = Color(0xFFD7BC80),
        greetingTitle = Color(0xFFFFF8E9),
        greetingBody = Color(0xFFE2D9C4),
        continueTitle = Color(0xFFFFF6E4),
        continueSubtitle = Color(0xFFE9DDBF)
    )
    AppTheme.AMOLED_BLACK -> ThemeArtworkTokens(
        heroGradientStart = Color(0xFF090D0B),
        heroGradientEnd = Color(0xFF000000),
        heroScrimTop = Color(0xAA000000),
        heroScrimMiddle = Color(0xB3090D0B),
        heroScrimBottom = Color(0xF0000000),
        continueReadingGradient = listOf(
            Color(0xE6000000), Color(0xB3090D0B), Color(0x55151B17)
        ),
        settingsIcon = Color(0xFFD2B779),
        brandTitle = Color(0xFFE5C783),
        brandSubtitle = Color(0xFFD7BC80),
        greetingTitle = Color(0xFFFFF8E9),
        greetingBody = Color(0xFFE2D9C4),
        continueTitle = Color(0xFFFFF6E4),
        continueSubtitle = Color(0xFFE9DDBF)
    )
}
