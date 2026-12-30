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

/** Persistent reading position pinned to the actual bottom-end of the reader. */
@Composable
fun ReaderLocationFooter(
    surahName: String,
    juz: Int,
    hizb: Int,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val arabicDigits = "٠١٢٣٤٥٦٧٨٩"
    fun arabicNumber(value: Int): String =
        value.toString().map { char ->
            if (char in '0'..'9') arabicDigits[char - '0'] else char
        }.joinToString("")

    val number: (Int) -> String = if (isArabic) ::arabicNumber else { it -> it.toString() }
    val juzLabel = if (isArabic) "جزء" else "Juz"
    val hizbLabel = if (isArabic) "حزب" else "Hizb"

    Text(
        text = "$surahName • $juzLabel ${number(juz)} • $hizbLabel ${number(hizb)}",
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
        textAlign = if (isArabic) TextAlign.End else TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
