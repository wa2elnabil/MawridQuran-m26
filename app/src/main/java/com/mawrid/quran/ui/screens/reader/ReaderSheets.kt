
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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

class WordInfo(
    val arabic: String,
    val gloss: String?,
    val translit: String?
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

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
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
                        Modifier.padding(14.dp),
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
                    Text(
                        text = tafsir,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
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

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp)
        ) {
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
                    Modifier.heightIn(max = 520.dp)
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
                    onPick
                )

                2 -> NavList(
                    hizb,
                    { "$lHizb ${digits(it.number, ar)}" },
                    {
                        "${name(it.surah)} ${digits(it.surah, ar)}:" +
                            "${digits(it.ayah, ar)} · $lPage ${digits(it.page, ar)}"
                    },
                    onPick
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
                    onPick
                )

                4 -> Column(
                    Modifier.padding(20.dp),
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
                            Modifier.padding(20.dp),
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

@Composable
private fun NavList(
    items: List<NavTarget>,
    title: (NavTarget) -> String,
    sub: (NavTarget) -> String,
    onPick: (Int, Int) -> Unit
) {
    LazyColumn(Modifier.heightIn(max = 520.dp)) {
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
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
        TajweedColors.Silent to tr("Silent / joining rules", "أحكام الحروف الساكنة والوصل"),
        TajweedColors.Ghunnah to tr("Ghunnah and light ikhfa", "الغنة والإخفاء الحقيقي"),
        TajweedColors.IkhfaHeavy to tr("Heavy ikhfa", "الإخفاء الشفوي/الثقيل"),
        TajweedColors.Iqlab to tr("Iqlab", "الإقلاب"),
        TajweedColors.Qalqalah to tr("Qalqalah", "القلقلة"),
        TajweedColors.Tafkhim to tr("Tafkhim", "التفخيم"),
        TajweedColors.Madd to tr("Natural madd", "المد الطبيعي"),
        TajweedColors.MaddSeparated to tr("Madd munfasil", "المد المنفصل"),
        TajweedColors.MaddConnected to tr("Madd muttasil", "المد المتصل"),
        TajweedColors.MaddNecessary to tr("Madd lazim", "المد اللازم"),
        TajweedColors.MaddSukoon to tr("Stop-related madd", "مد السكون")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Close", "إغلاق"))
            }
        },
        title = {
            Text(tr("Tajweed colours", "ألوان التجويد"))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { (color, label) ->
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(color)
                        )

                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }

                Text(
                    tr(
                        "Colors come from the Quran Tajweed Engine's precomputed Hafs annotations and are applied directly to the matching Uthmani text.",
                        "تُطبَّق الألوان مباشرةً على النص العثماني المطابق باستخدام مواضع التجويد المسبقة لمحرك تجويد القرآن."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
