
package com.mawrid.quran.data.mushaf

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException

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
        val centered: Boolean,
        val leadingMarker: String? = null
    ) : MushafLine()
}

private data class LayoutToken(
    val id: Int,
    val surah: Int,
    val ayah: Int,
    val word: Int,
    val marker: Boolean
)

private data class LayoutRow(
    val page: Int,
    val line: Int,
    val type: String,
    val centered: Boolean,
    val first: Int?,
    val last: Int?,
    val surah: Int
)

class MushafLayout private constructor(
    private val pages: List<List<MushafLine>>
) {

    val pageCount: Int
        get() = pages.size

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
            cached?.let {
                return it
            }

            return withContext(Dispatchers.IO) {
                cached?.let {
                    return@withContext it
                }

                val tokens = loadGlyphRecords(context)
                val rows = loadDatabaseRows(context)
                val pages = buildPages(tokens, rows)

                MushafLayout(pages).also {
                    cached = it
                }
            }
        }

        private fun arabicDigits(value: Int): String {
            return value.toString().map { digit ->
                if (digit in '0'..'9') {
                    ('٠'.code + digit.code - '0'.code).toChar()
                } else {
                    digit
                }
            }.joinToString("")
        }

        private fun markerText(ayah: Int): String =
            "۝${arabicDigits(ayah)}"

        private fun loadGlyphRecords(
            context: Context
        ): Map<Int, LayoutToken> {
            // Use the exact metadata files consumed by MadinahPack/QPC.
            // Separate Unicode copies could become stale after app updates and
            // silently assign words to different line rows.
            val metadataDir = File(context.filesDir, "madinah/qpc-v4/metadata")
            val jsonFile = File(metadataDir, "glyphs.json")

            if (!jsonFile.isFile || jsonFile.length() < 1_000_000L) {
                jsonFile.parentFile?.mkdirs()

                context.assets.open("qpc/v4/glyphs.json").use { input ->
                    jsonFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }

            val json = JSONObject(
                jsonFile.readText(Charsets.UTF_8)
            )

            val result = HashMap<Int, LayoutToken>(90_000)
            val maxIdByAyah = HashMap<String, Int>(7_000)

            val iterator = json.keys()

            while (iterator.hasNext()) {
                val key = iterator.next()
                val item = json.getJSONObject(key)

                val id = item.getInt("id")
                val surah = item.getString("surah").toInt()
                val ayah = item.getString("ayah").toInt()
                val word = item.getString("word").toInt()

                require(id > 0)
                require(surah in 1..114)
                require(ayah > 0)
                require(word > 0)
                require(item.getString("text").isNotEmpty())

                val token = LayoutToken(
                    id = id,
                    surah = surah,
                    ayah = ayah,
                    word = word,
                    marker = false
                )

                require(result.put(id, token) == null) {
                    "Duplicate QPC glyph ID: $id"
                }

                val keyForAyah = "$surah:$ayah"
                val oldMax = maxIdByAyah[keyForAyah] ?: 0

                if (id > oldMax) {
                    maxIdByAyah[keyForAyah] = id
                }
            }

            require(result.size == 83_668) {
                "Expected 83,668 QPC glyph records; found ${result.size}"
            }

            // The last glyph record for an ayah is its printed marker.
            for (markerId in maxIdByAyah.values) {
                val old = result[markerId] ?: continue
                result[markerId] = old.copy(marker = true)
            }

            return result
        }

        private fun loadDatabaseRows(
            context: Context
        ): List<LayoutRow> {
            // Keep the SQLite layout in the same metadata directory used by
            // MadinahPack and loadGlyphRecords.
            val metadataDir = File(context.filesDir, "madinah/qpc-v4/metadata")
            val databaseFile = File(metadataDir, "layout.sqlite")

            if (!databaseFile.isFile || databaseFile.length() < 10_000L) {
                databaseFile.parentFile?.mkdirs()
                val temporary = File(databaseFile.parentFile, "layout.sqlite.unicode.tmp")
                try {
                    context.assets.open("qpc/v4/layout.sqlite").use { input ->
                        temporary.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (!temporary.renameTo(databaseFile)) {
                        databaseFile.delete()
                        if (!temporary.renameTo(databaseFile)) {
                            throw IOException("Could not install shared QPC V4 layout database")
                        }
                    }
                } finally {
                    temporary.delete()
                }
            }

            if (databaseFile.length() < 10_000L) {
                throw IOException("Invalid QPC V4 layout database")
            }

            val database = SQLiteDatabase.openDatabase(
                databaseFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )

            val result = ArrayList<LayoutRow>(10_000)

            try {
                val columns = HashSet<String>()

                database.rawQuery(
                    "PRAGMA table_info(pages)",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        columns.add(cursor.getString(1))
                    }
                }

                fun requiredColumn(name: String): String {
                    require(name in columns) {
                        "layout.sqlite pages table is missing '$name'"
                    }
                    return name
                }

                val pageCol = requiredColumn("page_number")
                val lineCol = requiredColumn("line_number")
                val typeCol = requiredColumn("line_type")
                val centeredCol = requiredColumn("is_centered")
                val firstCol = requiredColumn("first_word_id")
                val lastCol = requiredColumn("last_word_id")
                val surahCol = requiredColumn("surah_number")

                val sql = """
                    SELECT
                        $pageCol,
                        $lineCol,
                        $typeCol,
                        $centeredCol,
                        $firstCol,
                        $lastCol,
                        $surahCol
                    FROM pages
                    ORDER BY $pageCol, $lineCol
                """.trimIndent()

                database.rawQuery(sql, null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val page = cursor.getInt(0)
                        val line = cursor.getInt(1)
                        val type = cursor.getString(2).orEmpty()
                        val centeredValue = cursor.getString(3).orEmpty()

                        val centered =
                            centeredValue == "1" ||
                                centeredValue.equals("true", true)

                        val first = if (cursor.isNull(4)) {
                            null
                        } else {
                            cursor.getInt(4)
                        }

                        val last = if (cursor.isNull(5)) {
                            null
                        } else {
                            cursor.getInt(5)
                        }

                        val surah = if (cursor.isNull(6)) {
                            0
                        } else {
                            cursor.getInt(6)
                        }

                        require(page in 1..604)
                        require(line in 1..15)

                        result.add(
                            LayoutRow(
                                page = page,
                                line = line,
                                type = type,
                                centered = centered,
                                first = first,
                                last = last,
                                surah = surah
                            )
                        )
                    }
                }
            } finally {
                database.close()
            }

            require(result.isNotEmpty()) {
                "The QPC V4 database contains no page lines"
            }

            return result
        }

        private fun buildPages(
            tokens: Map<Int, LayoutToken>,
            rows: List<LayoutRow>
        ): List<List<MushafLine>> {
            val pageRows = Array(605) {
                ArrayList<Pair<Int, MushafLine>>(15)
            }

            val seenIds = HashSet<Int>(tokens.size)

            var previousTokenId = 0
            var previousWord: WordRef? = null

            for (row in rows) {
                val line = when (row.type.lowercase()) {
                    "surah_name",
                    "surah-name",
                    "surah_header",
                    "surah-header" -> {
                        require(row.surah in 1..114) {
                            "Invalid surah header on page ${row.page}"
                        }

                        MushafLine.SurahHeader(row.surah)
                    }

                    "basmallah",
                    "basmala" -> {
                        MushafLine.Basmala
                    }

                    "ayah",
                    "text" -> {
                        val first = row.first
                            ?: error(
                                "Missing first word ID at ${row.page}:${row.line}"
                            )

                        val last = row.last
                            ?: error(
                                "Missing last word ID at ${row.page}:${row.line}"
                            )

                        require(first > 0 && last >= first) {
                            "Invalid word range at ${row.page}:${row.line}"
                        }

                        val words = ArrayList<WordRef>(
                            (last - first + 1).coerceAtMost(50)
                        )

                        var leadingMarker: String? = null

                        for (id in first..last) {
                            val token = tokens[id] ?: error(
                                "Missing QPC glyph record $id at " +
                                    "${row.page}:${row.line}"
                            )

                            require(id == previousTokenId + 1) {
                                "QPC token order gap: expected " +
                                    "${previousTokenId + 1}, found $id"
                            }

                            previousTokenId = id

                            require(seenIds.add(id)) {
                                "Duplicate QPC token ID: $id"
                            }

                            if (!token.marker) {
                                val ref = WordRef(
                                    surah = token.surah,
                                    ayah = token.ayah,
                                    word = token.word
                                )

                                words.add(ref)
                                previousWord = ref
                            } else {
                                val previous = previousWord
                                    ?: error(
                                        "Ayah marker without preceding word at ID $id"
                                    )

                                require(
                                    previous.surah == token.surah &&
                                        previous.ayah == token.ayah &&
                                        previous.word + 1 == token.word
                                ) {
                                    "Invalid ayah marker placement at ID $id"
                                }

                                val marker = markerText(token.ayah)

                                if (words.isEmpty()) {
                                    // Preserve a marker at the start of its
                                    // original line. Never move it backwards.
                                    leadingMarker = marker
                                } else {
                                    val lastWord = words.last()

                                    require(
                                        lastWord.surah == previous.surah &&
                                            lastWord.ayah == previous.ayah &&
                                            lastWord.word == previous.word
                                    ) {
                                        "Marker does not follow the last line word"
                                    }

                                    words[words.lastIndex] =
                                        lastWord.copy(markerAfter = marker)

                                    previousWord = words.last()
                                }
                            }
                        }

                        require(words.isNotEmpty() || leadingMarker != null) {
                            "Empty QPC text line at ${row.page}:${row.line}"
                        }

                        MushafLine.Words(
                            words = words,
                            centered = row.centered,
                            leadingMarker = leadingMarker
                        )
                    }

                    else -> {
                        error(
                            "Unknown QPC line type '${row.type}' " +
                                "at ${row.page}:${row.line}"
                        )
                    }
                }

                pageRows[row.page].add(row.line to line)
            }

            val result = ArrayList<List<MushafLine>>(604)

            for (page in 1..604) {
                val ordered = pageRows[page].sortedBy {
                    it.first
                }

                require(ordered.isNotEmpty()) {
                    "Missing QPC layout for page $page"
                }

                require(
                    ordered.map { it.first } ==
                        (1..ordered.size).toList()
                ) {
                    "Missing or duplicate line number on page $page"
                }

                require(ordered.size <= 15) {
                    "Too many lines on page $page"
                }

                result.add(ordered.map { it.second })
            }

            require(seenIds.size == tokens.size) {
                "QPC layout does not cover all glyph records: " +
                    "mapped=${seenIds.size}, available=${tokens.size}"
            }

            require(previousTokenId == tokens.size) {
                "QPC layout ends at ID $previousTokenId; " +
                    "expected ${tokens.size}"
            }

            return result
        }
    }
}
