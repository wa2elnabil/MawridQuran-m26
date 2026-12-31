@file:androidx.media3.common.util.UnstableApi

package com.mawrid.quran.ui.screens.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.data.audio.AudioStorage
import com.mawrid.quran.data.download.AudioDownloadWorker
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.LocalAppTheme
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.components.MawridArtworkPanel
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private class Job(val key: String, val label: String, val surahs: List<Int>)
private enum class DownloadFilter { ALL, DOWNLOADED, PARTIAL, NOT_DOWNLOADED }

private fun directoryBytes(file: java.io.File): Long =
    if (file.isFile) file.length() else file.listFiles()?.sumOf(::directoryBytes) ?: 0L

private fun formatBytes(bytes: Long, arabic: Boolean): String {
    val (amount, unit) = when {
        bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0 * 1024.0)) to "GB"
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0)) to "MB"
        bytes >= 1024L -> String.format(Locale.US, "%.0f", bytes / 1024.0) to "KB"
        else -> bytes.toString() to if (arabic) "بايت" else "B"
    }
    return if (arabic) "\u2066$amount $unit\u2069" else "$amount $unit"
}

private fun normalizeSearchDigits(value: String): String = buildString(value.length) {
    value.forEach { char ->
        append(
            when (char) {
                in '٠'..'٩' -> ('0'.code + char.code - '٠'.code).toChar()
                in '۰'..'۹' -> ('0'.code + char.code - '۰'.code).toChar()
                else -> char
            }
        )
    }
}

private fun WorkInfo.isActiveDownload(): Boolean =
    state == WorkInfo.State.RUNNING ||
        state == WorkInfo.State.ENQUEUED ||
        state == WorkInfo.State.BLOCKED

/**
 * Per reciter: whole Quran, one juz, or one surah. Progress, pause/resume, delete.
 * Playback prefers the files stored here (chapter file + timings, or per-ayah files).
 */
