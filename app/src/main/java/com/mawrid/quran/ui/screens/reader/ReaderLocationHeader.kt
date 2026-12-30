package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.tr

/**
 * Compact, tappable location title for the reader toolbar.
 *
 * One line for the surah name, one for page · juz · hizb.
 * Tap opens the jump sheet (caller wires [onOpenNavigation]).
 * Arabic content is explicitly aligned to the right.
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

    val meta = buildAnnotatedString {
        append(surahName)
        append(" · ")
        append(tr("Page", "صفحة"))
        append('\u00A0')
        withStyle(
            SpanStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        ) {
            append(digits(page, ar))
        }
        append(" · ")
        append(tr("Juz", "جزء"))
        append('\u00A0')
        append(digits(juz, ar))

        if (hizb > 0) {
            append(" · ")
            append(tr("Hizb", "حزب"))
            append('\u00A0')
            append(digits(hizb, ar))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = if (ar) {
            Alignment.End
        } else {
            Alignment.Start
        }
    ) {
        Text(
            text = "قائمة السور",
            modifier = Modifier
                .clickable(
                    role = Role.Button,
                    onClick = onOpenNavigation
                )
                .fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = meta,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}