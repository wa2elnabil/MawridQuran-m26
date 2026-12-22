package com.mawrid.quran.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mawrid.quran.R
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.screens.reader.JumpSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    onOpenSurah: (surahId: Int, ayah: Int) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val surahs by repository.observeSurahs().collectAsState(initial = emptyList())
    val lastSurah by prefsStore.lastSurah.collectAsState(initial = 1)
    val lastAyah by prefsStore.lastAyah.collectAsState(initial = 1)
    val lastPage by prefsStore.lastPage.collectAsState(initial = 1)
    val language = LocalAppLanguage.current
    val ar = language == "ar"
    var showJump by remember { mutableStateOf(false) }
    val lastName = surahs.firstOrNull { it.id == lastSurah }?.let { if (ar) it.nameAr else it.nameEn } ?: ""

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Default.Search, contentDescription = tr("Search", "بحث")) }
                    IconButton(onClick = { showJump = true }) { Icon(Icons.Default.FormatListNumbered, contentDescription = tr("Go to", "انتقال")) }
                    IconButton(onClick = onOpenBookmarks) { Icon(Icons.Default.Bookmark, contentDescription = stringResource(R.string.bookmarks)) }
                    IconButton(onClick = onOpenDownloads) { Icon(Icons.Default.CloudDownload, contentDescription = stringResource(R.string.downloads)) }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings)) }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                // "Where was I?"
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenSurah(lastSurah, lastAyah) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr("Where was I?", "أين توقفت؟"), style = MaterialTheme.typography.labelLarge)
                        Text(lastName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${tr("Ayah", "آية")} ${num(lastAyah)} · ${tr("Page", "صفحة")} ${num(lastPage)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(tr("Tap to continue", "اضغط للمتابعة"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            item {
                Card(
                    Modifier.fillMaxWidth().clickable(onClick = onOpenSearch),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(tr("Search the Quran or a surah…", "ابحث في القرآن أو عن سورة…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text(tr("Surahs", "السور"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            }
            items(surahs, key = { it.id }) { surah ->
                SurahRow(surah, language) { onOpenSurah(surah.id, 1) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showJump) {
        JumpSheet(repository, surahs, onPick = { s, a -> showJump = false; onOpenSurah(s, a) }, onDismiss = { showJump = false })
    }
}

@Composable
private fun SurahRow(surah: SurahEntity, language: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = num(surah.id), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(36.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (language == "ar") surah.nameAr else surah.nameEn,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "${num(surah.ayahCount)} ${tr("ayahs", "آية")}", style = MaterialTheme.typography.labelSmall)
                Text(text = revelationLabel(surah.revelationType, language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

private fun revelationLabel(type: String, language: String): String {
    val isMeccan = type.contains("Mecc", ignoreCase = true) || type.contains("مك")
    return when {
        language == "ar" && isMeccan -> "مكية"
        language == "ar" -> "مدنية"
        isMeccan -> "Meccan"
        else -> "Medinan"
    }
}
