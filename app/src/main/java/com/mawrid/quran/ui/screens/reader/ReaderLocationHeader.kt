package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A single-purpose toolbar link that opens the surah list. */
@Composable
fun ReaderLocationHeader(
    onOpenNavigation: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = "قائمة السور",
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpenNavigation)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}