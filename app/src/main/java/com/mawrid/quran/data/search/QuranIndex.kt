package com.mawrid.quran.data.search

import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.words.WordMap
import com.mawrid.quran.util.ArabicNormalizer

/** One ayah with its precomputed search keys (one key per whitespace token, joined by a space). */
class IndexedAyah(
    val ayah: AyahEntity,
    /** canonical engine Uthmani words of this ayah */
    val wordList: List<String>,
    /** canonical engine Uthmani ayah text, preserving the source letters and marks. */
    val text: String,
    val words: WordMap.AyahWords,
    /** fold() per token */
    val k1: List<String>,
    /** skeleton1() per token */
    val k2: List<String>,
    /** skeleton2() per token */
    val k3: List<String>
) {
    val j1: String = k1.joinToString(" ")
    val j2: String = k2.joinToString(" ")
    val j3: String = k3.joinToString(" ")
}

/**
 * Whole Quran held in memory (6,236 ayahs). Gives O(1) lookups for page/juz/etc. and is the
 * data source for search, so search never depends on SQL LIKE or a LIMIT.
 */
class QuranIndex(ayahs: List<AyahEntity>, source: List<QpcAyahData>) {

    init { require(ayahs.size == source.size) { "Quran DB/index size mismatch" } }

    val all: List<IndexedAyah> = ayahs.mapIndexed { i, a ->
        val row = source[i]
        require(a.surahId == row.surah && a.ayahNumber == row.ayah) { "Quran DB/source order mismatch at $i" }
        // QPC V4 is used strictly for page/word positioning. The displayed
        // Unicode Quran text must come from the bundled Hafs database.
        val dbText = a.textUthmani
        val toks = dbText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        require(toks.size == row.layoutWords.size) {
            "Quran DB/QPC word-count mismatch at ${a.surahId}:${a.ayahNumber}: " +
                "DB=${toks.size}, QPC=${row.layoutWords.size}"
        }
        val ranges = ArrayList<IntRange>(toks.size)
        var cursor = 0
        toks.forEachIndexed { tokenIndex, token ->
            if (tokenIndex > 0) cursor += 1
            val start = cursor
            cursor += token.length
            ranges.add(start until cursor)
        }
        val canonicalText = toks.joinToString(" ")
        require(canonicalText == dbText.trim()) {
            "Unexpected whitespace in canonical Quran text at ${a.surahId}:${a.ayahNumber}"
        }
        val w = WordMap.fromRanges(ranges)
        val f = toks.map { ArabicNormalizer.fold(it) }
        IndexedAyah(
            ayah = a,
            wordList = toks,
            text = canonicalText,
            words = w,
            k1 = f,
            k2 = f.map { ArabicNormalizer.skeleton1(it) },
            k3 = f.map { ArabicNormalizer.skeleton2(it) }
        )
    }

    private val byKey = HashMap<Int, IndexedAyah>(8192).also { m ->
        all.forEach { m[it.ayah.surahId * 1000 + it.ayah.ayahNumber] = it }
    }

    private val byPage: Map<Int, List<IndexedAyah>> =
        all.groupBy { it.ayah.page }

    val maxPage: Int = all.maxOfOrNull { it.ayah.page } ?: 604

    fun get(surah: Int, ayah: Int): IndexedAyah? = byKey[surah * 1000 + ayah]

    fun pageOf(surah: Int, ayah: Int): Int = get(surah, ayah)?.ayah?.page ?: 1

    fun juzOf(surah: Int, ayah: Int): Int = get(surah, ayah)?.ayah?.juz ?: 1

    fun ayahsOnPage(page: Int): List<IndexedAyah> = byPage[page].orEmpty()

    fun firstOnPage(page: Int): AyahEntity? = byPage[page]?.firstOrNull()?.ayah

    fun ayahCount(surah: Int): Int = all.count { it.ayah.surahId == surah }

    /** Next ayah in mushaf order (crosses surahs) or null at the end. */
    fun next(surah: Int, ayah: Int): AyahEntity? {
        val cur = get(surah, ayah) ?: return null
        val idx = cur.ayah.id - all.first().ayah.id
        return all.getOrNull(idx + 1)?.ayah
    }
}
