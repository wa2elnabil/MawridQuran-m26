package com.mawrid.quran.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/**
 * Basmala slot — **no banner / frame**.
 * Caller supplies the glyph content only; this is a plain centered container
 * so the basmala is not enclosed in a decorative box.
 */
@Composable
fun BasmalaOrnament(
    palette: MushafOrnamentPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    // palette kept for call-site compatibility; intentionally unused (no banner).
    @Suppress("UNUSED_PARAMETER")
    val unused = palette

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
        content = content
    )
}
