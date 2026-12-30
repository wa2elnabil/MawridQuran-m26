package com.mawrid.quran.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mawrid.quran.R

/**
 * Transparent Mushaf artwork is layered behind the Quran text.
 * The opening artwork is used only on pages one and two.
 */
@Composable
fun MushafPageFrame(
    modifier: Modifier = Modifier,
    contentInset: androidx.compose.ui.unit.Dp = 20.dp,
    openingPage: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.mawrid_mushaf_page_ornament),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit
        )
        if (openingPage) {
            Image(
                painter = painterResource(R.drawable.mawrid_mushaf_opening_ornament),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.Center,
                contentScale = ContentScale.Fit
            )
        }
        Box(
            Modifier.fillMaxSize().padding(contentInset),
            content = content
        )
    }
}
