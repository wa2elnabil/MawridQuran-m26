package com.mawrid.quran.ui.theme

import androidx.annotation.DrawableRes
import com.mawrid.quran.R
import com.mawrid.quran.domain.model.AppTheme

/**
 * Central artwork selection for theme-aware screens.
 * The walnut artwork belongs to Manuscript; the other themes use their
 * normal theme backgrounds until dedicated artwork is designed.
 */
@DrawableRes
fun surahListArtwork(theme: AppTheme, landscape: Boolean): Int? =
    if (theme == AppTheme.MANUSCRIPT) {
        if (landscape) {
            R.drawable.mawrid_surah_list_landscape_brown
        } else {
            R.drawable.mawrid_surah_list_portrait_brown
        }
    } else {
        null
    }

@DrawableRes
fun homeHeroArtwork(theme: AppTheme): Int =
    if (theme == AppTheme.MANUSCRIPT) R.drawable.mawrid_home_hero_brown
    else R.drawable.mawrid_home_hero

@DrawableRes
fun homePatternArtwork(theme: AppTheme): Int =
    if (theme == AppTheme.MANUSCRIPT) R.drawable.mawrid_geometric_pattern_brown
    else R.drawable.mawrid_geometric_pattern

@DrawableRes
fun continueReadingArtwork(theme: AppTheme): Int =
    if (theme == AppTheme.MANUSCRIPT) R.drawable.mawrid_continue_reading_brown
    else R.drawable.mawrid_continue_reading
