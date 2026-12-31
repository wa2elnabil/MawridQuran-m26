package com.mawrid.quran.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.MatchTier
import com.mawrid.quran.data.search.SearchResult
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.LocalAppTheme
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.components.QuranTextFont
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.components.MawridArtworkPanel
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.R
import kotlinx.coroutines.delay

/**
 * Arabic search over the WHOLE Quran. Works with or without tashkeel, with Imla'i or Uthmani spelling,
 * returns every matching ayah (no cap), highlights the matching words and opens the exact page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    repository: QuranRepository,
    onOpen: (surah: Int, ayah: Int) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ar = LocalAppLanguage.current == "ar"
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SearchResult?>(null) }
    var surahMatches by remember { mutableStateOf<List<SurahEntity>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var tierFilter by remember { mutableStateOf<MatchTier?>(null) }
    var surahNames by remember { mutableStateOf<Map<Int, SurahEntity>>(emptyMap()) }

    LaunchedEffect(Unit) { surahNames = repository.getSurahs().associateBy { it.id } }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) { result = null; surahMatches = emptyList(); busy = false; return@LaunchedEffect }
        busy = true
        delay(180) // debounce typing
        surahMatches = repository.searchSurahs(q)
        result = repository.search(q)
        tierFilter = null
        busy = false
    }

    // "2:255" style direct jump
    val direct = remember(query) {
        val normalized = query.trim().map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch - '٠')).toChar()
                in '۰'..'۹' -> ('0'.code + (ch - '۰')).toChar()
                else -> ch
            }
        }.joinToString("")
        Regex("^\\s*(\\d{1,3})\\s*[:：/]\\s*(\\d{1,3})\\s*$")
            .matchEntire(normalized)
            ?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
    }

    Scaffold(
        topBar = {
            MawridTopAppBar(
                title = { Text(tr("Search", "بحث")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back", "رجوع")) } },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = tr("Settings", "الإعدادات")) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            MawridHeroBanner(
                title = tr("Search the Quran", "البحث في القرآن"),
                subtitle = tr(
                    "Find ayahs by Arabic text, surah name or reference.",
                    "اعثر على الآيات بالنص العربي أو اسم السورة أو رقمها."
                ),
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
            )
            MawridArtworkDivider(R.drawable.mawrid_divider_02, height = 42.dp, modifier = Modifier.padding(bottom = 6.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Arabic text, or 2:255", "نص عربي، أو ٢:٢٥٥")) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = tr("Clear search", "مسح البحث")) }
                }
            )

            if (query.isBlank() && result == null && !busy) {
                MawridArtworkPanel(
                    imageRes = if (LocalAppTheme.current == AppTheme.MADINAH_CREAM)
                        R.drawable.mawrid_empty_search_brown
                    else R.drawable.mawrid_empty_search,
                    contentDescription = tr("Quran search illustration", "رسم توضيحي للبحث في القرآن"),
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    height = 126.dp
                )
                Text(
                    tr(
                        "Search the whole Mushaf. Arabic with or without tashkeel, a surah name, or surah:ayah.",
                        "ابحث في المصحف كله: نص عربي بتشكيل أو بدونه، أو اسم سورة، أو رقم_السورة:الآية."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "الرحمن",
                        "الله نور",
                        if (ar) "٢:٢٥٥" else "2:255",
                        "الفاتحة"
                    ).forEach { sample ->
                        FilterChip(
                            selected = false,
                            onClick = { query = sample },
                            label = { Text(sample) }
                        )
                    }
                }
            }

            val res = result
            if (busy && res == null) Box(Modifier.fillMaxWidth().padding(24.dp)) { CircularProgressIndicator(Modifier.padding(8.dp)) }

            if (res != null) {
                Text(
                    "${num(res.hits.size)} ${tr("ayahs found", "آية")}",
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 6.dp)
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tierFilter == null, onClick = { tierFilter = null }, label = { Text(tr("All", "الكل")) })
                    MatchTier.values().forEach { t ->
                        val n = res.count(t)
                        if (n > 0) FilterChip(
                            selected = tierFilter == t, onClick = { tierFilter = if (tierFilter == t) null else t },
                            label = { Text("${tierLabel(t)} ${num(n)}") }
                        )
                    }
                }
            }

            val hits = res?.hits?.let { h -> if (tierFilter == null) h else h.filter { it.tier == tierFilter } }.orEmpty()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val directTarget = direct?.let { (s, a) ->
                    val sur = surahNames[s]
                    if (sur != null && a in 1..sur.ayahCount) s to a else null
                }
                if (directTarget != null) item {
                    val (s, a) = directTarget
                    Card(onClick = { onOpen(s, a) }, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${tr("Open", "افتح")} ${num(s)}:${num(a)} · " +
                                (surahNames[s]?.let { if (ar) it.nameAr else it.nameEn } ?: ""),
                            Modifier.padding(14.dp),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                items(surahMatches, key = { "s${it.id}" }) { s ->
                    Card(onClick = { onOpen(s.id, 1) }, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp)) {
                            Text(num(s.id), Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.primary)
                            Text(if (ar) s.nameAr else s.nameEn, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                items(hits, key = { "${it.indexed.ayah.id}" }) { hit ->
                    val a = hit.indexed.ayah
                    val hl = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    val text = remember(hit, hl) {
                        buildSearchResultText(
                            text = hit.indexed.text,
                            tokenRanges = hit.indexed.words.tokenRanges,
                            matchedTokens = hit.matchedTokens,
                            highlight = hl
                        )
                    }
                    Card(onClick = { onOpen(a.surahId, a.ayahNumber) }, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "${surahNames[a.surahId]?.let { if (ar) it.nameAr else it.nameEn } ?: num(a.surahId)} ${num(a.surahId)}:${num(a.ayahNumber)} · ${tr("p.", "ص")} ${num(a.page)}",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text, fontSize = 22.sp, fontFamily = QuranTextFont, lineHeight = 38.sp,
                                textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            )
                        }
                    }
                }
                if (direct != null && directTarget == null) item {
                    Text(
                        tr("Invalid surah or ayah reference.", "رقم السورة أو الآية غير صحيح."),
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (res != null && res.hits.isEmpty() && surahMatches.isEmpty() && direct == null) item {
                    Text(tr("No matches.", "لا توجد نتائج."), Modifier.padding(16.dp))
                }
            }
        }
    }
}

/**
 * Highlights matched QPC words in the official Unicode text. A small number of
 * QPC indices have empty display ranges where the official text combines words.
 * For those matches, highlight the nearest visible word.
 */
