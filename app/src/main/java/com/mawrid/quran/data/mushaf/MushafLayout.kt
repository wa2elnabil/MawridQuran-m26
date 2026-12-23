
package com.mawrid.quran.data.mushaf

import android.content.Context
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A 1-based Unicode Quran word reference. */
data class WordRef(
    val surah: Int,
    val ayah: Int,
    val word: Int,
    val markerAfter: String? = null
) {
    val location: String
        get() = "$surah:$ayah:$word"
}

sealed class MushafLine {
    data class SurahHeader(val surah: Int) : MushafLine()
    object Basmala : MushafLine()
    data class Words(
        val words: List<WordRef>,
        val centered: Boolean
    ) : MushafLine()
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
         * Preserve every QPC token, including ayah markers.
         * The line table's global ID ranges include both words and markers.
         */
        private sealed class QpcToken {
            data class Word(val ref: WordRef) : QpcToken()

            data class Marker(
                val surah: Int,
                val ayah: Int,
                val word: Int,
                val text: String
            ) : QpcToken()
        }

        private fun loadWordReferences(
            context: Context
        ): Map<Int, QpcToken> {
            val result = HashMap<Int, QpcToken>(84000)
            var markerCount = 0

            context.assets.open("qpc/words.csv").bufferedReader(
                Charsets.UTF_8
            ).useLines { lines ->

                val iterator = lines.iterator()

                require(iterator.hasNext()) {
                    "QPC words.csv is empty"
                }

                val header = iterator.next()
                require(header.startsWith("id,location,surah,ayah,word,text")) {
                    "Unexpected QPC words.csv header"
                }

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

                    require(surah in 1..114 && ayah > 0 && word > 0) {
                        "Invalid QPC location at token ID $id"
                    }

                    val sourceText = fields[5]
                        .trim()
                        .removeSurrounding("\"")
                        .replace("\"\"", "\"")

                    require(sourceText.isNotBlank()) {
                        "Empty QPC token at ID $id"
                    }

                    val token = if (isAyahMarker(sourceText)) {
                        markerCount++
                        QpcToken.Marker(surah, ayah, word, sourceText)
                    } else {
                        QpcToken.Word(WordRef(surah, ayah, word))
                    }

                    require(result.put(id, token) == null) {
                        "Duplicate QPC token ID: $id"
                    }
                }
            }

            require(result.size == 83668) {
                "Expected 83,668 QPC tokens; found ${result.size}"
            }

            require(markerCount == 6236) {
                "Expected 6,236 ayah markers; found $markerCount"
            }

            return result
        }

        /**
         * Read the original 604-page line table.
         *
         * Each line is reconstructed using the exact
         * first_word_id and last_word_id values from QPC V4.
         *
         * Ayah markers are attached to their preceding words,
         * even when the marker is at the beginning of another line.
         */
        private fun loadPageLines(
            context: Context,
            wordRefs: Map<Int, QpcToken>
        ): List<List<MushafLine>> {

            val pages = Array(605) {
                ArrayList<Pair<Int, MushafLine>>(15)
            }

            val seenWordIds = HashSet<Int>(wordRefs.size)
            var previousTokenId = 0

            // Remember the last actual Quran word, not the last token.
            var previousWord: WordRef? = null
            var previousWordPage = 0
            var previousWordLine = 0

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

                    val centered = when (fields[3].trim()) {
                        "1" -> true
                        "0" -> false
                        else -> error(
                            "Invalid alignment at $page:$lineNumber"
                        )
                    }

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
                                val token = wordRefs[id] ?: error(
                                    "Missing QPC token $id at $page:$lineNumber"
                                )

                                require(id == previousTokenId + 1) {
                                    "QPC token order gap: expected " +
                                        "${previousTokenId + 1}, found $id"
                                }

                                previousTokenId = id

                                require(seenWordIds.add(id)) {
                                    "Duplicate QPC token in page layout: $id"
                                }

                                when (token) {

                                    is QpcToken.Word -> {
                                        words.add(token.ref)

                                        previousWord = token.ref
                                        previousWordPage = page
                                        previousWordLine = lineNumber
                                    }

                                    is QpcToken.Marker -> {
                                        val previous = previousWord
                                            ?: error(
                                                "Ayah marker without preceding word at ID $id"
                                            )

                                        require(
                                            previous.surah == token.surah &&
                                                previous.ayah == token.ayah &&
                                                previous.word + 1 == token.word &&
                                                previous.markerAfter == null &&
                                                markerNumber(token.text) == token.ayah
                                        ) {
                                            "Invalid ayah marker placement at QPC token $id"
                                        }

                                        val markedPrevious = previous.copy(
                                            markerAfter = token.text
                                        )

                                        if (
                                            previousWordPage == page &&
                                            previousWordLine == lineNumber
                                        ) {
                                            // The preceding word is on this line.
                                            require(words.isNotEmpty()) {
                                                "Missing preceding word on current line at ID $id"
                                            }

                                            words[words.lastIndex] =
                                                markedPrevious
                                        } else {
                                            // The preceding word belongs to an earlier line.
                                            // Update that already-created line without
                                            // changing its position or line boundaries.
                                            val previousRows =
                                                pages[previousWordPage]

                                            val previousRowIndex =
                                                previousRows.indexOfLast {
                                                    it.first == previousWordLine
                                                }

                                            require(previousRowIndex >= 0) {
                                                "Cannot find preceding word line " +
                                                    "$previousWordPage:$previousWordLine " +
                                                    "for marker ID $id"
                                            }

                                            val previousLine =
                                                previousRows[previousRowIndex].second

                                            require(
                                                previousLine is MushafLine.Words
                                            ) {
                                                "Preceding word is not on a Quran text line " +
                                                    "for marker ID $id"
                                            }

                                            val updatedWords =
                                                previousLine.words.toMutableList()

                                            require(updatedWords.isNotEmpty()) {
                                                "Preceding Quran line has no words " +
                                                    "for marker ID $id"
                                            }

                                            require(
                                                updatedWords.last() == previous
                                            ) {
                                                "Preceding word mismatch for marker ID $id"
                                            }

                                            updatedWords[updatedWords.lastIndex] =
                                                markedPrevious

                                            previousRows[previousRowIndex] =
                                                previousWordLine to
                                                    previousLine.copy(
                                                        words = updatedWords
                                                    )
                                        }

                                        // Keep the updated reference so that
                                        // subsequent validation sees the marker.
                                        previousWord = markedPrevious
                                    }
                                }
                            }

                            require(words.isNotEmpty()) {
                                "Empty Unicode line at page $page"
                            }

                            MushafLine.Words(words, centered)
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
                val orderedRows = pages[page].sortedBy { it.first }

                require(
                    orderedRows.map { it.first } ==
                        (1..orderedRows.size).toList()
                ) {
                    "Missing or duplicate line number on page $page"
                }

                val pageLines = orderedRows.map { it.second }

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

            require(previousTokenId == wordRefs.size) {
                "QPC layout ends at token $previousTokenId; " +
                    "expected ${wordRefs.size}"
            }

            return result
        }

        private fun markerNumber(text: String): Int? {
            val digits = text.filterNot { it == '۝' }.map { char ->
                if (char in '٠'..'٩') {
                    ('0'.code + char.code - '٠'.code).toChar()
                } else {
                    char
                }
            }.joinToString("")

            return digits.toIntOrNull()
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
