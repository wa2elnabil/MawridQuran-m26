package com.mawrid.quran.data.tajweed

/**
 * Loads precomputed tajweed annotations (rule + offsets into text_uthmani).
 * Legacy UTF-16 offsets are translated to the official King Fahd Unicode source.
 */


import android.content.Context
import android.util.Log
import com.mawrid.quran.data.search.IndexedAyah
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

data class TajweedSpan(
    val start: Int,
    val end: Int,
    val rule: String
)

/**
 * Loads the Quran Tajweed Engine's precomputed Hafs annotations.
 *
 * Offsets are UTF-16 indices into the matching engine Uthmani text. No character-cluster mapping
 * or cross-source TajweedMapper is used. The text and annotation assets are versioned together.
 */
class TajweedRepository private constructor(
    private val byAyah: Map<Pair<Int, Int>, List<TajweedSpan>>
) {
    constructor(context: Context) : this(load(context))

    fun spans(surahId: Int, ayahNumber: Int): List<TajweedSpan> =
        byAyah[surahId to ayahNumber].orEmpty()

    private val checkedCache = ConcurrentHashMap<Int, List<TajweedSpan>>()

    /** Annotation offsets are already aligned with [IndexedAyah.text]. */
    fun spansFor(ia: IndexedAyah): List<TajweedSpan> =
        checkedCache.getOrPut(ia.ayah.id) {
            val source = spans(ia.ayah.surahId, ia.ayah.ayahNumber)
            val mapped = source.mapNotNull { span ->
                if (
                    span.start < 0 ||
                    span.end <= span.start ||
                    span.start >= ia.sourceOffsetMap.size ||
                    span.end >= ia.sourceOffsetMap.size
                ) return@mapNotNull null
                val start = ia.mapSourceOffset(span.start)
                val end = ia.mapSourceOffset(span.end)
                if (start >= end) null else TajweedSpan(start, end, span.rule)
            }
            TajweedSnap.snap(ia.text, mapped.filter {
                it.start >= 0 && it.start < it.end && it.end <= ia.text.length
            })
        }

    companion object {
        private const val TAG = "TajweedRepository"

        fun empty(): TajweedRepository = TajweedRepository(emptyMap())

        private fun load(context: Context): Map<Pair<Int, Int>, List<TajweedSpan>> {
            val root = JSONArray(
                com.mawrid.quran.util.RawData.readText(context, com.mawrid.quran.R.raw.engine_hafs_tajweed)
            )
            require(root.length() == 6236) {
                "Expected Tajweed annotations for 6,236 ayahs, found ${root.length()}"
            }
            val map = HashMap<Pair<Int, Int>, List<TajweedSpan>>(6400)
            for (i in 0 until root.length()) {
                val obj = root.getJSONObject(i)
                val s = obj.getInt("s")
                val a = obj.getInt("a")
                require(s in 1..114 && a in 1..286) {
                    "Invalid Tajweed ayah key: $s:$a"
                }
                val arr = obj.getJSONArray("n")
                val list = ArrayList<TajweedSpan>(arr.length())
                for (j in 0 until arr.length()) {
                    val n = arr.getJSONObject(j)
                    val start = n.getInt("s")
                    val end = n.getInt("e")
                    val rule = n.getString("r")
                    require(start >= 0 && end > start && rule.isNotBlank()) {
                        "Invalid Tajweed span for $s:$a at annotation $j"
                    }
                    list.add(TajweedSpan(start, end, rule))
                }
                require(map.put(s to a, list) == null) {
                    "Duplicate Tajweed annotation for $s:$a"
                }
            }
            require(map.size == root.length()) {
                "Tajweed ayah-key integrity failure: ${map.size}/${root.length()}"
            }
            Log.i(TAG, "Loaded ${map.size} ayahs and ${map.values.sumOf { it.size }} Hafs Tajweed spans")
            return map
        }
    }
}