private fun buildSearchResultText(
    text: String,
    tokenRanges: List<IntRange>,
    matchedTokens: Set<Int>,
    highlight: Color
) = buildAnnotatedString {
    val visibleRanges = tokenRanges.mapIndexedNotNull { index, range ->
        if (!range.isEmpty() && range.first >= 0 && range.last < text.length) index to range
        else null
    }
    val matchedRanges = matchedTokens.mapNotNull { tokenIndex ->
        val range = tokenRanges.getOrNull(tokenIndex) ?: return@mapNotNull null
        if (!range.isEmpty() && range.first >= 0 && range.last < text.length) {
            range
        } else {
            visibleRanges.minByOrNull { (index, _) -> kotlin.math.abs(index - tokenIndex) }?.second
        }
    }.sortedBy { it.first }

    var position = 0
    var index = 0
    while (index < matchedRanges.size) {
        val start = matchedRanges[index].first
        var end = matchedRanges[index].last + 1
        index++
        while (index < matchedRanges.size && matchedRanges[index].first < end) {
            end = maxOf(end, matchedRanges[index].last + 1)
            index++
        }
        if (start > position) append(text.substring(position, start))
        if (end > position) {
            withStyle(SpanStyle(background = highlight)) {
                append(text.substring(maxOf(position, start), end))
            }
            position = end
        }
    }
    if (position < text.length) append(text.substring(position))
}

@Composable
private fun tierLabel(t: MatchTier): String = when (t) {
    MatchTier.EXACT -> tr("Exact", "مطابق")
    MatchTier.SPELLING -> tr("Spelling variants", "اختلاف الإملاء")
    MatchTier.ALL_WORDS -> tr("All words", "كل الكلمات")
    MatchTier.SIMILAR -> tr("Similar", "مشابه")
}
