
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
import com.mawrid.quran.data.resources.StaticContentCatalog
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ContentResource
import com.mawrid.quran.domain.model.ContentResourceType
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.screens.reader.TajweedLegendDialog
import kotlinx.coroutines.launch

private const val WORK_WORDS = "res_words"

private fun workTrans(id: Int) = "res_trans_$id"

private fun workTafsir(id: String) = "res_tafsir_$id"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefsStore: UserPrefsStore,
    repository: QuranRepository,
    madinahPack: MadinahPack,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val wm = remember { WorkManager.getInstance(ctx) }

    val language by prefsStore.language.collectAsState(initial = "ar")

    val theme by prefsStore.theme.collectAsState(
        initial = AppTheme.MADINAH_CREAM
    )

    val mode by prefsStore.readerMode.collectAsState(
        initial = ReaderMode.MUSHAF_PAGE
    )

    val tajweed by prefsStore.tajweedEnabled.collectAsState(initial = true)
    val keepOn by prefsStore.keepScreenOn.collectAsState(initial = false)

    val translationOn by prefsStore.translationOn.collectAsState(
        initial = false
    )

    val translationId by prefsStore.translationId.collectAsState(
        initial = UserPrefsStore.DEFAULT_TRANSLATION
    )

    val favoriteTranslationIds by
        prefsStore.favoriteTranslationIds.collectAsState(initial = emptySet())

    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsState(
        initial = null
    )

    val favoriteTafsirIds by prefsStore.favoriteTafsirIds.collectAsState(
        initial = emptySet()
    )

    var legend by remember { mutableStateOf(false) }
    var wordSurahs by remember { mutableIntStateOf(0) }
    var transSurahs by remember { mutableIntStateOf(0) }
    var tafsirSurahs by remember { mutableIntStateOf(0) }

    var translations by remember {
        mutableStateOf<List<ContentResource>>(emptyList())
    }

    var tafsirs by remember {
        mutableStateOf<List<ContentResource>>(emptyList())
    }

    var catalogueLoading by remember { mutableStateOf(true) }
    var catalogueError by remember { mutableStateOf<String?>(null) }

    val wordsWork by wm.getWorkInfosForUniqueWorkFlow(WORK_WORDS)
        .collectAsState(initial = emptyList())

    val transWork by wm.getWorkInfosForUniqueWorkFlow(workTrans(translationId))
        .collectAsState(initial = emptyList())

    val tafsirWork by (
        if (selectedTafsirId.isNullOrBlank()) {
            wm.getWorkInfosForUniqueWorkFlow("res_tafsir_none")
        } else {
            wm.getWorkInfosForUniqueWorkFlow(
                workTafsir(selectedTafsirId!!)
            )
        }
    ).collectAsState(initial = emptyList())

    LaunchedEffect(Unit) {
        catalogueLoading = true
        catalogueError = null

        try {
            translations = StaticContentCatalog.translations()
                .filter {
                    it.type == ContentResourceType.TRANSLATION &&
                        it.translationId != null
                }
                .distinctBy { it.translationId }
                .sortedWith(
                    compareBy<ContentResource> { it.language }
                        .thenBy { it.name }
                )

            tafsirs = StaticContentCatalog.tafsirs()
                .filter { it.type == ContentResourceType.TAFSIR }
                .distinctBy { it.id }
                .sortedWith(
                    compareBy<ContentResource> { it.language }
                        .thenBy { it.name }
                )
        } catch (error: Exception) {
            catalogueError = error.message
                ?: tr(
                    "Unable to load the resource catalogue.",
                    "تعذّر تحميل فهرس المحتوى."
                )
        } finally {
            catalogueLoading = false
        }
    }

    LaunchedEffect(
        wordsWork,
        transWork,
        tafsirWork,
        translationId,
        selectedTafsirId
    ) {
        wordSurahs = repository.wordSurahCount()
        transSurahs = repository.translationSurahCount(translationId)

        tafsirSurahs = selectedTafsirId
            ?.takeIf { it.isNotBlank() }
            ?.let { repository.tafsirSurahCount(it) }
            ?: 0
    }

    fun enqueue(
        name: String,
        kind: String,
        id: Int = 0
    ) {
        val request = OneTimeWorkRequestBuilder<ResourceDownloadWorker>()
            .setInputData(
                ResourceDownloadWorker.input(kind, id)
            )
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

    fun enqueueTafsir(id: String) {
        val request = OneTimeWorkRequestBuilder<ResourceDownloadWorker>()
            .setInputData(
                ResourceDownloadWorker.tafsirInput(id)
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        wm.enqueueUniqueWork(
            workTafsir(id),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    val selectedTranslation = translations.firstOrNull {
        it.translationId == translationId
    }

    val selectedTafsir = tafsirs.firstOrNull {
        it.id == selectedTafsirId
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

            // -------------------------------------------------------------
            // 1. Language
            // -------------------------------------------------------------

            SectionTitle(stringResource(R.string.language))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = language == "en",
                    onClick = {
                        scope.launch {
                            prefsStore.setLanguage("en")
                        }
                    },
                    label = { Text("English") }
                )

                FilterChip(
                    selected = language == "ar",
                    onClick = {
                        scope.launch {
                            prefsStore.setLanguage("ar")
                        }
                    },
                    label = { Text("العربية") }
                )
            }

            Gap()

            // -------------------------------------------------------------
            // 2. Appearance
            // -------------------------------------------------------------

            SectionTitle(
                tr("Appearance", "المظهر")
            )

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

            // -------------------------------------------------------------
            // 3. Reading
            // -------------------------------------------------------------

            SectionTitle(
                tr("Reading", "القراءة")
            )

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

            // -------------------------------------------------------------
            // 4. Quran display
            // -------------------------------------------------------------

            SectionTitle(
                tr("Quran display", "عرض القرآن")
            )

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

            SectionTitle(tr("Tajweed", "التجويد"))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Tajweed colours", "ألوان التجويد"),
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
                onClick = { legend = true }
            ) {
                Text(
                    tr("Show colour legend", "عرض دليل الألوان")
                )
            }

            if (legend) {
                TajweedLegendDialog {
                    legend = false
                }
            }

            Gap()

            // -------------------------------------------------------------
            // 5. Content
            // -------------------------------------------------------------

            SectionTitle(
                tr("Content", "المحتوى")
            )

            // -------------------------------------------------------------
            // Translations
            // -------------------------------------------------------------

            SectionTitle(
                tr("Translations", "الترجمات")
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

            if (catalogueLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            catalogueError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            catalogueLoading = true
                            catalogueError = null

                            try {
                                translations =
                                    StaticContentCatalog.translations()
                                        .filter {
                                            it.type == ContentResourceType.TRANSLATION &&
                                                it.translationId != null
                                        }
                                        .distinctBy { it.translationId }

                                tafsirs =
                                    StaticContentCatalog.tafsirs()
                                        .filter {
                                            it.type == ContentResourceType.TAFSIR
                                        }
                                        .distinctBy { it.id }
                            } catch (error: Exception) {
                                catalogueError = error.message
                                    ?: tr(
                                        "Unable to load the catalogue.",
                                        "تعذّر تحميل الفهرس."
                                    )
                            } finally {
                                catalogueLoading = false
                            }
                        }
                    }
                ) {
                    Text(tr("Retry", "إعادة المحاولة"))
                }
            }

            if (!catalogueLoading && translations.isEmpty()) {
                Text(
                    tr(
                        "No translations are currently available in the catalogue.",
                        "لا توجد ترجمات متاحة حاليًا في الفهرس."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            translations.forEach { resource ->
                val id = resource.translationId ?: return@forEach
                val selected = translationId == id
                val favorite = id in favoriteTranslationIds

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    prefsStore.setTranslationId(id)
                                }
                            }
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    scope.launch {
                                        prefsStore.setTranslationId(id)
                                    }
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(resource.name)

                            Text(
                                buildString {
                                    append(resource.language)
                                    resource.author?.let {
                                        append(" • ")
                                        append(it)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            if (favorite) "★" else "☆",
                            modifier = Modifier
                                .clickable {
                                    scope.launch {
                                        prefsStore.toggleFavoriteTranslation(id)
                                    }
                                }
                                .padding(12.dp),
                            color = if (favorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    resource.attribution
                        ?.takeIf { it.isNotBlank() }
                        ?.let { attribution ->
                            Text(
                                attribution,
                                modifier = Modifier.padding(
                                    start = 56.dp,
                                    bottom = 6.dp
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                    HorizontalDivider()
                }
            }

            selectedTranslation?.let { resource ->
                Text(
                    "${tr("Selected", "المحدد")}: ${resource.name}",
                    style = MaterialTheme.typography.bodySmall
                )
            } ?: Text(
                tr(
                    "The currently saved translation is not present in the downloaded catalogue. Choose another edition to download it.",
                    "الترجمة المحفوظة حاليًا غير موجودة في الفهرس. اختر إصدارًا آخر لتنزيله."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )

            Text(
                "${tr("Downloaded", "منزّل")}: $transSurahs / 114",
                style = MaterialTheme.typography.bodySmall
            )

            val translationInfo = transWork.firstOrNull()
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
                    enabled = selectedTranslation != null &&
                        transSurahs < 114 &&
                        !isRunning(translationInfo)
                ) {
                    Text(
                        tr(
                            "Download for offline",
                            "تنزيل للاستخدام دون اتصال"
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
                    Text(tr("Delete", "حذف"))
                }
            }

            Text(
                tr(
                    "Translations are stored separately from the Arabic Quran text. A star marks a favourite edition.",
                    "تُخزَّن الترجمات بشكل منفصل عن النص العربي. النجمة تحدد الإصدار المفضل."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Gap()

            // -------------------------------------------------------------
            // Tafsir
            // -------------------------------------------------------------

            SectionTitle(
                tr("Tafsir", "التفسير")
            )

            Text(
                tr(
                    "Choose a tafsir edition. Select one edition for the reader and use the star to save favourites.",
                    "اختر إصدارًا للتفسير. حدد إصدارًا واحدًا للقارئ واستخدم النجمة لحفظ المفضلة."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!catalogueLoading && tafsirs.isEmpty()) {
                Text(
                    tr(
                        "No tafsir editions are currently available.",
                        "لا توجد إصدارات تفسير متاحة حاليًا."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            tafsirs.forEach { resource ->
                val selected = selectedTafsirId == resource.id
                val favorite = resource.id in favoriteTafsirIds

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    prefsStore.setSelectedTafsirId(resource.id)
                                }
                            }
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    scope.launch {
                                        prefsStore.setSelectedTafsirId(resource.id)
                                    }
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(resource.name)

                            Text(
                                buildString {
                                    append(resource.language)
                                    resource.author?.let {
                                        append(" • ")
                                        append(it)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            if (favorite) "★" else "☆",
                            modifier = Modifier
                                .clickable {
                                    scope.launch {
                                        prefsStore.toggleFavoriteTafsir(resource.id)
                                    }
                                }
                                .padding(12.dp),
                            color = if (favorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    resource.attribution
                        ?.takeIf { it.isNotBlank() }
                        ?.let { attribution ->
                            Text(
                                attribution,
                                modifier = Modifier.padding(
                                    start = 56.dp,
                                    bottom = 6.dp
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                    HorizontalDivider()
                }
            }

            if (selectedTafsir != null) {
                Text(
                    "${tr("Selected", "المحدد")}: ${selectedTafsir.name}",
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    "${tr("Downloaded", "منزّل")}: $tafsirSurahs / 114",
                    style = MaterialTheme.typography.bodySmall
                )

                val tafsirInfo = tafsirWork.firstOrNull()
                WorkProgress(tafsirInfo)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            enqueueTafsir(selectedTafsir.id)
                        },
                        enabled = tafsirSurahs < 114 &&
                            !isRunning(tafsirInfo)
                    ) {
                        Text(
                            tr(
                                "Download for offline",
                                "تنزيل للاستخدام دون اتصال"
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repository.clearTafsir(selectedTafsir.id)
                                tafsirSurahs = 0
                            }
                        },
                        enabled = tafsirSurahs > 0
                    ) {
                        Text(tr("Delete", "حذف"))
                    }
                }
            } else {
                Text(
                    tr(
                        "Select a tafsir edition to download it.",
                        "حدد إصدار التفسير لتنزيله."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Gap()

            // -------------------------------------------------------------
            // Word meanings
            // -------------------------------------------------------------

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
                            "تنزيل للاستخدام دون اتصال"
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
                    Text(tr("Delete", "حذف"))
                }
            }

            Gap()

            // -------------------------------------------------------------
            // 6. About
            // -------------------------------------------------------------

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
