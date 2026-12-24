package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.tr

/**
 * Tappable reader location title.
 *
 * Shows surah · page · juz · hizb in a single compact block.
 * Tapping opens the jump / navigation sheet (wired by the caller).
 */
@Composable
fun ReaderLocationHeader(
    surahName: String,
    page: Int,
    juz: Int,
    hizb: Int,
    onOpenNavigation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = LocalAppLanguage.current == "ar"

    val meta = buildString {
        append(tr("Page", "صفحة"))
        append(' ')
        append(digits(page, ar))
        append(" · ")
        append(tr("Juz", "جزء"))
        append(' ')
        append(digits(juz, ar))
        if (hizb > 0) {
            append(" · ")
            append(tr("Hizb", "حزب"))
            append(' ')
            append(digits(hizb, ar))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClick = onOpenNavigation
            )
            .padding(end = 4.dp)
    ) {
        Text(
            text = surahName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
