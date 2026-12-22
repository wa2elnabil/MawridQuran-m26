package com.mawrid.quran.ui.screens.bookmarks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mawrid.quran.R
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.launch

/** Bookmarks and private notes, grouped by surah, each with its colour. Tap to open that exact ayah. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    repository: QuranRepository,
    onOpenAyah: (surahId: Int, ayah: Int) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val bookmarks by repository.observeBookmarks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val ar = LocalAppLanguage.current == "ar"
    var surahs by remember { mutableStateOf<Map<Int, SurahEntity>>(emptyMap()) }
    LaunchedEffect(Unit) { surahs = repository.getSurahs().associateBy { it.id } }
    val grouped = remember(bookmarks) { bookmarks.groupBy { it.surahId }.toSortedMap() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.bookmarks)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = tr("Settings", "الإعدادات")) }
                }
            )
        }
    ) { padding ->
        if (bookmarks.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.no_bookmarks), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                grouped.forEach { (sid, list) ->
                    item(key = "h$sid") {
                        Text(
                            "${num(sid)} · " + (surahs[sid]?.let { if (ar) it.nameAr else it.nameEn } ?: ""),
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    list.sortedBy { it.ayahNumber }.forEach { bm ->
                        item(key = "b${bm.id}") {
                            Card(Modifier.fillMaxWidth().clickable { onOpenAyah(bm.surahId, bm.ayahNumber) }) {
                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(BookmarkColors[bm.color.coerceIn(0, BookmarkColors.lastIndex)]))
                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                        Text("${num(bm.surahId)}:${num(bm.ayahNumber)}", style = MaterialTheme.typography.titleMedium)
                                        if (bm.note.isNotBlank()) Text(bm.note, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(onClick = { scope.launch { repository.removeBookmark(bm.surahId, bm.ayahNumber) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
