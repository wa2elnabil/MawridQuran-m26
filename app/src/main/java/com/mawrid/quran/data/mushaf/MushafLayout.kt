
package com.mawrid.quran.data.mushaf

import android.content.Context
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A 1-based Unicode Quran word reference. */
data class WordRef(
    val surah: Int,
    val ayah: Int,
    val word: Int
) {
    val location: String
        get() = "$surah:$ayah:$word"
}

sealed class MushafLine {
    data class SurahHeader(val surah: Int) : MushafLine()
    object Basmala : MushafLine()
    data class Words(val words: List<WordRef>) : MushafLine()
}

/**
 * Exact QPC V4 / Madinah 1441H page and line boundaries.
 *
 * The page line table uses global word IDs. These are mapped to
 * Unicode Quran word references from the matching words.csv file.
 *
 * Arabic display text itself is supplied by QpcText, which reads
 * the Unicode words from that same QPC V4 data source.
 */
class MushafLayout private constructor(
    private val pages: List<List<MushafLine>>
) {

    val pageCount: Int
        get() = pages.size

    /**
     * Return the original printed line structure for this page.
     *
     * The index is used to validate that every mapped word exists
     * in the canonical Unicode Quran index.
     */
    fun lines(
        page: Int,
        index: QuranIndex
    ): List<MushafLine> {
        val result = pages.getOrNull(page - 1)
            ?: return emptyList()

        for (line in result) {
            if (line !is MushafLine.Words) continue

            for (word in line.words) {
                val ayah = index.get(word.surah, word.ayah)

                require(ayah != null) {
                    "Missing Unicode ayah at ${word.location}"
                }

                require(word.word in 1..ayah.words.wordCount) {
                    "Invalid Unicode word reference at ${word.location}"
                }
            }
        }

        return result
    }

    companion object {

        @Volatile
        private var cached: MushafLayout? = null

        suspend fun load(context: Context): MushafLayout {
            cached?.let { return it }

            return withContext(Dispatchers.IO) {
                cached?.let {
                    return@withContext it
                }

                val wordRefs = loadWordReferences(context)
                val pages = loadPageLines(context, wordRefs)

                MushafLayout(pages).also {
                    cached = it
                }
            }
        }

        /**
         * Read the Unicode word locations from the same QPC V4
         * words.csv file used by QpcText.
         *
         * Printed ayah-number tokens are deliberately excluded.
         * The Unicode renderer adds the ayah marker after the
         * final actual word of each ayah.
         */
        private fun loadWordReferences(
            context: Context
        ): Map<Int, WordRef> {
            val result = HashMap<Int, WordRef>(84000)

            context.assets.open("qpc/words.csv").bufferedReader(
                Charsets.UTF_8
            ).useLines { lines ->

                val iterator = lines.iterator()

                require(iterator.hasNext()) {
                    "QPC words.csv is empty"
                }

                iterator.next()

                while (iterator.hasNext()) {
                    val row = iterator.next()
                    if (row.isBlank()) continue

                    val fields = row.split(',', limit = 6)

                    require(fields.size == 6) {
                        "Invalid QPC word record: $row"
                    }

                    val id = fields[0].toIntOrNull()
                        ?: error("Invalid QPC word ID")

                    val surah = fields[2].toIntOrNull()
                        ?: error("Invalid QPC surah")

                    val ayah = fields[3].toIntOrNull()
                        ?: error("Invalid QPC ayah")

                    val word = fields[4].toIntOrNull()
                        ?: error("Invalid QPC word number")

                    val sourceText = fields[5]
                        .trim()
                        .removeSurrounding("\"")
                        .replace("\"\"", "\"")

                    if (isAyahMarker(sourceText)) {
                        continue
                    }

                    require(
                        result.put(
                            id,
                            WordRef(surah, ayah, word)
                        ) == null
                    ) {
                        "Duplicate QPC word ID: $id"
                    }
                }
            }

            require(result.size > 77000) {
                "Incomplete QPC Unicode word references: ${result.size}"
            }

            return result
        }

        /**
         * Read the original 604-page line table.
         *
         * Each ayah line is reconstructed using the exact
         * first_word_id and last_word_id values from QPC V4.
         */
        private fun loadPageLines(
            context: Context,
            wordRefs: Map<Int, WordRef>
        ): List<List<MushafLine>> {

            val pages = Array(605) {
                ArrayList<Pair<Int, MushafLine>>(15)
            }

            val seenWordIds = HashSet<Int>(wordRefs.size)

            context.assets.open(
                "qpc/page_lines.csv"
            ).bufferedReader(Charsets.UTF_8).useLines { lines ->

                val iterator = lines.iterator()

                require(iterator.hasNext()) {
                    "QPC page_lines.csv is empty"
                }

                val header = iterator.next()

                require(
                    header.startsWith(
                        "page_number,line_number,line_type"
                    )
                ) {
                    "Unexpected QPC page_lines.csv header"
                }

                while (iterator.hasNext()) {
                    val row = iterator.next()
                    if (row.isBlank()) continue

                    val fields = row.split(',', limit = 7)

                    require(fields.size == 7) {
                        "Invalid QPC page line: $row"
                    }

                    val page = fields[0].toIntOrNull()
                        ?: error("Invalid QPC page number")

                    val lineNumber = fields[1].toIntOrNull()
                        ?: error("Invalid QPC line number")

                    val type = fields[2].trim()

                    require(page in 1..604) {
                        "Invalid QPC page: $page"
                    }

                    require(lineNumber in 1..15) {
                        "Invalid QPC line number: $page:$lineNumber"
                    }

                    val line = when (type) {

                        "surah_name" -> {
                            val surah = fields[6].toIntOrNull()
                                ?: error(
                                    "Missing surah number at page $page"
                                )

                            require(surah in 1..114) {
                                "Invalid surah header at page $page"
                            }

                            MushafLine.SurahHeader(surah)
                        }

                        "basmallah" -> {
                            MushafLine.Basmala
                        }

                        "ayah" -> {
                            val first = fields[4].toIntOrNull()
                                ?: error(
                                    "Missing first word ID at page $page"
                                )

                            val last = fields[5].toIntOrNull()
                                ?: error(
                                    "Missing last word ID at page $page"
                                )

                            require(first > 0 && last >= first) {
                                "Invalid word range at page $page"
                            }

                            val words = ArrayList<WordRef>(
                                last - first + 1
                            )

                            for (id in first..last) {
                                val ref = wordRefs[id] ?: continue

                                require(seenWordIds.add(id)) {
                                    "Duplicate QPC word in page layout: $id"
                                }

                                words.add(ref)
                            }

                            require(words.isNotEmpty()) {
                                "Empty Unicode line at page $page"
                            }

                            MushafLine.Words(words)
                        }

                        else -> {
                            error(
                                "Unknown QPC line type '$type' " +
                                    "at page $page, line $lineNumber"
                            )
                        }
                    }

                    pages[page].add(lineNumber to line)
                }
            }

            val result = ArrayList<List<MushafLine>>(604)

            for (page in 1..604) {
                val pageLines = pages[page]
                    .sortedBy { it.first }
                    .map { it.second }

                require(pageLines.isNotEmpty()) {
                    "Missing QPC layout for page $page"
                }

                require(pageLines.size <= 15) {
                    "Too many lines on QPC page $page"
                }

                result.add(pageLines)
            }

            require(seenWordIds.size == wordRefs.size) {
                "QPC page layout does not cover all Unicode words: " +
                    "mapped=${seenWordIds.size}, " +
                    "available=${wordRefs.size}"
            }

            return result
        }

        private fun isAyahMarker(text: String): Boolean {
            if (text.isBlank()) return false

            return text.all {
                it in '٠'..'٩' ||
                    it in '0'..'9' ||
                    it == '۝'
            }
        }
    }
}
