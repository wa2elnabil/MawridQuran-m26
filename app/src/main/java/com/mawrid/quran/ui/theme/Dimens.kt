package com.mawrid.quran.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Shared layout tokens for Mawrid.
 * Inspired by the idea of a design system (consistent gutters / radii),
 * not by any other product’s brand colours.
 *
 * Reader mushaf geometry is independent of these values.
 */
object MawridDimens {
    val screenGutter = 16.dp
    val sectionGap = 18.dp
    val cardGap = 10.dp
    val rowGap = 8.dp
    val tightGap = 4.dp

    val cardRadius = 16.dp
    val chipRadius = 12.dp
    val bannerRadius = 12.dp

    /** Minimum comfortable icon-button target. */
    val touchTarget = 48.dp

    /** Compact reader chrome height target (content, not including system bars). */
    val readerChromeContent = 56.dp
}
