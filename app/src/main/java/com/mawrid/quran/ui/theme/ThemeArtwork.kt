package com.mawrid.quran.ui.theme

import androidx.annotation.DrawableRes
import com.mawrid.quran.R
import com.mawrid.quran.domain.model.AppTheme

/** Central artwork selection for theme-aware home screens. */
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
