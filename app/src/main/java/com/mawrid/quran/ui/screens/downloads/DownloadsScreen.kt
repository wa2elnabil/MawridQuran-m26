@file:androidx.media3.common.util.UnstableApi

package com.mawrid.quran.ui.screens.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.mawrid.quran.ui.components.FloralBackdrop
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.components.MawridArtworkPanel
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class Job(val key: String, val label: String, val surahs: List<Int>)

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
    val paused = remember { mutableStateOf<Map<String, Job>>(emptyMap()) }

    LaunchedEffect(Unit) {
        surahs = repository.getSurahs()
        // a juz contains every surah that has at least one ayah in it
        juzSurahs = try { repository.index().all.groupBy({ it.ayah.juz }, { it.ayah.surahId }).mapValues { it.value.distinct() } } catch (_: Throwable) { emptyMap() }
    }

    val infos by wm.getWorkInfosByTagFlow("dl_${reciter.id}").collectAsStateWithLifecycle(initialValue = emptyList())
    val running = infos.filter { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
    val downloadedCount = remember(surahs, tick, reciter.id) {
        surahs.count {
            AudioStorage.status(ctx, reciter, it.id, it.ayahCount) ==
                AudioStorage.Status.DOWNLOADED
        }
    }
    LaunchedEffect(running.size) {
        while (true) { delay(1000); tick++ ; if (running.isEmpty()) break }
    }

    fun start(job: Job) {
        paused.value = paused.value - job.key
        val req = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(AudioDownloadWorker.input(reciter.id, job.surahs))
            .addTag("dl_${reciter.id}").addTag("job_${job.key}")
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniqueWork("dl_${reciter.id}_${job.key}", ExistingWorkPolicy.KEEP, req)
    }
    fun pause(job: Job) {
        paused.value = paused.value + (job.key to job)
        wm.cancelUniqueWork("dl_${reciter.id}_${job.key}")
    }

    val jobs = remember(surahs, juz, juzSurahs) {
        listOf(
            Job("all", "all", surahs.map { it.id }),
            Job("juz$juz", "juz", juzSurahs[juz].orEmpty())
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
                FloralBackdrop(Modifier.fillMaxSize()) {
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
            if (surahs.isNotEmpty() && downloadedCount == 0) {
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
                ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = it }) {
                    OutlinedTextField(
                        value = if (ar) reciter.nameAr else reciter.nameEn, onValueChange = {}, readOnly = true,
                        label = { Text(tr("Reciter", "القارئ")) }, singleLine = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Reciter.ALL.forEach { r ->
                            DropdownMenuItem(text = { Text(if (ar) r.nameAr else r.nameEn) }, onClick = { scope.launch { prefsStore.setReciterId(r.id) }; menu = false })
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
                JobCard(tr("Whole Quran", "القرآن كاملًا"), jobs[0], infos, paused.value, ::start, ::pause)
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
                // Two rows of juz chips — all 30 always reachable without missing any.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..15).forEach { j ->
                            FilterChip(
                                selected = juz == j,
                                onClick = { juz = j },
                                label = { Text(num(j)) }
                            )
                        }
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (16..30).forEach { j ->
                            FilterChip(
                                selected = juz == j,
                                onClick = { juz = j },
                                label = { Text(num(j)) }
                            )
                        }
                    }
                }
            }
            item {
                JobCard(
                    tr("Download juz", "تنزيل الجزء") + " " + num(juz),
                    jobs[1],
                    infos,
                    paused.value,
                    ::start,
                    ::pause
                )
            }
            item { Text(tr("Surahs", "السور"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            items(surahs, key = { it.id }) { s ->
                if (tick < 0) return@items
                val st = AudioStorage.status(ctx, reciter, s.id, s.ayahCount)
                val job = Job("s${s.id}", "s", listOf(s.id))
                val info = infos.firstOrNull { it.tags.contains("job_${job.key}") && it.state != WorkInfo.State.SUCCEEDED && it.state != WorkInfo.State.CANCELLED && it.state != WorkInfo.State.FAILED }
                val inAggregate = running.any { w -> w.tags.contains("job_all") || w.tags.any { it.startsWith("job_juz") } }
                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(num(s.id), Modifier.width(34.dp), color = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(if (ar) s.nameAr else s.nameEn, style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    info != null -> "${num(info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0))}%"
                                    st == AudioStorage.Status.DOWNLOADED -> tr("Downloaded — plays offline", "منزّلة — تعمل دون إنترنت")
                                    st == AudioStorage.Status.PARTIAL -> tr("Partial", "جزئية")
                                    inAggregate -> tr("In a running download", "ضمن تنزيل جارٍ")
                                    else -> ""
                                },
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary
                            )
                            if (info != null) LinearProgressIndicator(progress = { info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0) / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        when {
                            info != null -> OutlinedButton(onClick = { pause(job) }) { Text(tr("Pause", "إيقاف")) }
                            st == AudioStorage.Status.DOWNLOADED -> {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { AudioStorage.delete(ctx, reciter.id, s.id); tick++ }) { Icon(Icons.Default.Delete, contentDescription = tr("Delete", "حذف")) }
                            }
                            else -> {
                                IconButton(onClick = { start(job) }) { Icon(Icons.Default.CloudDownload, contentDescription = tr("Download", "تنزيل")) }
                                if (st == AudioStorage.Status.PARTIAL) IconButton(onClick = { AudioStorage.delete(ctx, reciter.id, s.id); tick++ }) { Icon(Icons.Default.Delete, contentDescription = tr("Delete", "حذف")) }
                            }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { AudioStorage.deleteReciter(ctx, reciter.id); tick++ }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(tr("Delete everything for this reciter", "حذف كل ما يخص هذا القارئ"))
                }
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
    paused: Map<String, Job>,
    onStart: (Job) -> Unit,
    onPause: (Job) -> Unit
) {
    val info = infos.firstOrNull { it.tags.contains("job_${job.key}") && (it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED) }
    val isPaused = paused.containsKey(job.key)
    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$title · ${job.surahs.size} ${tr("surahs", "سورة")}", style = MaterialTheme.typography.titleMedium)
            if (info != null) {
                val pct = info.progress.getInt(AudioDownloadWorker.KEY_PERCENT, 0)
                val done = info.progress.getInt(AudioDownloadWorker.KEY_DONE, 0)
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                Text("$pct% · $done/${job.surahs.size}", style = MaterialTheme.typography.labelSmall)
                OutlinedButton(onClick = { onPause(job) }) { Text(tr("Pause", "إيقاف مؤقت")) }
            } else {
                Button(onClick = { onStart(job) }, enabled = job.surahs.isNotEmpty()) {
                    Text(if (isPaused) tr("Resume", "استئناف") else tr("Download", "تنزيل"))
                }
            }
        }
    }
}
