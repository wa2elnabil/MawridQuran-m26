package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mawrid.quran.R
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.resources.ResourceDownloadWorker
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.screens.reader.TajweedLegendDialog
import kotlinx.coroutines.launch

private const val WORK_WORDS = "res_words"
private fun workTrans(id: Int) = "res_trans_$id"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefsStore: UserPrefsStore,
    repository: QuranRepository,
    madinahPack: MadinahPack,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val language by prefsStore.language.collectAsState(initial = "ar")
    val theme by prefsStore.theme.collectAsState(initial = AppTheme.MADINAH_CREAM)
    val mode by prefsStore.readerMode.collectAsState(initial = ReaderMode.MUSHAF_PAGE)
    val bulk by madinahPack.bulkProgress.collectAsState()
    val tajweed by prefsStore.tajweedEnabled.collectAsState(initial = true)
    val keepOn by prefsStore.keepScreenOn.collectAsState(initial = false)
    val translationOn by prefsStore.translationOn.collectAsState(initial = false)
    val translationId by prefsStore.translationId.collectAsState(initial = UserPrefsStore.DEFAULT_TRANSLATION)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val wm = remember { WorkManager.getInstance(ctx) }
    var legend by remember { mutableStateOf(false) }

    var wordSurahs by remember { mutableIntStateOf(0) }
    var transSurahs by remember { mutableIntStateOf(0) }
    val wordsWork by wm.getWorkInfosForUniqueWorkFlow(WORK_WORDS).collectAsState(initial = emptyList())
    val transWork by wm.getWorkInfosForUniqueWorkFlow(workTrans(translationId)).collectAsState(initial = emptyList())
    LaunchedEffect(wordsWork, transWork, translationId) {
        wordSurahs = repository.wordSurahCount()
        transSurahs = repository.translationSurahCount(translationId)
    }

    fun enqueue(name: String, kind: String, id: Int = 0) {
        val req = OneTimeWorkRequestBuilder<ResourceDownloadWorker>()
            .setInputData(ResourceDownloadWorker.input(kind, id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, req)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SectionTitle(stringResource(R.string.language))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = language == "en", onClick = { scope.launch { prefsStore.setLanguage("en") } }, label = { Text("English") })
                FilterChip(selected = language == "ar", onClick = { scope.launch { prefsStore.setLanguage("ar") } }, label = { Text("العربية") })
            }

            Gap()
            SectionTitle(tr("Mushaf", "المصحف"))
            ReaderMode.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { prefsStore.setReaderMode(m) } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == m, onClick = { scope.launch { prefsStore.setReaderMode(m) } })
                    Text(
                        when (m) {
                            ReaderMode.MUSHAF_PAGE -> tr("Madinah 15-line pages", "مصحف المدينة ١٥ سطرًا")
                            ReaderMode.AYAH_SCROLL -> tr("Ayah list", "قائمة الآيات")
                        }
                    )
                }
            }
            Text(
                tr(
                    "Switching keeps your position. The 15-line page always fits the screen; text size applies to the ayah list.",
                    "التبديل يحافظ على موضعك. صفحة ١٥ سطرًا تُلائم الشاشة دائمًا؛ حجم الخط يخص قائمة الآيات."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()
            SectionTitle(tr("Madinah page rendering", "عرض صفحات المصحف"))
            Text(
                tr(
                    "QPC V4 page layout with Tajweed-coloured page fonts. Page metadata is cached locally; the required page font is downloaded on demand. Downloaded pages remain available offline. If a page pack is unavailable, the reader uses the Unicode Uthmani fallback.",
                    "تخطيط صفحات QPC V4 بخطوط ملوّنة بأحكام التجويد. تُحفظ بيانات الصفحات محليًا ويُنزل خط الصفحة عند الحاجة. تظل الصفحات التي تم تنزيلها متاحة دون إنترنت. عند عدم توفر حزمة الصفحة، يستخدم القارئ النص العثماني البديل."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val colorReady = remember(bulk) { madinahPack.readyCount(true) }
            val plainReady = remember(bulk) { madinahPack.readyCount(false) }
            Text(
                tr(
                    "Tajweed-coloured pages: $colorReady / 604 · Plain pages: $plainReady / 604",
                    "صفحات ملوّنة بالتجويد: $colorReady / ٦٠٤ · صفحات عادية: $plainReady / ٦٠٤"
                ),
                style = MaterialTheme.typography.bodySmall
            )
            if (bulk.running) {
                Text(
                    tr(
                        "Downloading page ${bulk.currentPage}… ${bulk.done}/604${if (bulk.paused) " (paused)" else ""}",
                        "تنزيل الصفحة ${bulk.currentPage}… ${bulk.done}/٦٠٤${if (bulk.paused) " (متوقف)" else ""}"
                    ),
                    style = MaterialTheme.typography.labelSmall
                )
                LinearProgressIndicator(
                    progress = { bulk.done / 604f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                        if (!wifi) return@Button
                        scope.launch { madinahPack.downloadAll(tajweed) }
                    },
                    enabled = !bulk.running
                ) {
                    Text(tr("Download all (Wi‑Fi)", "تنزيل الكل (واي‑فاي)"))
                }
                if (bulk.running) {
                    OutlinedButton(onClick = { madinahPack.pauseBulk(!bulk.paused) }) {
                        Text(if (bulk.paused) tr("Resume", "متابعة") else tr("Pause", "إيقاف مؤقت"))
                    }
                    OutlinedButton(onClick = { madinahPack.cancelBulk() }) {
                        Text(tr("Cancel", "إلغاء"))
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    if (!bulk.running) {
                        madinahPack.deleteAll()
                        madinahPack.invalidateCache()
                    }
                }
            ) {
                Text(tr("Clear page fonts & re-download", "مسح خطوط الصفحات وإعادة التنزيل"))
            }
            Text(
                tr(
                    "Use this if you need to clear downloaded page fonts and fetch them again.",
                    "استخدم هذا الخيار لمسح خطوط الصفحات التي تم تنزيلها وإعادة تنزيلها."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()
            SectionTitle(tr("Tajweed", "التجويد"))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Tajweed colours", "ألوان التجويد"), Modifier.weight(1f))
                Switch(checked = tajweed, onCheckedChange = { v -> scope.launch { prefsStore.setTajweedEnabled(v) } })
            }
            OutlinedButton(onClick = { legend = true }) { Text(tr("Show colour legend", "عرض دليل الألوان")) }
            if (legend) TajweedLegendDialog { legend = false }

            Gap()
            SectionTitle(tr("Translation (off by default)", "الترجمة (متوقفة افتراضيًا)"))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Show under each ayah", "إظهار تحت كل آية"), Modifier.weight(1f))
                Switch(checked = translationOn, onCheckedChange = { v -> scope.launch { prefsStore.setTranslationOn(v) } })
            }
            listOf(
                UserPrefsStore.TRANSLATION_SAHEEH to "Saheeh International",
                UserPrefsStore.TRANSLATION_CLEAR_QURAN to "The Clear Quran (Dr. Mustafa Khattab)"
            ).forEach { (id, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { prefsStore.setTranslationId(id) } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = translationId == id, onClick = { scope.launch { prefsStore.setTranslationId(id) } })
                    Text(label)
                }
            }
            val tInfo = transWork.firstOrNull()
            Text("${tr("Downloaded", "منزّل")}: $transSurahs / 114", style = MaterialTheme.typography.bodySmall)
            WorkProgress(tInfo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { enqueue(workTrans(translationId), ResourceDownloadWorker.KIND_TRANSLATION, translationId) },
                    enabled = transSurahs < 114 && !isRunning(tInfo)
                ) {
                    Text(tr("Download for offline", "تنزيل للاستخدام دون إنترنت"))
                }
                OutlinedButton(
                    onClick = { scope.launch { repository.clearTranslation(translationId); transSurahs = 0 } },
                    enabled = transSurahs > 0
                ) {
                    Text(tr("Delete", "حذف"))
                }
            }
            Text(
                tr("The translation is a separate line; it never touches the Arabic.", "الترجمة سطر منفصل ولا تمسّ النص العربي."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()
            SectionTitle(tr("Word-by-word meanings", "معاني الكلمات كلمة بكلمة"))
            Text(
                tr("Tap any word in the reader to see its short gloss. Stored offline.", "اضغط أي كلمة في القارئ لتظهر ترجمتها المختصرة. تُخزَّن دون اتصال."),
                style = MaterialTheme.typography.bodySmall
            )
            val wInfo = wordsWork.firstOrNull()
            Text("${tr("Downloaded", "منزّل")}: $wordSurahs / 114", style = MaterialTheme.typography.bodySmall)
            WorkProgress(wInfo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { enqueue(WORK_WORDS, ResourceDownloadWorker.KIND_WORDS) },
                    enabled = wordSurahs < 114 && !isRunning(wInfo)
                ) {
                    Text(tr("Download for offline", "تنزيل للاستخدام دون إنترنت"))
                }
                OutlinedButton(
                    onClick = { scope.launch { repository.clearWords(); wordSurahs = 0 } },
                    enabled = wordSurahs > 0
                ) {
                    Text(tr("Delete", "حذف"))
                }
            }

            Gap()
            SectionTitle(stringResource(R.string.theme))
            AppTheme.entries.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { prefsStore.setTheme(t) } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = theme == t, onClick = { scope.launch { prefsStore.setTheme(t) } })
                    Text(
                        when (t) {
                            AppTheme.MADINAH_CREAM -> stringResource(R.string.theme_madinah)
                            AppTheme.CLASSIC_WHITE -> stringResource(R.string.theme_white)
                            AppTheme.SEPIA -> stringResource(R.string.theme_sepia)
                            AppTheme.EMERALD_NIGHT -> stringResource(R.string.theme_emerald)
                            AppTheme.SLATE_DARK -> stringResource(R.string.theme_slate)
                            AppTheme.AMOLED_BLACK -> stringResource(R.string.theme_amoled)
                        }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Keep screen on while reading", "إبقاء الشاشة مضاءة أثناء القراءة"), Modifier.weight(1f))
                Switch(checked = keepOn, onCheckedChange = { v -> scope.launch { prefsStore.setKeepScreenOn(v) } })
            }

            Gap()
            Text(stringResource(R.string.about_db_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun isRunning(i: WorkInfo?) =
    i != null && (i.state == WorkInfo.State.RUNNING || i.state == WorkInfo.State.ENQUEUED || i.state == WorkInfo.State.BLOCKED)

@Composable
private fun WorkProgress(info: WorkInfo?) {
    if (info == null || !isRunning(info)) return
    val done = info.progress.getInt(ResourceDownloadWorker.KEY_DONE, 0)
    val total = info.progress.getInt(ResourceDownloadWorker.KEY_TOTAL, 0)
    if (total > 0) {
        LinearProgressIndicator(progress = { done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SectionTitle(t: String) = Text(t, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Gap() {
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(Modifier.height(10.dp))
}
