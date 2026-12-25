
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
import com.mawrid.quran.data.prefs.ReadingProgressStore
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.resources.ResourceDownloadWorker
import com.mawrid.quran.data.resources.StaticContentCatalog
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ContentResource
import com.mawrid.quran.domain.model.ContentResourceType
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.launch

private const val WORK_WORDS = "res_words"
private const val CATALOGUE_PREVIEW_COUNT = 6

private fun workTrans(id: Int) = "res_trans_$id"

private fun settingsSectionVisible(
    query: String,
    vararg keywords: String
): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return keywords.any { it.lowercase().contains(q) || q in it.lowercase() }
}

/**
 * Settings, grouped for humans:
 * 1. Language, theme, chrome, reading mode, page fonts, tajweed
 * 2. Daily goal
 * 3. Licensed translations only
 * 4. About
 *
 * Search filters sections by keyword (Arabic and English).
 */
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
    val readingProgressStore = remember(ctx) {
        ReadingProgressStore(ctx)
    }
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

    var transSurahs by remember { mutableIntStateOf(0) }
    var translations by remember {
        mutableStateOf<List<ContentResource>>(emptyList())
    }

    var catalogueLoading by remember { mutableStateOf(true) }
    var settingsQuery by remember { mutableStateOf("") }
    var catalogueError by remember { mutableStateOf<String?>(null) }

    var showAllTranslations by remember { mutableStateOf(false) }
    val catalogueFallbackError = tr(
        "Unable to load the resource catalogue.",
        "تعذّر تحميل فهرس المحتوى."
    )

    val transWork by wm.getWorkInfosForUniqueWorkFlow(workTrans(translationId))
        .collectAsState(initial = emptyList())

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

                .filter {
                    it.type == ContentResourceType.TAFSIR
                }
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

    LaunchedEffect(transWork, translationId) {
        transSurahs = repository.translationSurahCount(translationId)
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

    val selectedTranslation = translations.firstOrNull {
        it.translationId == translationId
    }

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

    val visibleTranslations = if (showAllTranslations) {
        orderedTranslations
    } else {
        orderedTranslations.take(CATALOGUE_PREVIEW_COUNT)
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {

            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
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

            // 1) Look & reading behaviour first
            if (
                settingsSectionVisible(
                    settingsQuery,
                    "theme", "language", "appearance", "tajweed",
                    "chrome", "toolbar", "page", "font", "unicode",
                    "سمة", "لغة", "مظهر", "تجويد", "شريط", "خط", "يونيكود"
                )
            ) {
                SettingsAppearanceSection(
                    prefsStore = prefsStore,
                    language = language,
                    theme = theme,
                    mode = mode,
                    tajweed = tajweed,
                    keepOn = keepOn
                )
                Gap()
            }

            // 2) Daily reading goal
            if (
                settingsSectionVisible(
                    settingsQuery,
                    "goal", "reading", "هدف", "قراءة", "daily", "streak"
                )
            ) {
                ReadingGoalSection(
                    progressStore = readingProgressStore
                )
                Gap()
            }

            if (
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
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                resource.name,
                                style = MaterialTheme.typography.bodyMedium
                            )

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

                            if (selected) {
                                Text(
                                    tr("Currently selected", "محدد حاليًا"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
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

            selectedTranslation?.let { resource ->
                Text(
                    "${tr("Selected translation", "الترجمة المحددة")}: ${resource.name}",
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

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Text(
                tr("Offline translation data", "بيانات الترجمة دون اتصال"),
                style = MaterialTheme.typography.titleSmall
            )

            Text(
                "${tr("Downloaded surahs", "السور المنزّلة")}: $transSurahs / 114",
                style = MaterialTheme.typography.bodySmall
            )

            val translationInfo = transWork.firstOrNull()
            WorkProgress(translationInfo)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                    Text(tr("Download", "تنزيل"))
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
                    Text(tr("Delete downloaded data", "حذف البيانات المنزّلة"))
                }
            }

            } // end translation search section

            Gap()


            Gap()


            Gap()

            if (
                settingsSectionVisible(
                    settingsQuery,
                    "about", "حول", "version", "license", "qpc", "font"
                )
            ) {
            SectionTitle(
                tr("About", "حول التطبيق")
            )

            Text(
                stringResource(R.string.about_db_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(
                modifier = Modifier.height(16.dp)
            )
            } // end about search section
        }
    }
}
