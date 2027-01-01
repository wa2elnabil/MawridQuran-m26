package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.tr

@Composable
internal fun SurahPickerDialog(
    surahs: List<SurahEntity>,
    selectedSurahId: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val ar = LocalAppLanguage.current == "ar"
    var query by remember { mutableStateOf("") }
    val filtered = remember(surahs, query) {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) surahs
        else surahs.filter { surah ->
            surah.id.toString().contains(normalized) ||
                digits(surah.id, true).contains(query.trim()) ||
                surah.nameAr.contains(query.trim(), ignoreCase = true) ||
                surah.nameEn.contains(normalized, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Choose a Surah", "اختر سورة")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(tr("Search by name or number", "ابحث بالاسم أو الرقم")) }
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { it.id }) { surah ->
                        val title = if (ar) surah.nameAr else surah.nameEn
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(surah.id) }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                digits(surah.id, ar),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${digits(surah.ayahCount, ar)} ${tr("ayahs", "آية")} · " +
                                        if (surah.revelationType.equals("Meccan", true))
                                            tr("Meccan", "مكية") else tr("Medinan", "مدنية"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (surah.id == selectedSurahId) {
                                Text(
                                    tr("Selected", "محددة"),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    Text(
                        tr("No matching Surah", "لا توجد سورة مطابقة"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "إلغاء"))
            }
        }
    )
}
