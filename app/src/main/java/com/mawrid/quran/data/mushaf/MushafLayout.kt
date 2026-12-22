package com.mawrid.quran.data.mushaf

/**
 * Madinah 15-line line breaks loaded from assets/madani_lines.bin.
 * Resolves compact word ranges through [QuranIndex]; does not hold Arabic text.
 */


import android.content.Context
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** A word in QPC/Quran.com numbering: [word] is 1-based inside the ayah. */
data class WordRef(val surah: Int, val ayah: Int, val word: Int) {
    val location: String get() = "$surah:$ayah:$word"
}

sealed class MushafLine {
    data class SurahHeader(val surah: Int) : MushafLine()
    object Basmala : MushafLine()
    data class Words(val words: List<WordRef>) : MushafLine()
}

/**
 * Line breaks of the Madinah 15-line mushaf (604 pages), bundled as a 50 KB table
 * (assets/madani_lines.bin): per page, per line - surah header, basmala, or "first word .. last word".
 * The 15-line word ranges are retained; Quran text and the matching KFGQPC Uthmani font are bundled.
 * Verified: every ayah lands on the same page as in quran_hafs.db (6,236 / 6,236).
 */
class MushafLayout private constructor(
    private val pages: List<List<IntArray>>
) {
    val pageCount: Int get() = pages.size

    /** Resolve the compact table into real words using the in-memory Quran index. */
    fun lines(page: Int, index: QuranIndex): List<MushafLine> {
        val raw = pages.getOrNull(page - 1) ?: return emptyList()
        val out = ArrayList<MushafLine>(raw.size)
        for (l in raw) {
            when (l[0]) {
                H -> out.add(MushafLine.SurahHeader(l[1]))
                B -> out.add(MushafLine.Basmala)
                else -> out.add(MushafLine.Words(expand(l, index)))
            }
        }
        return out
    }

    private fun expand(l: IntArray, index: QuranIndex): List<WordRef> {
        val (s1, a1, w1, s2, a2, w2) = Six(l[1], l[2], l[3], l[4], l[5], l[6])
        val out = ArrayList<WordRef>(12)
        var s = s1
        var a = a1
        var first = true
        while (true) {
            val ia = index.get(s, a) ?: break
            val from = if (first) w1 else 1
            val to = if (s == s2 && a == a2) w2 else ia.words.wordCount
            for (w in from..to) out.add(WordRef(s, a, w))
            if (s == s2 && a == a2) break
            val n = index.next(s, a) ?: break
            s = n.surahId
            a = n.ayahNumber
            first = false
        }
        return out
    }

    private data class Six(val a: Int, val b: Int, val c: Int, val d: Int, val e: Int, val f: Int)

    companion object {
        private const val H = 0
        private const val B = 1
        private const val T = 2

        @Volatile private var cached: MushafLayout? = null

        suspend fun load(context: Context): MushafLayout {
            cached?.let { return it }
            return withContext(Dispatchers.IO) {
                val text = com.mawrid.quran.util.AssetData.readText(context, "madani_lines.bin")
                val arr = JSONObject(text).getJSONArray("pages")
                val pages = ArrayList<List<IntArray>>(arr.length())
                for (p in 0 until arr.length()) {
                    val pg = arr.getJSONArray(p)
                    val lines = ArrayList<IntArray>(pg.length())
                    for (i in 0 until pg.length()) {
                        val l = pg.getJSONArray(i)
                        when (l.getString(0)) {
                            "h" -> lines.add(intArrayOf(H, l.getInt(1)))
                            "b" -> lines.add(intArrayOf(B))
                            else -> lines.add(intArrayOf(T, l.getInt(1), l.getInt(2), l.getInt(3), l.getInt(4), l.getInt(5), l.getInt(6)))
                        }
                    }
                    pages.add(lines)
                }
                MushafLayout(pages).also { cached = it }
            }
        }
    }
}
