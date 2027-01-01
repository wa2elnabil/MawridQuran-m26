package com.mawrid.quran.ui.theme

import androidx.annotation.DrawableRes
import com.mawrid.quran.R
import com.mawrid.quran.domain.model.AppTheme

/**
 * Resolves artwork assets independently from screen layout code.
 * Add theme-specific variants here rather than branching on themes in each screen.
 */
@DrawableRes
fun surahListArtwork(
    theme: AppTheme,
    landscape: Boolean
): Int? = when (theme) {
    AppTheme.MADINAH_CREAM -> if (landscape) {
        R.drawable.mawrid_surah_list_landscape_brown
    } else {
        R.drawable.mawrid_surah_list_portrait_brown
    }
    // Other themes currently have no matching Surah-list artwork.
    // Returning null lets the screen use its normal theme background.
    AppTheme.CLASSIC_WHITE,
    AppTheme.SEPIA,
    AppTheme.EMERALD_NIGHT,
    AppTheme.SLATE_DARK,
    AppTheme.AMOLED_BLACK -> null
}
