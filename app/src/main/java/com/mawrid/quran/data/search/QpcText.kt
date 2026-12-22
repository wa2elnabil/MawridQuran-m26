package com.mawrid.quran.data.search

import android.content.Context
import org.json.JSONArray

/** Exact upstream ayah string plus independent, layout-only word boundaries. */
data class QpcAyahData(
    val surah: Int,
    val ayah: Int,
    val text: String,
    val layoutWords: List<String>,
    val tokenRanges: List<IntRange>
)

/**
 * Quran text is copied verbatim from Quran-Tajweed-Engine/data/quran.json (textArabic).
 * The separate layout file contains only word-boundary metadata for Mawrid's existing 604-page
 * line table. It never supplies, normalizes, joins, or modifies the displayed Quran text.
 */
object QpcText {
    fun load(context: Context): List<QpcAyahData> {
        val textRoot = JSONArray(com.mawrid.quran.util.RawData.readText(
            context, com.mawrid.quran.R.raw.engine_hafs_text
        ))
        val layoutRoot = JSONArray(com.mawrid.quran.util.RawData.readText(
            context, com.mawrid.quran.R.raw.engine_hafs_layout
        ))
        require(textRoot.length() == 6236 && layoutRoot.length() == 6236) {
            "Expected 6,236 canonical ayahs and layout records; found ${textRoot.length()} and ${layoutRoot.length()}"
        }
        val result = ArrayList<QpcAyahData>(6236)
        for (i in 0 until textRoot.length()) {
            val source = textRoot.getJSONObject(i)
            val layout = layoutRoot.getJSONObject(i)
            val surah = source.getInt("s")
            val ayah = source.getInt("a")
            require(layout.getInt("s") == surah && layout.getInt("a") == ayah) {
                "Quran/layout key mismatch at record $i"
            }
            val text = source.getString("t")
            val array = layout.getJSONArray("w")
            val words = ArrayList<String>(array.length())
            val ranges = ArrayList<IntRange>(array.length())
            var cursor = 0
            for (j in 0 until array.length()) {
                val word = array.getString(j)
                if (cursor < text.length && text[cursor] == ' ') cursor++
                require(word.isNotEmpty() && text.startsWith(word, cursor)) {
                    "Layout token does not match canonical text at $surah:$ayah word ${j + 1}"
                }
                ranges.add(cursor until cursor + word.length)
                words.add(word)
                cursor += word.length
                if (cursor < text.length && text[cursor] == ' ') cursor++
            }
            require(cursor == text.length) {
                "Layout tokens do not cover the exact canonical text at $surah:$ayah"
            }
            result.add(QpcAyahData(surah, ayah, text, words, ranges))
        }
        require(result.sumOf { it.layoutWords.size } == 77429) {
            "Madinah layout word count mismatch: ${result.sumOf { it.layoutWords.size }}"
        }
        return result
    }
}