@OptIn(ExperimentalMaterial3Api::class)
@androidx.media3.common.util.UnstableApi
@Composable
fun DownloadsScreen(
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    audioController: AudioController,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ctx = LocalContext.current
    val ar = LocalAppLanguage.current == "ar"
    val scope = rememberCoroutineScope()
    val wm = remember { WorkManager.getInstance(ctx) }
    val reciterId by prefsStore.reciterId.collectAsStateWithLifecycle(initialValue = Reciter.ALL.first().id)
    val reciter = Reciter.byId(reciterId)

    var surahs by remember { mutableStateOf<List<SurahEntity>>(emptyList()) }
    var juzSurahs by remember { mutableStateOf<Map<Int, List<Int>>>(emptyMap()) }
    var juz by remember { mutableIntStateOf(30) }
    var menu by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(DownloadFilter.ALL) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var deletingLibrary by remember { mutableStateOf(false) }
    var deleteLibraryFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        surahs = repository.getSurahs()
        // a juz contains every surah that has at least one ayah in it
        juzSurahs = try { repository.index().all.groupBy({ it.ayah.juz }, { it.ayah.surahId }).mapValues { it.value.distinct() } } catch (_: Throwable) { emptyMap() }
    }

    val infos by wm.getWorkInfosByTagFlow("dl_${reciter.id}").collectAsStateWithLifecycle(initialValue = emptyList())
    val running = infos.filter { it.isActiveDownload() }
    val surahStatuses = remember(surahs, tick, reciter.id) {
        surahs.associate { s -> s.id to AudioStorage.status(ctx, reciter, s.id, s.ayahCount) }
    }
    val downloadedCount = surahStatuses.values.count { it == AudioStorage.Status.DOWNLOADED }
    val partialCount = surahStatuses.values.count { it == AudioStorage.Status.PARTIAL }
    val storageBytes = remember(tick, reciter.id) {
        directoryBytes(java.io.File(AudioStorage.root(ctx), reciter.id)) +
            directoryBytes(java.io.File(ctx.filesDir, "timings/${reciter.id}"))
    }
    val visibleSurahs = remember(surahs, surahStatuses, searchQuery, filter, ar) {
        surahs.filter { s ->
            val status = surahStatuses[s.id] ?: AudioStorage.Status.NONE
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.DOWNLOADED -> status == AudioStorage.Status.DOWNLOADED
                DownloadFilter.PARTIAL -> status == AudioStorage.Status.PARTIAL
                DownloadFilter.NOT_DOWNLOADED -> status == AudioStorage.Status.NONE
            }
            val q = normalizeSearchDigits(searchQuery.trim())
            val matchesQuery = q.isEmpty() || s.id.toString().contains(q) ||
                s.nameEn.contains(searchQuery.trim(), ignoreCase = true) ||
                s.nameAr.contains(searchQuery.trim(), ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }
    LaunchedEffect(running.isNotEmpty()) {
        if (running.isEmpty()) {
            // Refresh file-backed status and storage totals after the final job exits.
            tick++
        } else {
            while (true) {
                delay(1200)
                tick++
            }
        }
    }

    fun start(job: Job) {
        if (deletingLibrary) return
        val req = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(AudioDownloadWorker.input(reciter.id, job.surahs))
            .addTag("dl_${reciter.id}").addTag("job_${job.key}")
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniqueWork("dl_${reciter.id}_${job.key}", ExistingWorkPolicy.KEEP, req)
    }
    fun pause(job: Job) {
        if (deletingLibrary) return
        wm.cancelUniqueWork("dl_${reciter.id}_${job.key}")
    }

    val jobs = remember(surahs, juz, juzSurahs) {
        listOf(
            Job("all", "all", surahs.map { it.id }),
            Job("juz$juz", "juz", juzSurahs[juz].orEmpty())
        )
    }

    fun surahsForWork(work: WorkInfo): Set<Int> {
        val key = work.tags.firstOrNull { it.startsWith("job_") }?.removePrefix("job_") ?: return emptySet()
        return when {
            key == "all" -> surahs.map { it.id }.toSet()
            key.startsWith("juz") -> juzSurahs[key.removePrefix("juz").toIntOrNull() ?: 0].orEmpty().toSet()
            key.startsWith("s") -> key.removePrefix("s").toIntOrNull()?.let(::setOf).orEmpty()
            else -> emptySet()
        }
    }

    fun hasConflictingWork(job: Job): Boolean =
        running.any { work ->
            val key = work.tags.firstOrNull { it.startsWith("job_") }?.removePrefix("job_")
            key != job.key && surahsForWork(work).any { it in job.surahs }
        }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(tr("Delete offline library?", "حذف المكتبة دون اتصال؟")) },
            text = { Text(tr("All downloaded and partial audio for this reciter will be removed. This cannot be undone.", "سيتم حذف كل الملفات الصوتية المكتملة والجزئية لهذا القارئ. لا يمكن التراجع عن ذلك.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    deletingLibrary = true
                    deleteLibraryFailed = false
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            wm.cancelAllWorkByTag("dl_${reciter.id}").result.get()
                            var stopped = false
                            for (attempt in 0 until 240) {
                                val remaining = wm.getWorkInfosByTag("dl_${reciter.id}").get()
                                if (remaining.none { it.isActiveDownload() }) {
                                    stopped = true
                                    break
                                }
                                delay(250)
                            }
                            if (stopped) {
                                delay(750)
                                AudioStorage.deleteReciter(ctx, reciter.id)
                            }
                            stopped
                        }
                        deletingLibrary = false
                        deleteLibraryFailed = !deleted
                        if (deleted) tick++
                    }
                }) { Text(tr("Delete", "حذف"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text(tr("Cancel", "إلغاء")) }
            }
        )
    }

    Scaffold(
        topBar = {
            MawridTopAppBar(
                title = { Text(tr("Downloads", "التنزيلات")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = tr("Settings", "الإعدادات")) }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                MawridHeroBanner(
                    title = tr("Listen offline", "استمع دون اتصال"),
                    subtitle = tr(
                        "Keep your favourite recitations available without internet.",
                        "احتفظ بتلاواتك المفضلة للاستماع إليها دون إنترنت."
                    ),
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }
            if (surahs.isNotEmpty() && downloadedCount == 0 && partialCount == 0 && running.isEmpty()) {
                item(key = "downloads_empty_artwork") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MawridArtworkPanel(
                            imageRes = if (LocalAppTheme.current == AppTheme.MADINAH_CREAM)
                                R.drawable.mawrid_empty_downloads_brown
                            else R.drawable.mawrid_empty_downloads,
                            contentDescription = tr("Offline audio downloads illustration", "رسم توضيحي لتنزيلات الصوت"),
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                            height = 144.dp
                        )
                        Text(
                            tr("No audio downloaded yet", "لم يتم تنزيل أي تلاوة بعد"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
            item(key = "downloads_divider_03") {
                MawridArtworkDivider(R.drawable.mawrid_divider_03, height = 42.dp)
            }
            item {
                ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { if (!deletingLibrary) menu = it }) {
                    OutlinedTextField(
                        value = if (ar) reciter.nameAr else reciter.nameEn, onValueChange = {}, readOnly = true,
                        label = { Text(tr("Reciter", "القارئ")) }, singleLine = true,
                        enabled = !deletingLibrary,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Reciter.ALL.forEach { r ->
                            DropdownMenuItem(enabled = !deletingLibrary, text = { Text(if (ar) r.nameAr else r.nameEn) }, onClick = { scope.launch { prefsStore.setReciterId(r.id) }; menu = false })
                        }
                    }
                }
            }
            item {
                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Offline library", "المكتبة دون اتصال"), style = MaterialTheme.typography.titleMedium)
                            Text(formatBytes(storageBytes, ar), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { if (surahs.isEmpty()) 0f else downloadedCount.toFloat() / surahs.size },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${num(downloadedCount)} / ${num(surahs.size)} ${tr("surahs ready", "سورة جاهزة")}", style = MaterialTheme.typography.labelMedium)
                            Text("${num(partialCount)} ${tr("incomplete", "غير مكتملة")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
            if (running.isNotEmpty()) {
                item(key = "active_downloads") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Active downloads", "التنزيلات الجارية"), style = MaterialTheme.typography.titleMedium)
                        running.forEach { work ->
                            val tag = work.tags.firstOrNull { it.startsWith("job_") } ?: ""
                            val key = tag.removePrefix("job_")
                            val pct = work.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0).coerceIn(0, 100)
                            val currentSurah = work.progress.getInt(AudioDownloadWorker.KEY_SURAH, 0)
                            val currentPercent = work.progress.getInt(AudioDownloadWorker.KEY_CURRENT_PERCENT, 0).coerceIn(0, 100)
                            val done = work.progress.getInt(AudioDownloadWorker.KEY_DONE, 0)
                            val workSurahs = when {
                                key == "all" -> surahs.map { it.id }
                                key.startsWith("juz") -> juzSurahs[key.removePrefix("juz").toIntOrNull() ?: 0].orEmpty()
                                key.startsWith("s") -> listOfNotNull(key.removePrefix("s").toIntOrNull())
                                else -> emptyList()
                            }
                            val total = work.progress.getInt(AudioDownloadWorker.KEY_TOTAL, workSurahs.size)
                            val title = when {
                                key == "all" -> tr("Whole Quran", "القرآن كاملًا")
                                key.startsWith("juz") -> tr("Juz", "الجزء") + " " + num(key.removePrefix("juz").toIntOrNull() ?: 0)
                                key.startsWith("s") -> tr("Surah", "سورة") + " " + num(key.removePrefix("s").toIntOrNull() ?: 0)
                                else -> tr("Audio download", "تنزيل صوتي")
                            }
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(title, style = MaterialTheme.typography.titleSmall)
                                        Text("${num(pct)}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (work.state == WorkInfo.State.ENQUEUED || work.state == WorkInfo.State.BLOCKED) {
                                        Text(
                                            if (work.state == WorkInfo.State.BLOCKED)
                                                tr("Waiting for a prerequisite", "بانتظار اكتمال مهمة سابقة")
                                            else tr("Queued · waiting to start", "في قائمة الانتظار · بانتظار البدء"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            buildString {
                                                append("${num(done)}/${num(total)}")
                                                if (currentSurah in 1..114) append(" · ${tr("Surah", "سورة")} ${num(currentSurah)} · ${num(currentPercent)}%")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(onClick = { if (key.isNotBlank()) wm.cancelUniqueWork("dl_${reciter.id}_$key") }) {
                                            Text(tr("Pause", "إيقاف مؤقت"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(tr("Download", "تنزيل"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr(
                        "Download the whole Quran, any juz (1–30), or a single surah. A juz is stored as full surah files (edge surahs may span two juz).",
                        "نزّل القرآن كاملًا أو أي جزء (١–٣٠) أو سورة. الجزء يُحفظ كسور كاملة (قد تمتد بعض السور على جزأين)."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                JobCard(tr("Whole Quran", "القرآن كاملًا"), jobs[0], infos, surahStatuses, ::start, ::pause, enabled = !deletingLibrary, canStart = !hasConflictingWork(jobs[0]))
            }
            item {
                Text(
                    tr("Choose a juz (1–30)", "اختر جزءًا (١–٣٠)"),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
                Text(
                    tr("Selected juz", "الجزء المحدد") + ": " + num(juz) +
                        " · " + num(juzSurahs[juz].orEmpty().size) + " " + tr("surahs", "سور"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            item {
                // Six fixed rows of five: every juz is visible without horizontal scrolling.
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0 until 6).forEach { rowIndex ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            (1..5).forEach { columnIndex ->
                                val j = rowIndex * 5 + columnIndex
                                FilterChip(
                                    selected = juz == j,
                                    onClick = { juz = j },
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Box(
                                            Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) { Text(num(j)) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            item {
                JobCard(
                    tr("Download juz", "تنزيل الجزء") + " " + num(juz),
                    jobs[1],
                    infos,
                    surahStatuses,
                    ::start,
                    ::pause,
                    enabled = !deletingLibrary,
                    canStart = !hasConflictingWork(jobs[1])
                )
            }
            item {
                Text(tr("Manage surahs", "إدارة السور"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    singleLine = true,
                    label = { Text(tr("Search surahs", "ابحث عن سورة")) },
                    placeholder = { Text(tr("Name or number", "الاسم أو الرقم")) }
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = filter == DownloadFilter.ALL, onClick = { filter = DownloadFilter.ALL }, label = { Text(tr("All", "الكل")) })
                    FilterChip(selected = filter == DownloadFilter.DOWNLOADED, onClick = { filter = DownloadFilter.DOWNLOADED }, label = { Text(tr("Downloaded", "منزّلة")) })
                    FilterChip(selected = filter == DownloadFilter.PARTIAL, onClick = { filter = DownloadFilter.PARTIAL }, label = { Text(tr("Partial", "جزئية")) })
                    FilterChip(selected = filter == DownloadFilter.NOT_DOWNLOADED, onClick = { filter = DownloadFilter.NOT_DOWNLOADED }, label = { Text(tr("Not downloaded", "غير منزّلة")) })
                }
                Text("${num(visibleSurahs.size)} ${tr("surahs", "سورة")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (visibleSurahs.isEmpty()) {
                item { Text(tr("No surahs match this search or filter.", "لا توجد سور تطابق البحث أو التصفية."), modifier = Modifier.padding(vertical = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(visibleSurahs, key = { it.id }) { s ->
                if (tick < 0) return@items
                val st = surahStatuses[s.id] ?: AudioStorage.Status.NONE
                val job = Job("s${s.id}", "s", listOf(s.id))
                val jobHistory = infos.firstOrNull { it.tags.contains("job_${job.key}") }
                val info = infos.firstOrNull { it.tags.contains("job_${job.key}") && it.isActiveDownload() }
                val interrupted = info == null && (jobHistory?.state == WorkInfo.State.CANCELLED || jobHistory?.state == WorkInfo.State.FAILED)
                val aggregateWork = running.firstOrNull { work ->
                    val workKey = work.tags.firstOrNull { it.startsWith("job_") }?.removePrefix("job_")
                    when {
                        workKey == "all" -> true
                        workKey?.startsWith("juz") == true ->
                            s.id in juzSurahs[workKey.removePrefix("juz").toIntOrNull() ?: 0].orEmpty()
                        else -> false
                    }
                }
                val inAggregate = aggregateWork != null
                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(num(s.id), Modifier.width(34.dp), color = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(if (ar) s.nameAr else s.nameEn, style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    info != null -> "${num(info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0))}%"
                                    st == AudioStorage.Status.DOWNLOADED -> tr("Downloaded — plays offline", "منزّلة — تعمل دون إنترنت")
                                    aggregateWork != null && aggregateWork.progress.getInt(AudioDownloadWorker.KEY_SURAH, 0) == s.id ->
                                        "${num(aggregateWork.progress.getInt(AudioDownloadWorker.KEY_CURRENT_PERCENT, 0))}% · ${tr("Downloading", "جارٍ التنزيل")}"
                                    inAggregate -> tr("Queued in download", "في قائمة التنزيل")
                                    interrupted && st == AudioStorage.Status.PARTIAL -> tr("Interrupted · partial files kept", "توقف التنزيل · الملفات الجزئية محفوظة")
                                    st == AudioStorage.Status.PARTIAL -> tr("Partial", "جزئية")
                                    else -> ""
                                },
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary
                            )
                            if (info != null) LinearProgressIndicator(progress = { info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0) / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        when {
                            info != null -> OutlinedButton(onClick = { pause(job) }, enabled = !deletingLibrary) { Text(tr("Pause", "إيقاف")) }
                            inAggregate -> Text(tr("Queued", "بالانتظار"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            st == AudioStorage.Status.DOWNLOADED -> {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { AudioStorage.delete(ctx, reciter.id, s.id); tick++ }, enabled = !deletingLibrary) { Icon(Icons.Default.Delete, contentDescription = tr("Delete", "حذف")) }
                            }
                            else -> {
                                IconButton(onClick = { start(job) }, enabled = !deletingLibrary) { Icon(Icons.Default.CloudDownload, contentDescription = tr("Download", "تنزيل")) }
                                if (st == AudioStorage.Status.PARTIAL) IconButton(onClick = { AudioStorage.delete(ctx, reciter.id, s.id); tick++ }) { Icon(Icons.Default.Delete, contentDescription = tr("Delete", "حذف")) }
                            }
                        }
                    }
                }
            }
            if (deletingLibrary) {
                item(key = "deleting_offline_library") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(tr("Stopping downloads and removing offline files…", "جارٍ إيقاف التنزيلات وحذف الملفات…"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (deleteLibraryFailed) {
                item(key = "delete_library_failed") {
                    Text(
                        tr("Downloads did not stop in time. No files were deleted; try again.", "لم تتوقف التنزيلات في الوقت المحدد. لم تُحذف أي ملفات؛ حاول مجددًا."),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            item {
                OutlinedButton(onClick = { confirmDeleteAll = true }, enabled = !deletingLibrary, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(tr("Delete all offline audio", "حذف كل الملفات الصوتية"))
                }
            }
        }
        }
    }

@Composable
private fun JobCard(
    title: String,
    job: Job,
    infos: List<WorkInfo>,
    statuses: Map<Int, AudioStorage.Status>,
    onStart: (Job) -> Unit,
    onPause: (Job) -> Unit,
    enabled: Boolean,
    canStart: Boolean
) {
    val jobInfos = infos.filter { it.tags.contains("job_${job.key}") }
    val info = jobInfos.firstOrNull { it.isActiveDownload() }
    val available = job.surahs.count { statuses[it] == AudioStorage.Status.DOWNLOADED }
    val partial = job.surahs.count { statuses[it] == AudioStorage.Status.PARTIAL }
    val complete = job.surahs.isNotEmpty() && available == job.surahs.size
    // Resume is a file-state decision: WorkManager history may contain older cancelled runs.
    val resumable = info == null && (available > 0 || partial > 0) && !complete
    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$title · ${job.surahs.size} ${tr("surahs", "سورة")}", style = MaterialTheme.typography.titleMedium)
            if (info != null) {
                val pct = info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0).coerceIn(0, 100)
                val done = info.progress.getInt(AudioDownloadWorker.KEY_DONE, 0)
                val currentSurah = info.progress.getInt(AudioDownloadWorker.KEY_SURAH, 0)
                val currentPercent = info.progress.getInt(AudioDownloadWorker.KEY_CURRENT_PERCENT, 0).coerceIn(0, 100)
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                Text(
                    "${num(pct)}% · ${num(done)}/${num(job.surahs.size)}" +
                        if (currentSurah in 1..114) " · ${tr("Surah", "سورة")} ${num(currentSurah)} · ${num(currentPercent)}%" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { onPause(job) }, enabled = enabled) { Text(tr("Pause", "إيقاف مؤقت")) }
            } else {
                if (resumable) {
                    Text(
                        tr("Interrupted · downloaded files are kept", "توقف التنزيل · الملفات المكتملة محفوظة"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else if (available > 0 || partial > 0) {
                    Text(
                        "${num(available)} ${tr("ready", "جاهزة")} · ${num(partial)} ${tr("partial", "جزئية")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!canStart && info == null) {
                    Text(
                        tr("Another download already includes one or more of these surahs.", "هناك تنزيل آخر يتضمن سورة واحدة أو أكثر من هذه السور."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Button(
                    onClick = { onStart(job) },
                    enabled = enabled && canStart && !complete && job.surahs.isNotEmpty()
                ) {
                    Text(
                        when {
                            complete -> tr("Downloaded", "مكتمل")
                            resumable -> tr("Resume", "استئناف")
                            else -> tr("Download", "تنزيل")
                        }
                    )
                }
            }
        }
    }
}
