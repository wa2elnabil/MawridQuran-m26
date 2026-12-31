package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.data.entity.BookmarkEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.repository.NavTarget
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.tajweed.TajweedColors
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.launch

data class WordInfo(
    val arabic: String,
    val gloss: String?,
    val translit: String?,
    val occurrences: List<com.mawrid.quran.data.words.WordOccurrence>,
    val rootArabic: String?,
    val rootOccurrences: List<com.mawrid.quran.data.words.WordOccurrence>
)

/** Tap a word or long-press an ayah: meaning, recitation, tafsir, translation and bookmarks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyahSheet(
    surahName: String,
    surah: Int,
    ayah: Int,
    page: Int,
    juz: Int,
    ayahText: String,
    word: WordInfo?,
    onOpenOccurrence: (surah: Int, ayah: Int) -> Unit,
    canNavigatePrevious: Boolean,
    canNavigateNext: Boolean,
    tafsirLoading: Boolean,
    onNavigateAyah: (Int) -> Unit,
    translation: String?,
    tafsir: String?,
    bookmark: BookmarkEntity?,
    onPlayFromHere: () -> Unit,
    onPlayOnly: () -> Unit,
    onPlayWord: () -> Unit,
    onSaveBookmark: (color: Int, note: String) -> Unit,
    onRemoveBookmark: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    var color by remember(bookmark?.id) {
        mutableIntStateOf(bookmark?.color ?: 0)
    }

    var note by remember(bookmark?.id) {
        mutableStateOf(bookmark?.note.orEmpty())
    }
    var showTafsirReader by remember { mutableStateOf(false) }
    var showRootPage by remember { mutableStateOf(false) }
    var occurrenceLimit by remember(word?.arabic) { mutableIntStateOf(12) }
    var rootOccurrenceLimit by remember(word?.rootArabic) { mutableIntStateOf(12) }
    var tafsirFontSize by remember { mutableStateOf(21f) }
    val tafsirSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val rootSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "$surahName · ${tr("Ayah", "آية")} ${num(ayah)}",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                "${tr("Page", "صفحة")} ${num(page)} · " +
                    "${tr("Juz", "جزء")} ${num(juz)} · " +
                    "${num(surah)}:${num(ayah)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            if (word != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            tr("Word meaning", "معنى الكلمة"),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )

                        Text(
                            word.arabic,
                            fontSize = 30.sp,
                            fontFamily = QuranTextFont,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!word.gloss.isNullOrBlank()) {
                            Text(
                                word.gloss,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }

                        if (!word.translit.isNullOrBlank()) {
                            Text(
                                word.translit,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }

                        Text(tr("Word study", "دراسة الكلمة"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                        Text(
                            tr(
                                "Normalized-form concordance · ${word.occurrences.size} occurrences",
                                "مواضع الصيغة بعد التطبيع · ${word.occurrences.size} موضعًا"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (!word.rootArabic.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { showRootPage = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(tr("Open word root page", "فتح صفحة الجذر"))
                            }
                        } else {
                            Text(
                                tr("Root data is not available for this word.", "بيانات الجذر غير متاحة لهذه الكلمة."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            tr("Source: QUL · Word root. The bundled database is copied into local resources on first import.", "المصدر: QUL · جذور الكلمات. تُنسخ قاعدة البيانات المضمّنة إلى الموارد المحلية عند الاستيراد أول مرة."),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (word.occurrences.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                word.occurrences.take(occurrenceLimit).forEach { occurrence ->
                                    OutlinedButton(
                                        onClick = { onOpenOccurrence(occurrence.surahId, occurrence.ayahNumber) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${num(occurrence.surahId)}:${num(occurrence.ayahNumber)}")
                                            Text(occurrence.surface, fontFamily = QuranTextFont)
                                            Text(tr("p.", "ص") + " " + num(occurrence.page))
                                        }
                                    }
                                }
                                if (occurrenceLimit < word.occurrences.size) {
                                    TextButton(
                                        onClick = { occurrenceLimit = (occurrenceLimit + 20).coerceAtMost(word.occurrences.size) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(tr("Show more occurrences", "عرض مواضع أخرى"))
                                    }
                                }
                            }
                        } else {
                            Text(
                                tr("No matching surface forms were found in the local Quran index.", "لم يُعثر على صيغ مطابقة في فهرس المصحف المحلي."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (word.gloss.isNullOrBlank()) {
                            Text(
                                tr(
                                    "Word meanings are not downloaded yet (Settings → Word-by-word).",
                                    "معاني الكلمات غير منزّلة بعد (الإعدادات ← كلمة بكلمة)."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = onPlayWord,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                tr(
                                    "Recite this word",
                                    "استمع إلى هذه الكلمة"
                                )
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPlayFromHere,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("Play from here", "تشغيل من هنا"))
                }

                OutlinedButton(
                    onClick = onPlayOnly,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("This ayah only", "هذه الآية فقط"))
                }
            }

            Text(
                tr("Translation", "الترجمة"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { heading() }
            )
            if (!translation.isNullOrBlank()) {
                Text(
                    translation,
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                Text(
                    tr(
                        "No translation loaded for this ayah. Enable a translation and download chapters in Settings.",
                        "لا توجد ترجمة لهذه الآية. فعِّل ترجمة ونزِّل السور من الإعدادات."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                tr("Tafsir", "التفسير"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { heading() }
            )
            if (!tafsir.isNullOrBlank()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = tafsir, style = MaterialTheme.typography.bodyLarge, maxLines = 5)
                        OutlinedButton(onClick = { showTafsirReader = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Open readable tafsir", "فتح التفسير للقراءة"))
                        }
                    }
                }
            } else {
                Text(
                    tr(
                        "No tafsir loaded for this ayah. Select a tafsir and download it in Settings.",
                        "لا يوجد تفسير لهذه الآية. اختر تفسيراً ونزِّله من الإعدادات."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                tr("Bookmark", "علامة"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { heading() }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BookmarkColors.forEachIndexed { i, c ->
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c)
                            .clickable { color = i },
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        if (color == i) {
                            Text(
                                "✓",
                                color = androidx.compose.ui.graphics.Color.White
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = {
                    Text(tr("Private note", "ملاحظة خاصة"))
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveBookmark(color, note.trim())
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (bookmark == null) {
                            tr("Save bookmark", "حفظ العلامة")
                        } else {
                            tr("Update", "تحديث")
                        }
                    )
                }

                if (bookmark != null) {
                    OutlinedButton(onClick = onRemoveBookmark) {
                        Text(tr("Remove", "حذف"))
                    }
                }
            }

            TextButton(onClick = onCopy) {
                Text(tr("Copy ayah text", "نسخ نص الآية"))
            }
        }
    }

    if (showTafsirReader) {
        ModalBottomSheet(
            onDismissRequest = { showTafsirReader = false },
            sheetState = tafsirSheetState,
            modifier = Modifier.fillMaxHeight(),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            dragHandle = null
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier.fillMaxSize().padding(top = maxHeight * 0.15f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            Modifier
                                .align(androidx.compose.ui.Alignment.CenterHorizontally)
                                .padding(bottom = 2.dp)
                                .size(width = 32.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                    Text(tr("Tafsir", "التفسير"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        surahName + " · " + tr("Ayah", "آية") + " " + num(ayah) + " · " + num(surah) + ":" + num(ayah),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = ayahText,
                        modifier = Modifier.fillMaxWidth(),
                        fontFamily = QuranTextFont,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onNavigateAyah(-1) },
                            enabled = canNavigatePrevious,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("Previous ayah", "الآية السابقة"))
                        }
                        OutlinedButton(
                            onClick = { onNavigateAyah(1) },
                            enabled = canNavigateNext,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("Next ayah", "الآية التالية"))
                        }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("A−", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = tafsirFontSize,
                            onValueChange = { tafsirFontSize = it },
                            valueRange = 17f..30f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("A+", style = MaterialTheme.typography.labelLarge)
                    }
                    if (!tafsir.isNullOrBlank()) {
                        Text(
                            text = tafsir,
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = tafsirFontSize.sp,
                                lineHeight = (tafsirFontSize * 1.85f).sp
                            ),
                            textAlign = TextAlign.Start
                        )
                    } else {
                        Text(
                            text = if (tafsirLoading) {
                                tr("Loading tafsir…", "جارٍ تحميل التفسير…")
                            } else {
                                tr("No tafsir is available for this ayah.", "لا يتوفر تفسير لهذه الآية.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                        OutlinedButton(onClick = { showTafsirReader = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Close", "إغلاق"))
                        }
                    }
                }
            }
        }
    }
    if (showRootPage && word != null && !word.rootArabic.isNullOrBlank()) {
        ModalBottomSheet(
            onDismissRequest = { showRootPage = false },
            sheetState = rootSheetState,
            modifier = Modifier.fillMaxHeight()
        ) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(tr("Word root", "جذر الكلمة"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        word.rootArabic,
                        fontSize = 34.sp,
                        fontFamily = QuranTextFont,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        tr(
                            "All Quran occurrences of this root · ${word.rootOccurrences.size}",
                            "جميع مواضع هذا الجذر في القرآن · ${word.rootOccurrences.size}"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(word.rootOccurrences) { occurrence ->
                            OutlinedButton(
                                onClick = {
                                    showRootPage = false
                                    onOpenOccurrence(occurrence.surahId, occurrence.ayahNumber)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${num(occurrence.surahId)}:${num(occurrence.ayahNumber)}")
                                    Text(occurrence.surface, fontFamily = QuranTextFont)
                                    Text(tr("p.", "ص") + " " + num(occurrence.page))
                                }
                            }
                        }
                    }
                    Text(
                        tr("Source: QUL · Word root.", "المصدر: QUL · جذور الكلمات."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showRootPage = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Close", "إغلاق"))
                    }
                }
        }
    }

}

/**
 * Fast navigation: Surah / Juz / Hizb / Rub' / Page / Bookmarks.
 *
 * Surah rows include revelation type and ayah count.
 * Bookmarks use the existing Room bookmark list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JumpSheet(
    repository: QuranRepository,
    surahs: List<SurahEntity>,
    bookmarks: List<BookmarkEntity> = emptyList(),
    onPick: (surah: Int, ayah: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ar = LocalAppLanguage.current == "ar"

    var tab by remember { mutableIntStateOf(0) }

    val titles = listOf(
        tr("Surah", "سورة"),
        tr("Juz", "جزء"),
        tr("Hizb", "حزب"),
        tr("Rub'", "ربع"),
        tr("Page", "صفحة"),
        tr("Bookmarks", "علامات")
    )

    var juz by remember { mutableStateOf<List<NavTarget>>(emptyList()) }
    var hizb by remember { mutableStateOf<List<NavTarget>>(emptyList()) }
    var rub by remember { mutableStateOf<List<NavTarget>>(emptyList()) }
    var pageText by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val byId = remember(surahs) {
        surahs.associateBy { it.id }
    }

    val lJuz = tr("Juz", "جزء")
    val lHizb = tr("Hizb", "حزب")
    val lPage = tr("p.", "ص")

    fun name(id: Int) =
        byId[id]?.let {
            if (ar) it.nameAr else it.nameEn
        } ?: digits(id, ar)

    // Plain strings only — local helpers must not call @Composable tr().
    fun revelationLabel(type: String): String {
        val t = type.trim().lowercase()
        return when {
            t.startsWith("mec") || t.startsWith("mak") ->
                if (ar) "مكية" else "Meccan"
            t.startsWith("med") ->
                if (ar) "مدنية" else "Medinan"
            else -> type
        }
    }

    LaunchedEffect(Unit) {
        try {
            juz = repository.juzTargets()
            hizb = repository.hizbTargets()
            rub = repository.rubTargets()
        } catch (_: Throwable) {
        }
    }

    val jumpSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = jumpSheetState,
        modifier = Modifier.fillMaxHeight(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        dragHandle = null
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(top = maxHeight * 0.15f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .align(androidx.compose.ui.Alignment.CenterHorizontally)
                            .padding(top = 10.dp, bottom = 8.dp)
                            .size(width = 32.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                    ScrollableTabRow(
                selectedTabIndex = tab,
                edgePadding = 8.dp
            ) {
                titles.forEachIndexed { i, title ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                        text = { Text(title) }
                    )
                }
            }

            when (tab) {
                0 -> LazyColumn(
                    Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(surahs, key = { it.id }) { s ->
                        NavRow(
                            num(s.id),
                            if (ar) s.nameAr else s.nameEn,
                            "${num(s.ayahCount)} ${tr("ayahs", "آية")} · " +
                                revelationLabel(s.revelationType)
                        ) {
                            onPick(s.id, 1)
                        }
                    }
                }

                1 -> NavList(
                    juz,
                    { "$lJuz ${digits(it.number, ar)}" },
                    {
                        "${name(it.surah)} ${digits(it.surah, ar)}:" +
                            "${digits(it.ayah, ar)} · $lPage ${digits(it.page, ar)}"
                    },
                    onPick,
                    modifier = Modifier.weight(1f)
                )

                2 -> NavList(
                    hizb,
                    { "$lHizb ${digits(it.number, ar)}" },
                    {
                        "${name(it.surah)} ${digits(it.surah, ar)}:" +
                            "${digits(it.ayah, ar)} · $lPage ${digits(it.page, ar)}"
                    },
                    onPick,
                    modifier = Modifier.weight(1f)
                )

                3 -> NavList(
                    rub,
                    {
                        val h = (it.number - 1) / 4 + 1
                        val q = (it.number - 1) % 4
                        "$lHizb ${digits(h, ar)} · " +
                            "${digits(q + 1, ar)}/${digits(4, ar)}"
                    },
                    {
                        "${name(it.surah)} ${digits(it.surah, ar)}:" +
                            "${digits(it.ayah, ar)} · $lPage ${digits(it.page, ar)}"
                    },
                    onPick,
                    modifier = Modifier.weight(1f)
                )

                4 -> Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = pageText,
                        onValueChange = {
                            pageText = it.filter(Char::isDigit).take(3)
                        },
                        label = {
                            Text(tr("Page (1–604)", "الصفحة (١–٦٠٤)"))
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val p = pageText.toIntOrNull()
                                ?.coerceIn(1, 604)
                                ?: return@Button

                            scope.launch {
                                repository.firstAyahOfPage(p)?.let {
                                    onPick(it.surahId, it.ayahNumber)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Go", "اذهب"))
                    }
                }

                else -> {
                    if (bookmarks.isEmpty()) {
                        Text(
                            tr(
                                "No bookmarks yet.",
                                "لا توجد علامات بعد."
                            ),
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(Modifier.heightIn(max = 520.dp)) {
                            items(
                                bookmarks,
                                key = { "${it.surahId}:${it.ayahNumber}:${it.id}" }
                            ) { b ->
                                NavRow(
                                    num(b.surahId),
                                    name(b.surahId),
                                    "${tr("Ayah", "آية")} ${digits(b.ayahNumber, ar)}" +
                                        if (b.note.isNotBlank()) {
                                            " · ${b.note.take(40)}"
                                        } else {
                                            ""
                                        }
                                ) {
                                    onPick(b.surahId, b.ayahNumber)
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
}

@Composable
private fun NavList(
    items: List<NavTarget>,
    title: (NavTarget) -> String,
    sub: (NavTarget) -> String,
    onPick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier.fillMaxWidth()) {
        items(items, key = { it.number }) { target ->
            NavRow(
                num(target.number),
                title(target),
                sub(target)
            ) {
                onPick(target.surah, target.ayah)
            }
        }
    }
}

@Composable
private fun NavRow(
    num: String,
    title: String,
    sub: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(
            num,
            Modifier.width(44.dp),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium
        )

        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                sub,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

/** Colour key for the tajweed colours drawn on the Uthmani text. */
@Composable
fun TajweedLegendDialog(onDismiss: () -> Unit) {
    val rows = listOf(
        Triple(
            TajweedColors.Silent,
            tr("Silent and joining rules", "الحروف الساكنة وأحكام الوصل"),
            tr(
                "Marks silent letters and joining without ghunnah, as identified by the annotation.",
                "يشير إلى الحروف التي لا تُنطق وإلى الإدغام بغير غنة وفق موضع العلامة."
            )
        ),
        Triple(
            TajweedColors.Ghunnah,
            tr("Ghunnah and light ikhfa", "الغنة والإخفاء"),
            tr(
                "Ghunnah is a nasal sound; ikhfa conceals noon sakinah or tanween before its specified letters.",
                "الغنة صوت أنفي، والإخفاء يكون بإخفاء النون الساكنة أو التنوين عند حروفه."
            )
        ),
        Triple(
            TajweedColors.IkhfaHeavy,
            tr("Heavy ikhfa", "الإخفاء عند حروف الاستعلاء"),
            tr(
                "Concealment with a heavy quality before the heavy letters ص ض ط ظ ق.",
                "إخفاء النون الساكنة أو التنوين مع صفة التفخيم عند حروف الاستعلاء: ص ض ط ظ ق."
            )
        ),
        Triple(
            TajweedColors.Iqlab,
            tr("Iqlab", "الإقلاب"),
            tr(
                "Noon sakinah or tanween changes to a concealed meem sound before ب, with ghunnah.",
                "قلب النون الساكنة أو التنوين ميماً مخفاة عند الباء مع الغنة."
            )
        ),
        Triple(
            TajweedColors.Qalqalah,
            tr("Qalqalah", "القلقلة"),
            tr(
                "A slight echoing sound on ق ط ب ج د when the letter is sakin.",
                "اضطراب يسير في صوت حروف قطب جد عند سكونها."
            )
        ),
        Triple(
            TajweedColors.Tafkhim,
            tr("Tafkhim", "التفخيم"),
            tr(
                "Pronouncing a letter with a full, elevated resonance.",
                "النطق بالحرف بصوت ممتلئ مرتفع في الفم."
            )
        ),
        Triple(
            TajweedColors.Madd,
            tr("Natural madd", "المد الطبيعي"),
            tr(
                "The basic extension of a madd letter when no hamzah or sukoon causes an additional extension.",
                "إطالة حرف المد بمقداره الأصلي عند عدم وجود همز أو سكون يقتضي زيادة."
            )
        ),
        Triple(
            TajweedColors.MaddSeparated,
            tr("Madd munfasil", "المد المنفصل"),
            tr(
                "A madd letter at the end of one word followed by hamzah at the start of the next.",
                "وقوع حرف المد في آخر كلمة والهمزة في أول الكلمة التالية."
            )
        ),
        Triple(
            TajweedColors.MaddConnected,
            tr("Madd muttasil", "المد المتصل"),
            tr(
                "A madd letter followed by hamzah within the same word.",
                "وقوع الهمزة بعد حرف المد في الكلمة نفسها."
            )
        ),
        Triple(
            TajweedColors.MaddNecessary,
            tr("Madd lazim", "المد اللازم"),
            tr(
                "A madd letter followed by an original, permanent sukoon.",
                "وقوع السكون الأصلي اللازم بعد حرف المد."
            )
        ),
        Triple(
            TajweedColors.MaddSukoon,
            tr("Sukoon-related madd", "المد العارض للسكون وما يتصل به"),
            tr(
                "An extension associated with a temporary sukoon when stopping; its amount depends on the recitation method.",
                "مد يرتبط بالسكون العارض عند الوقف، ومقداره تابع لطريق القراءة."
            )
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Close", "إغلاق"))
            }
        },
        title = {
            Text(tr("Tajweed colours and rules", "ألوان التجويد وأحكامه"))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rows.forEach { (color, label, description) ->
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.Top
                    ) {
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    tr(
                        "Colours are applied from the bundled precomputed Hafs annotations. The descriptions are brief learning aids, not a substitute for a qualified teacher.",
                        "تُطبَّق الألوان من مواضع التجويد المسبقة لرواية حفص. وهذه الشروح موجزة للتعلّم ولا تغني عن التلقي والمشافهة."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
