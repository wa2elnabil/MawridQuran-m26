package com.mawrid.quran.data.resources

import com.mawrid.quran.data.entity.TafsirEntity
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Strict King Fahd Complex Tafsir al-Muyassar 3.0 archive importer.
 *
 * Reads only the aya_tafseer column. Quran text columns in the source archive
 * are deliberately ignored. The CSV parser supports quoted delimiters,
 * escaped quotes and embedded newlines. No records are returned until every
 * canonical ayah key is present exactly once with non-empty tafsir text.
 */
internal object KingFahdTafsirImporter {
    private const val EXPECTED_AYAHS = 6236
    private const val CSV_NAME = "tafseerMouaser_v03.csv"

    fun readArchive(input: InputStream, expectedBySurah: Map<Int, Set<Int>>): List<TafsirEntity> {
        require(expectedBySurah.size == 114) { "Expected all 114 canonical surahs" }
        require(expectedBySurah.values.sumOf { it.size } == EXPECTED_AYAHS) {
            "Canonical index does not contain exactly 6,236 ayahs"
        }
        ZipInputStream(input, Charsets.UTF_8).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.substringAfterLast('/').equals(CSV_NAME, true)) {
                    val csv = zip.readBytes().toString(Charsets.UTF_8).removePrefix("\uFEFF")
                    zip.closeEntry()
                    return parseCsv(csv, expectedBySurah)
                }
                zip.closeEntry()
            }
        }
        throw IllegalArgumentException("Archive does not contain $CSV_NAME")
    }

    internal fun parseCsv(csv: String, expectedBySurah: Map<Int, Set<Int>>): List<TafsirEntity> {
        val delimiter = detectDelimiter(csv.lineSequence().firstOrNull().orEmpty())
        val rows = parseRecords(csv, delimiter)
        require(rows.isNotEmpty()) { "Tafsir CSV is empty" }
        val columns = rows.first().mapIndexed { i, value -> normalize(value) to i }.toMap()
        val surahCol = column(columns, "sura_no", "surah_no", "sura", "surah")
        val ayahCol = column(columns, "aya_no", "ayah_no", "aya", "ayah")
        val textCol = column(columns, "aya_tafseer", "aya_tafsir", "ayah_tafsir", "tafsir")

        val expected = expectedBySurah.flatMap { (s, ayahs) -> ayahs.map { s to it } }.toHashSet()
        val seen = HashSet<Pair<Int, Int>>(EXPECTED_AYAHS)
        val output = ArrayList<TafsirEntity>(EXPECTED_AYAHS)
        for (row in rows.drop(1)) {
            if (row.all(String::isBlank)) continue
            val surah = row.getOrNull(surahCol)?.trim()?.toIntOrNull()
                ?: throw IllegalArgumentException("Invalid surah number in CSV")
            val ayah = row.getOrNull(ayahCol)?.trim()?.toIntOrNull()
                ?: throw IllegalArgumentException("Invalid ayah number in CSV")
            val key = surah to ayah
            require(key in expected) { "Unexpected ayah key $surah:$ayah" }
            require(seen.add(key)) { "Duplicate ayah key $surah:$ayah" }
            val text = clean(row.getOrNull(textCol).orEmpty())
            require(text.isNotBlank()) { "Empty tafsir at $surah:$ayah" }
            output += TafsirEntity(
                tafsirId = StaticContentCatalog.KING_FAHD_MUYASSAR_ID,
                surahId = surah,
                ayahNumber = ayah,
                text = text
            )
        }
        val missing = expected - seen
        require(missing.isEmpty()) {
            "Incomplete tafsir: ${seen.size}/${expected.size}; missing ${missing.firstOrNull()}"
        }
        require(output.size == expected.size) { "Expected exactly ${expected.size} tafsir records" }
        return output
    }

    private fun column(columns: Map<String, Int>, vararg candidates: String): Int =
        candidates.firstNotNullOfOrNull(columns::get)
            ?: throw IllegalArgumentException("Missing required CSV column: ${candidates.first()}")

    private fun normalize(value: String): String =
        value.trim().removePrefix("\uFEFF").lowercase()
            .replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun detectDelimiter(line: String): Char {
        val candidates = listOf(',', ';', '\t', '|')
        return candidates.maxByOrNull { candidate ->
            var quoted = false
            var count = 0
            var i = 0
            while (i < line.length) {
                when (line[i]) {
                    '"' -> {
                        if (quoted && i + 1 < line.length && line[i + 1] == '"') i++
                        else quoted = !quoted
                    }
                    candidate -> if (!quoted) count++
                }
                i++
            }
            count
        }?.takeIf { delimiter -> line.contains(delimiter) } ?: ','
    }

    /** RFC-4180-style field parser; supports line breaks inside quoted fields. */
    private fun parseRecords(source: String, delimiter: Char): List<List<String>> {
        val records = ArrayList<List<String>>()
        val row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < source.length) {
            val char = source[i]
            when {
                char == '"' && quoted && i + 1 < source.length && source[i + 1] == '"' -> {
                    field.append('"'); i++
                }
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> {
                    row += field.toString(); field.setLength(0)
                }
                (char == '\n' || char == '\r') && !quoted -> {
                    row += field.toString(); field.setLength(0)
                    if (row.any(String::isNotBlank)) records += row.toList()
                    row.clear()
                    if (char == '\r' && i + 1 < source.length && source[i + 1] == '\n') i++
                }
                else -> field.append(char)
            }
            i++
        }
        require(!quoted) { "CSV has an unterminated quoted field" }
        row += field.toString()
        if (row.any(String::isNotBlank)) records += row.toList()
        return records
    }

    private fun clean(value: String): String =
        value.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<[^>]*>"), "")
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace(Regex("[\\t\\r\\n ]+"), " ")
            .trim()
}
