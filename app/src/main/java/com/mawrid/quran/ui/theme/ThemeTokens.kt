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
    AppTheme.GARDEN_NIGHT -> ThemeArtworkTokens(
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
    AppTheme.MIDNIGHT -> ThemeArtworkTokens(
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
    AppTheme.OBSIDIAN -> ThemeArtworkTokens(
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


/**
 * Row styling for the Surah navigation list. Kept separate from Material
 * surfaces so the list remains legible over decorative artwork and across
 * all four themes.
 */
data class SurahListRowTokens(
    val container: Color,
    val border: Color,
    val number: Color,
    val title: Color,
    val subtitle: Color
)

fun surahListRowTokens(theme: AppTheme): SurahListRowTokens = when (theme) {
    AppTheme.MANUSCRIPT -> SurahListRowTokens(
        container = Color(0x990B0805),
        border = Color(0x66D0AD70),
        number = Color(0xFFFFE4B3),
        title = Color(0xFFFFF8EB),
        subtitle = Color(0xFFE2C99A)
    )
    AppTheme.GARDEN_NIGHT -> SurahListRowTokens(
        container = Color(0xCC142820),
        border = Color(0x776F987D),
        number = Color(0xFFE2C58A),
        title = Color(0xFFF0F4ED),
        subtitle = Color(0xFFB8C8BB)
    )
    AppTheme.MIDNIGHT -> SurahListRowTokens(
        container = Color(0xCC192333),
        border = Color(0x77687B96),
        number = Color(0xFFE0CCA0),
        title = Color(0xFFF0F3F9),
        subtitle = Color(0xFFB7C4D6)
    )
    AppTheme.OBSIDIAN -> SurahListRowTokens(
        container = Color(0xE6090D0B),
        border = Color(0x776B765F),
        number = Color(0xFFE0C27C),
        title = Color(0xFFF1F2EE),
        subtitle = Color(0xFFB3BDB5)
    )
}
