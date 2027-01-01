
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette

import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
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
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import kotlinx.coroutines.launch

private enum class SettingsCategory {
    READING,
    APPEARANCE,
    AUDIO,
    STUDY,
    ABOUT,
    DIAGNOSTICS
}

private const val WORK_WORDS = "res_words"
private const val CATALOGUE_PREVIEW_COUNT = 6

private fun workTrans(id: Int) = "res_trans_$id"

private fun workTafsir(id: String) = "res_tafsir_$id"

private fun settingsSectionVisible(
    query: String,
    vararg keywords: String
): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return keywords.any { it.lowercase().contains(q) || q in it.lowercase() }
}

/**
 * Settings hub groups preferences by purpose; audio downloads remain in the
 * dedicated Downloads destination rather than appearing as a duplicate hub path.
 * Search still filters across categories when the query is non-empty.
 * LayoutDirection follows the app language (RTL Arabic / LTR English).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefsStore: UserPrefsStore,
    repository: QuranRepository,
    madinahPack: MadinahPack,
    onOpenDownloads: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val wm = remember { WorkManager.getInstance(ctx) }

    val language by prefsStore.language.collectAsStateWithLifecycle(initialValue = "ar")

    val theme by prefsStore.theme.collectAsStateWithLifecycle(
        initialValue = AppTheme.MANUSCRIPT
    )

    val mode by prefsStore.readerMode.collectAsStateWithLifecycle(
        initialValue = ReaderMode.MUSHAF_PAGE
    )

    val tajweed by prefsStore.tajweedEnabled.collectAsStateWithLifecycle(initialValue = true)
    val keepOn by prefsStore.keepScreenOn.collectAsStateWithLifecycle(initialValue = false)

    val translationOn by prefsStore.translationOn.collectAsStateWithLifecycle(
        initialValue = false
    )

    val translationId by prefsStore.translationId.collectAsStateWithLifecycle(
        initialValue = UserPrefsStore.DEFAULT_TRANSLATION
    )

    val favoriteTranslationIds by
        prefsStore.favoriteTranslationIds.collectAsStateWithLifecycle(initialValue = emptySet())

    val selectedTafsirId by prefsStore.selectedTafsirId.collectAsStateWithLifecycle(initialValue = null)
    val favoriteTafsirIds by prefsStore.favoriteTafsirIds.collectAsStateWithLifecycle(initialValue = emptySet())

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
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    var catalogueError by remember { mutableStateOf<String?>(null) }

    var showAllTranslations by rememberSaveable { mutableStateOf(false) }
    var showAllTafsirs by rememberSaveable { mutableStateOf(false) }
    var studyFilter by rememberSaveable { mutableStateOf("") }
    var transCounts by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var tafsirCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    /** null = category hub; otherwise one focused panel. */
    var openCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    val catalogueFallbackError = tr(
        "Unable to load the resource catalogue.",
        "تعذّر تحميل فهرس المحتوى."
    )

    val wordsWork by wm.getWorkInfosForUniqueWorkFlow(WORK_WORDS)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val transWork by wm.getWorkInfosForUniqueWorkFlow(workTrans(translationId))
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val tafsirWork by (
        if (selectedTafsirId.isNullOrBlank()) {
            wm.getWorkInfosForUniqueWorkFlow("res_tafsir_none")
        } else {
            wm.getWorkInfosForUniqueWorkFlow(workTafsir(selectedTafsirId!!))
        }
    ).collectAsStateWithLifecycle(initialValue = emptyList())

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
            catalogueError = error.message ?: catalogueFallbackError
        } finally {
            catalogueLoading = false
        }
    }

    LaunchedEffect(wordsWork, transWork, tafsirWork, translationId, selectedTafsirId, translations, tafsirs) {
        wordSurahs = repository.wordSurahCount()
        transSurahs = repository.translationSurahCount(translationId)
        tafsirSurahs = selectedTafsirId
            ?.takeIf { it.isNotBlank() }
            ?.let { repository.tafsirSurahCount(it) }
            ?: 0
        transCounts = repository.translationSurahCounts()
        tafsirCounts = repository.tafsirSurahCounts()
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
            .setInputData(ResourceDownloadWorker.tafsirInput(id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork(workTafsir(id), ExistingWorkPolicy.KEEP, request)
    }

    val selectedTranslation = translations.firstOrNull {
        it.translationId == translationId
    }

    val selectedTafsir = tafsirs.firstOrNull { it.id == selectedTafsirId }

    val orderedTranslations = translations.sortedWith(
        compareBy<ContentResource> {
            when {
                it.translationId == translationId -> 0
                it.translationId in favoriteTranslationIds -> 1
                else -> 2
            }
        }.thenBy { it.language }
            .thenBy { it.name }
    )

    val filteredTranslations = orderedTranslations.filter { r ->
        val q = studyFilter.trim()
        if (q.isEmpty()) {
            true
        } else {
            val hay = listOfNotNull(r.name, r.language, r.author, r.attribution)
                .joinToString(" ")
                .lowercase()
            q.lowercase() in hay
        }
    }
    val visibleTranslations = if (showAllTranslations || studyFilter.isNotBlank()) {
        filteredTranslations
    } else {
        filteredTranslations.take(CATALOGUE_PREVIEW_COUNT)
    }

    val preferredArabicTafsirs = listOf(
        "ar-tafsir-muyassar",
        "ar-tafseer-al-saddi",
        "ar-tafsir-ibn-kathir",
        "ar-tafseer-al-qurtubi",
        "ar-tafsir-al-tabari"
    )
    val orderedTafsirs = tafsirs.sortedWith(
        compareBy<ContentResource> {
            when {
                it.id == selectedTafsirId -> 0
                it.id in favoriteTafsirIds -> 1
                it.id in preferredArabicTafsirs -> 2
                else -> 3
            }
        }.thenBy {
            preferredArabicTafsirs.indexOf(it.id).let { index ->
                if (index < 0) Int.MAX_VALUE else index
            }
        }.thenBy { it.language }.thenBy { it.name }
    )
    val filteredTafsirs = orderedTafsirs.filter { r ->
        val q = studyFilter.trim()
        if (q.isEmpty()) {
            true
        } else {
            val hay = listOfNotNull(r.name, r.language, r.author, r.attribution)
                .joinToString(" ")
                .lowercase()
            q.lowercase() in hay
        }
    }
    val visibleTafsirs = if (showAllTafsirs || studyFilter.isNotBlank()) {
        filteredTafsirs
    } else {
        filteredTafsirs.take(CATALOGUE_PREVIEW_COUNT)
    }



    // Back is layered: clear search → leave category → leave Settings.
    fun navigateBack() {
        when {
            settingsQuery.isNotBlank() -> settingsQuery = ""
            studyFilter.isNotBlank() && openCategory == SettingsCategory.STUDY -> studyFilter = ""
            openCategory != null -> {
                studyFilter = ""
                openCategory = null
            }
            else -> onBack()
        }
    }
    BackHandler { navigateBack() }

    Scaffold(
        topBar = {
            MawridTopAppBar(
                title = {
                    Text(
                        when (openCategory) {
                            SettingsCategory.READING -> tr("Reading & Mushaf", "القراءة والمصحف")
                            SettingsCategory.APPEARANCE -> tr("Appearance & personalisation", "المظهر والتخصيص")
                            SettingsCategory.AUDIO -> tr("Audio & recitation", "الصوت والتلاوة")
                            SettingsCategory.STUDY -> tr("Study content", "مواد الدراسة")
                            SettingsCategory.ABOUT -> tr("About", "حول التطبيق")
                            SettingsCategory.DIAGNOSTICS -> tr("Diagnostics", "التشخيص")
                            null -> stringResource(R.string.settings)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navigateBack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Back", "رجوع")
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                label = {
                    Text(tr("Search settings", "بحث في الإعدادات"))
                },
                placeholder = {
                    Text(
                        tr(
                            "Theme, audio, translation…",
                            "السمة، الصوت، الترجمة…"
                        )
                    )
                }
            )

            Gap()

            val searching = settingsQuery.trim().isNotEmpty()
            val showHub = openCategory == null && !searching

            if (showHub) {
                MawridHeroBanner(
                    title = tr("Mawrid settings", "إعدادات مورد"),
                    subtitle = tr(
                        "Shape your reading, study and listening experience.",
                        "اضبط تجربة القراءة والدراسة والاستماع."
                    )
                )
                Text(
                    tr(
                        "Choose a group — or search above",
                        "اختر مجموعة — أو ابحث في الأعلى"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp, top = 4.dp)
                )
                SettingsHubCard(
                    title = tr("Reading & Mushaf", "القراءة والمصحف"),
                    subtitle = tr(
                        "Mushaf layout, page fonts, tajweed and reader controls",
                        "تخطيط المصحف وخطوط الصفحات والتجويد وأدوات القارئ"
                    ),
                    icon = Icons.Default.MenuBook,
                    onClick = { openCategory = SettingsCategory.READING }
                )
                SettingsHubCard(
                    title = tr("Appearance & personalisation", "المظهر والتخصيص"),
                    subtitle = tr(
                        "Interface language and the four reading themes",
                        "لغة الواجهة وسمات القراءة الأربع"
                    ),
                    icon = Icons.Default.Palette,
                    onClick = { openCategory = SettingsCategory.APPEARANCE }
                )
                SettingsHubCard(
                    title = tr("Audio & recitation", "الصوت والتلاوة"),
                    subtitle = tr(
                        "Reciter, playback speed, repeat and pause",
                        "القارئ، سرعة التشغيل، التكرار والفاصل"
                    ),
                    icon = Icons.Default.PlayArrow,
                    onClick = { openCategory = SettingsCategory.AUDIO }
                )
                SettingsHubCard(
                    title = tr("Downloads & storage", "التنزيلات والتخزين"),
                    subtitle = tr(
                        "Manage Quran audio and offline resources",
                        "إدارة تلاوات القرآن والموارد المتاحة دون اتصال"
                    ),
                    icon = Icons.Default.Download,
                    onClick = onOpenDownloads
                )
                SettingsHubCard(
                    title = tr("Study content", "مواد الدراسة"),
                    subtitle = tr(
                        "Translations, tafsir, word meanings",
                        "الترجمات، التفسير، معاني الكلمات"
                    ),
                    icon = Icons.Default.MenuBook,
                    onClick = { openCategory = SettingsCategory.STUDY }
                )
                SettingsHubCard(
                    title = tr("Diagnostics & troubleshooting", "التشخيص واستكشاف الأخطاء"),
                    subtitle = tr("Logs, export, startup and device information", "السجلات والتصدير ومعلومات الجهاز"),
                    icon = Icons.Default.Info,
                    onClick = { openCategory = SettingsCategory.DIAGNOSTICS }
                )
                SettingsHubCard(
                    title = tr("About", "حول التطبيق"),
                    subtitle = tr(
                        "Database and pack notes",
                        "ملاحظات قاعدة البيانات والحزم"
                    ),
                    icon = Icons.Default.Info,
                    onClick = { openCategory = SettingsCategory.ABOUT }
                )
            }

            // Audio preferences are persisted in the same DataStore used by the player.
            if (
                (openCategory == SettingsCategory.AUDIO || searching) &&
                settingsSectionVisible(
                    settingsQuery,
                    "audio", "reciter", "playback", "speed", "repeat", "pause", "listen",
                    "صوت", "قارئ", "تلاوة", "سرعة", "تكرار", "فاصل", "استماع"
                )
            ) {
                SettingsAudioSection(prefsStore = prefsStore, language = language)
                Gap()
            }

            // Interface language and theme are separate from reader mechanics.
            if (
                (openCategory == SettingsCategory.APPEARANCE || searching) &&
                settingsSectionVisible(
                    settingsQuery,
                    "theme", "language", "appearance", "colour", "color",
                    "سمة", "لغة", "مظهر", "لون"
                )
            ) {
                SettingsAppearanceSection(
                    prefsStore = prefsStore,
                    language = language,
                    theme = theme,
                    mode = mode,
                    tajweed = tajweed,
                    keepOn = keepOn,
                    showAppearance = true,
                    showReading = false
                )
                Gap()
            }

            if (
                (openCategory == SettingsCategory.READING || searching) &&
                settingsSectionVisible(
                    settingsQuery,
                    "mushaf", "tajweed", "chrome", "toolbar", "page", "font",
                    "unicode", "debug", "orientation", "rotation", "landscape",
                    "مصحف", "تجويد", "شريط", "خط", "يونيكود", "تدوير", "اتجاه", "صفحة"
                )
            ) {
                SettingsAppearanceSection(
                    prefsStore = prefsStore,
                    language = language,
                    theme = theme,
                    mode = mode,
                    tajweed = tajweed,
                    keepOn = keepOn,
                    showAppearance = false,
                    showReading = true
                )
                Gap()
            }

            if (openCategory == SettingsCategory.STUDY && settingsQuery.isBlank()) {
                OutlinedTextField(
                    value = studyFilter,
                    onValueChange = { studyFilter = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(tr("Filter editions", "تصفية الإصدارات"))
                    },
                    placeholder = {
                        Text(tr("Name, language, or author", "الاسم أو اللغة أو المؤلف"))
                    }
                )
                Gap()
            }

if (
                (openCategory == SettingsCategory.STUDY || settingsQuery.trim().isNotEmpty()) &&
                settingsSectionVisible(
                    settingsQuery,
                    "translation", "ترجمة", "translate"
                )
            ) {
            SectionTitle(
                tr("Translations", "الترجمات")
            )

            Text(
                tr(
                    "Choose the translation displayed with the Quran. Use the star to mark favourite editions.",
                    "اختر الترجمة التي تظهر مع القرآن. استخدم النجمة لتحديد الإصدارات المفضلة."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SettingsSwitch(
                title = tr(
                    "Show translation under each ayah",
                    "إظهار الترجمة تحت كل آية"
                ),
                checked = translationOn,
                onCheckedChange = { enabled ->
                    scope.launch {
                        prefsStore.setTranslationOn(enabled)
                    }
                }
            )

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
                                        .sortedWith(
                                            compareBy<ContentResource> {
                                                it.language
                                            }.thenBy { it.name }
                                        )

                                showAllTranslations = false
                            } catch (error: Exception) {
                                catalogueError =
                                    error.message ?: catalogueFallbackError
                            } finally {
                                catalogueLoading = false
                            }
                        }
                    }
                ) {
                    Text(
                        tr("Retry", "إعادة المحاولة")
                    )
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

            if (translations.isNotEmpty()) {
                Text(
                    tr(
                        "Your translation editions",
                        "إصدارات الترجمة"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Text(
                    tr(
                        "Selected and favourite editions appear first.",
                        "تظهر الإصدارات المحددة والمفضلة أولًا."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            visibleTranslations.forEach { resource ->
                val id = resource.translationId ?: return@forEach
                val selected = translationId == id
                val favorite = id in favoriteTranslationIds
                val subtitle = buildString {
                    append(resource.language)
                    resource.author?.let { append(" · "); append(it) }
                }
                StudyEditionRow(
                    title = resource.name,
                    subtitle = subtitle,
                    selected = selected,
                    favorite = favorite,
                    downloadedSurahs = transCounts[id] ?: 0,
                    uniqueWorkName = workTrans(id),
                    onSelect = {
                        scope.launch {
                            prefsStore.setTranslationId(id)
                            prefsStore.setTranslationOn(true)
                        }
                    },
                    onToggleFavorite = {
                        scope.launch { prefsStore.toggleFavoriteTranslation(id) }
                    },
                    onDownload = {
                        enqueue(
                            workTrans(id),
                            ResourceDownloadWorker.KIND_TRANSLATION,
                            id
                        )
                    },
                    onDelete = {
                        scope.launch {
                            repository.clearTranslation(id)
                            transCounts = transCounts + (id to 0)
                            if (translationId == id) transSurahs = 0
                        }
                    },
                    onCancel = {
                        wm.cancelUniqueWork(workTrans(id))
                    }
                )
            }

            if (translations.size > CATALOGUE_PREVIEW_COUNT) {
                TextButtonRow(
                    text = if (showAllTranslations) {
                        tr("Show fewer translations", "عرض ترجمات أقل")
                    } else {
                        tr(
                            "Show all translations (${translations.size})",
                            "عرض كل الترجمات (${translations.size})"
                        )
                    },
                    onClick = {
                        showAllTranslations = !showAllTranslations
                    }
                )
            }

            if (selectedTranslation == null && translationId > 0) {
                Text(
                    tr(
                        "Saved translation is not in the catalogue. Pick another edition.",
                        "الترجمة المحفوظة ليست في الفهرس. اختر إصدارًا آخر."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            } // end translation search section

            Gap()

            if (
                (openCategory == SettingsCategory.STUDY || settingsQuery.trim().isNotEmpty()) &&
                settingsSectionVisible(
                    settingsQuery,
                    "tafsir", "تفسير", "commentary"
                )
            ) {
            SectionTitle(tr("Tafsir", "التفسير"))
            Text(
                tr(
                    "Choose one tafsir for the reader. Star editions you want to keep at the top.",
                    "اختر تفسيرًا واحدًا للقارئ. علّم الإصدارات التي تريدها في الأعلى بنجمة."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!catalogueLoading && tafsirs.isEmpty()) {
                Text(
                    tr("No tafsir editions are currently available.", "لا توجد إصدارات تفسير متاحة حاليًا."),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            visibleTafsirs.forEach { resource ->
                val selected = selectedTafsirId == resource.id
                val favorite = resource.id in favoriteTafsirIds
                val subtitle = buildString {
                    append(resource.language)
                    resource.author?.let { append(" · "); append(it) }
                }
                StudyEditionRow(
                    title = resource.name,
                    subtitle = subtitle,
                    selected = selected,
                    favorite = favorite,
                    downloadedSurahs = tafsirCounts[resource.id] ?: 0,
                    uniqueWorkName = workTafsir(resource.id),
                    onSelect = {
                        scope.launch { prefsStore.setSelectedTafsirId(resource.id) }
                    },
                    onToggleFavorite = {
                        scope.launch { prefsStore.toggleFavoriteTafsir(resource.id) }
                    },
                    onDownload = { enqueueTafsir(resource.id) },
                    onDelete = {
                        scope.launch {
                            repository.clearTafsir(resource.id)
                            tafsirCounts = tafsirCounts + (resource.id to 0)
                            if (selectedTafsirId == resource.id) tafsirSurahs = 0
                        }
                    },
                    onCancel = {
                        wm.cancelUniqueWork(workTafsir(resource.id))
                    }
                )
            }

            if (tafsirs.size > CATALOGUE_PREVIEW_COUNT) {
                TextButtonRow(
                    text = if (showAllTafsirs) {
                        tr("Show fewer tafsirs", "عرض تفاسير أقل")
                    } else {
                        tr("Show all tafsirs (${tafsirs.size})", "عرض كل التفاسير (${tafsirs.size})")
                    },
                    onClick = { showAllTafsirs = !showAllTafsirs }
                )
            }
            } // end tafsir section

            Gap()

            if (
                (openCategory == SettingsCategory.STUDY || settingsQuery.trim().isNotEmpty()) &&
                settingsSectionVisible(
                    settingsQuery,
                    "word", "words", "معنى", "كلمات", "transliteration", "نقل"
                )
            ) {
            SectionTitle(tr("Word-by-word", "معاني الكلمات"))
            Text(
                tr(
                    "Short English gloss and transliteration for each word. Stored on the device after download.",
                    "معنى إنجليزي مختصر ونقحرة لكل كلمة. تُحفظ على الجهاز بعد التنزيل."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${tr("Downloaded surahs", "السور المنزّلة")}: $wordSurahs / 114",
                style = MaterialTheme.typography.bodySmall
            )
            val wordsInfo = wordsWork.firstOrNull()
            WorkProgress(wordsInfo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isRunning(wordsInfo)) {
                    OutlinedButton(
                        onClick = { wm.cancelUniqueWork(WORK_WORDS) }
                    ) { Text(tr("Cancel", "إلغاء")) }
                } else {
                    Button(
                        onClick = { enqueue(WORK_WORDS, ResourceDownloadWorker.KIND_WORDS) },
                        enabled = wordSurahs < 114
                    ) {
                        Text(
                            if (wordSurahs > 0 && wordSurahs < 114) tr("Resume", "استئناف")
                            else tr("Download", "تنزيل")
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            repository.clearWords()
                            wordSurahs = 0
                        }
                    },
                    enabled = wordSurahs > 0 && !isRunning(wordsInfo)
                ) { Text(tr("Delete", "حذف")) }
            }
            }

            Gap()

            if (
                (openCategory == SettingsCategory.DIAGNOSTICS || settingsQuery.trim().isNotEmpty()) &&
                settingsSectionVisible(settingsQuery, "diagnostics", "logs", "troubleshooting", "performance", "startup", "تشخيص", "سجل", "أخطاء", "الأداء")
            ) {
                DiagnosticsSection()
                Gap()
            }

            if (
                (openCategory == SettingsCategory.ABOUT || settingsQuery.trim().isNotEmpty()) &&
                settingsSectionVisible(
                    settingsQuery,
                    "about", "حول", "version", "license", "qpc", "font"
                )
            ) {
            SettingsGroup(
                title = tr("About Mawrid", "حول مَوْرِد"),
                subtitle = tr(
                    "Text integrity and pack notes",
                    "سلامة النص وملاحظات الحزم"
                )
            ) {
                Text(
                    stringResource(R.string.about_db_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            } // end about search section
        }
    }
}
