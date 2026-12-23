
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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Constraints
import androidx.work.NetworkType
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
    val tajweed by prefsStore.tajweedEnabled.collectAsState(initial = true)
    val keepOn by prefsStore.keepScreenOn.collectAsState(initial = false)
    val translationOn by prefsStore.translationOn.collectAsState(initial = false)
    val translationId by prefsStore.translationId.collectAsState(
        initial = UserPrefsStore.DEFAULT_TRANSLATION
    )

    val scope = rememberCoroutineScope()
    val wm = remember { WorkManager.getInstance(ctx) }

    var legend by remember { mutableStateOf(false) }
    var wordSurahs by remember { mutableIntStateOf(0) }
    var transSurahs by remember { mutableIntStateOf(0) }

    val wordsWork by wm.getWorkInfosForUniqueWorkFlow(WORK_WORDS)
        .collectAsState(initial = emptyList())

    val transWork by wm.getWorkInfosForUniqueWorkFlow(workTrans(translationId))
        .collectAsState(initial = emptyList())

    LaunchedEffect(wordsWork, transWork, translationId) {
        wordSurahs = repository.wordSurahCount()
        transSurahs = repository.translationSurahCount(translationId)
    }

    fun enqueue(
        name: String,
        kind: String,
        id: Int = 0
    ) {
        val request = OneTimeWorkRequestBuilder<ResourceDownloadWorker>()
            .setInputData(ResourceDownloadWorker.input(kind, id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        wm.enqueueUniqueWork(
            name,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.settings))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            SectionTitle(stringResource(R.string.language))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = language == "en",
                    onClick = {
                        scope.launch {
                            prefsStore.setLanguage("en")
                        }
                    },
                    label = {
                        Text("English")
                    }
                )

                FilterChip(
                    selected = language == "ar",
                    onClick = {
                        scope.launch {
                            prefsStore.setLanguage("ar")
                        }
                    },
                    label = {
                        Text("العربية")
                    }
                )
            }

            Gap()

            SectionTitle(tr("Mushaf", "المصحف"))

            ReaderMode.entries.forEach { readerMode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                prefsStore.setReaderMode(readerMode)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = mode == readerMode,
                        onClick = {
                            scope.launch {
                                prefsStore.setReaderMode(readerMode)
                            }
                        }
                    )

                    Text(
                        when (readerMode) {
                            ReaderMode.MUSHAF_PAGE ->
                                tr(
                                    "Madinah 15-line pages",
                                    "مصحف المدينة ١٥ سطرًا"
                                )

                            ReaderMode.AYAH_SCROLL ->
                                tr(
                                    "Ayah list",
                                    "قائمة الآيات"
                                )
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

            SectionTitle(
                tr(
                    "Madinah page rendering",
                    "عرض صفحات المصحف"
                )
            )

            Text(
                tr(
                    "QPC V4 page layout with bundled Tajweed-coloured page fonts. Fonts and page metadata are included in the app and work offline. If a page pack cannot be rendered, the reader uses the Unicode Uthmani fallback.",
                    "تخطيط صفحات QPC V4 بخطوط التجويد المرفقة بالتطبيق. الخطوط وبيانات الصفحات مدمجة وتعمل دون إنترنت. إذا تعذّر عرض حزمة الصفحة، يستخدم القارئ النص العثماني البديل."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()

            SectionTitle(
                tr(
                    "Tajweed",
                    "التجويد"
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(
                        "Tajweed colours",
                        "ألوان التجويد"
                    ),
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = tajweed,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefsStore.setTajweedEnabled(enabled)
                        }
                    }
                )
            }

            OutlinedButton(
                onClick = {
                    legend = true
                }
            ) {
                Text(
                    tr(
                        "Show colour legend",
                        "عرض دليل الألوان"
                    )
                )
            }

            if (legend) {
                TajweedLegendDialog {
                    legend = false
                }
            }

            Gap()

            SectionTitle(
                tr(
                    "Translation (off by default)",
                    "الترجمة (متوقفة افتراضيًا)"
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(
                        "Show under each ayah",
                        "إظهار تحت كل آية"
                    ),
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = translationOn,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefsStore.setTranslationOn(enabled)
                        }
                    }
                )
            }

            listOf(
                UserPrefsStore.TRANSLATION_SAHEEH to
                    "Saheeh International",

                UserPrefsStore.TRANSLATION_CLEAR_QURAN to
                    "The Clear Quran (Dr. Mustafa Khattab)"
            ).forEach { (id, label) ->

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                prefsStore.setTranslationId(id)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = translationId == id,
                        onClick = {
                            scope.launch {
                                prefsStore.setTranslationId(id)
                            }
                        }
                    )

                    Text(label)
                }
            }

            val translationInfo = transWork.firstOrNull()

            Text(
                "${tr("Downloaded", "منزّل")}: $transSurahs / 114",
                style = MaterialTheme.typography.bodySmall
            )

            WorkProgress(translationInfo)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        enqueue(
                            workTrans(translationId),
                            ResourceDownloadWorker.KIND_TRANSLATION,
                            translationId
                        )
                    },
                    enabled = transSurahs < 114 && !isRunning(translationInfo)
                ) {
                    Text(
                        tr(
                            "Download for offline",
                            "تنزيل للاستخدام دون إنترنت"
                        )
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            repository.clearTranslation(translationId)
                            transSurahs = 0
                        }
                    },
                    enabled = transSurahs > 0
                ) {
                    Text(
                        tr(
                            "Delete",
                            "حذف"
                        )
                    )
                }
            }

            Text(
                tr(
                    "The translation is a separate line; it never touches the Arabic.",
                    "الترجمة سطر منفصل ولا تمسّ النص العربي."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()

            SectionTitle(
                tr(
                    "Word-by-word meanings",
                    "معاني الكلمات كلمة بكلمة"
                )
            )

            Text(
                tr(
                    "Tap any word in the reader to see its short gloss. Stored offline.",
                    "اضغط أي كلمة في القارئ لتظهر ترجمتها المختصرة. تُخزَّن دون اتصال."
                ),
                style = MaterialTheme.typography.bodySmall
            )

            val wordsInfo = wordsWork.firstOrNull()

            Text(
                "${tr("Downloaded", "منزّل")}: $wordSurahs / 114",
                style = MaterialTheme.typography.bodySmall
            )

            WorkProgress(wordsInfo)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        enqueue(
                            WORK_WORDS,
                            ResourceDownloadWorker.KIND_WORDS
                        )
                    },
                    enabled = wordSurahs < 114 && !isRunning(wordsInfo)
                ) {
                    Text(
                        tr(
                            "Download for offline",
                            "تنزيل للاستخدام دون إنترنت"
                        )
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            repository.clearWords()
                            wordSurahs = 0
                        }
                    },
                    enabled = wordSurahs > 0
                ) {
                    Text(
                        tr(
                            "Delete",
                            "حذف"
                        )
                    )
                }
            }

            Gap()

            SectionTitle(stringResource(R.string.theme))

            AppTheme.entries.forEach { appTheme ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                prefsStore.setTheme(appTheme)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = theme == appTheme,
                        onClick = {
                            scope.launch {
                                prefsStore.setTheme(appTheme)
                            }
                        }
                    )

                    Text(
                        when (appTheme) {
                            AppTheme.MADINAH_CREAM ->
                                stringResource(R.string.theme_madinah)

                            AppTheme.CLASSIC_WHITE ->
                                stringResource(R.string.theme_white)

                            AppTheme.SEPIA ->
                                stringResource(R.string.theme_sepia)

                            AppTheme.EMERALD_NIGHT ->
                                stringResource(R.string.theme_emerald)

                            AppTheme.SLATE_DARK ->
                                stringResource(R.string.theme_slate)

                            AppTheme.AMOLED_BLACK ->
                                stringResource(R.string.theme_amoled)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(
                        "Keep screen on while reading",
                        "إبقاء الشاشة مضاءة أثناء القراءة"
                    ),
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = keepOn,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            prefsStore.setKeepScreenOn(enabled)
                        }
                    }
                )
            }

            Gap()

            Text(
                stringResource(R.string.about_db_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun isRunning(info: WorkInfo?): Boolean {
    return info != null && (
        info.state == WorkInfo.State.RUNNING ||
            info.state == WorkInfo.State.ENQUEUED ||
            info.state == WorkInfo.State.BLOCKED
        )
}

@Composable
private fun WorkProgress(info: WorkInfo?) {
    if (info == null || !isRunning(info)) {
        return
    }

    val done = info.progress.getInt(
        ResourceDownloadWorker.KEY_DONE,
        0
    )

    val total = info.progress.getInt(
        ResourceDownloadWorker.KEY_TOTAL,
        0
    )

    if (total > 0) {
        LinearProgressIndicator(
            progress = {
                done.toFloat() / total
            },
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun Gap() {
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(Modifier.height(10.dp))
}
