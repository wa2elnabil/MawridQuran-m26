package com.mawrid.quran.data.search

import android.content.Context

/** Official Unicode ayah text aligned to stable QPC V4 word indices. */
data class QpcAyahData(
    val surah: Int,
    val ayah: Int,
    val text: String,
    val layoutWords: List<String>,
    val tokenRanges: List<IntRange>,
    val searchWords: List<String>,
    val sourceOffsetMap: IntArray
)

/** King Fahd Hafs Unicode 3.0 is the sole source of Unicode display text. */
object QpcText {
    private data class AyahWords(val surah: Int, val ayah: Int, val words: MutableList<String> = ArrayList())
    private data class Token(val value: String, val start: Int, val end: Int)

    fun load(context: Context): List<QpcAyahData> {
        val qpc = loadQpcWords(context)
        val official = loadOfficialText(context)
        require(qpc.size == 6236) { "Expected 6,236 QPC word-index ayahs" }
        require(official.size == 6236) { "Expected 6,236 King Fahd Unicode ayahs" }

        val result = qpc.values.map { source ->
            val text = official[source.surah * 1000 + source.ayah]
                ?: error("Missing official Unicode ayah " + source.surah + ":" + source.ayah)
            val aligned = align(source.words, text, source.surah, source.ayah)
            val oldText = source.words.joinToString(" ")
            QpcAyahData(
                source.surah, source.ayah, text, aligned.first, aligned.second,
                source.words.toList(), offsetMap(oldText, text)
            )
        }.sortedWith(compareBy<QpcAyahData> { it.surah }.thenBy { it.ayah })

        require(result.size == 6236)
        require(result.first().surah == 1 && result.first().ayah == 1)
        require(result.last().surah == 114 && result.last().ayah == 6)
        require(result.sumOf { it.searchWords.size } == 77432) { "Unexpected QPC word-index count" }
        return result
    }

    private fun loadQpcWords(context: Context): LinkedHashMap<Int, AyahWords> {
        val result = LinkedHashMap<Int, AyahWords>()
        context.assets.open("qpc/words.csv").bufferedReader(Charsets.UTF_8).useLines { lines ->
            val iterator = lines.iterator()
            require(iterator.hasNext() && iterator.next().startsWith("id,location,surah,ayah,word,text"))
            while (iterator.hasNext()) {
                val row = iterator.next()
                if (row.isBlank()) continue
                val fields = row.split(',', limit = 6)
                require(fields.size == 6) { "Invalid QPC word record" }
                val s = fields[2].toIntOrNull() ?: error("Invalid QPC surah")
                val a = fields[3].toIntOrNull() ?: error("Invalid QPC ayah")
                val n = fields[4].toIntOrNull() ?: error("Invalid QPC word number")
                val word = fields[5].trim().removeSurrounding("\"").replace("\"\"", "\"")
                require(s in 1..114 && a > 0)
                if (isMarker(word)) continue
                require(word.isNotBlank())
                val record = result.getOrPut(s * 1000 + a) { AyahWords(s, a) }
                require(n == record.words.size + 1) { "Non-sequential QPC words at " + s + ":" + a }
                record.words.add(word)
            }
        }
        return result
    }

    private fun loadOfficialText(context: Context): Map<Int, String> {
        val result = HashMap<Int, String>(6236)
        context.assets.open("quran/kfgqpc_hafs_v30.csv").bufferedReader(Charsets.UTF_8).useLines { lines ->
            val iterator = lines.iterator()
            val header = parseCsv(iterator.next())
            val sCol = header.indexOf("sura_no")
            val aCol = header.indexOf("aya_no")
            val tCol = header.indexOf("aya_text_unicode")
            require(sCol >= 0 && aCol >= 0 && tCol >= 0) { "Missing required King Fahd CSV columns" }
            while (iterator.hasNext()) {
                val line = iterator.next()
                if (line.isBlank()) continue
                val fields = parseCsv(line)
                require(fields.size > maxOf(sCol, aCol, tCol))
                val s = fields[sCol].toIntOrNull() ?: error("Invalid official surah")
                val a = fields[aCol].toIntOrNull() ?: error("Invalid official ayah")
                require(s in 1..114 && a > 0)
                val raw = fields[tCol]
                val marker = Regex("۝([٠-٩0-9]+)\\s*$").find(raw)
                    ?: error("Missing official ayah marker at " + s + ":" + a)
                val markerNumber = marker.groupValues[1].map {
                    if (it in '٠'..'٩') ('0'.code + it.code - '٠'.code).toChar() else it
                }.joinToString("").toIntOrNull()
                require(markerNumber == a) { "Official ayah marker mismatch at " + s + ":" + a }
                val body = raw.substring(0, marker.range.first).trimEnd()
                require(body.isNotBlank())
                require(result.put(s * 1000 + a, body) == null) { "Duplicate official ayah" }
            }
        }
        return result
    }

    private fun align(qpcWords: List<String>, text: String, surah: Int, ayah: Int): Pair<List<String>, List<IntRange>> {
        val tokens = tokenize(text)
        val words = MutableList(qpcWords.size) { "" }
        val ranges = MutableList(qpcWords.size) { IntRange.EMPTY }
        if (qpcWords.size == tokens.size) {
            for (i in tokens.indices) {
                words[i] = tokens[i].value
                ranges[i] = tokens[i].start until tokens[i].end
            }
        } else if (surah == 15 && ayah == 7 && qpcWords.size == 7 && tokens.size == 6) {
            val merged = tokens[0]
            words[0] = merged.value
            ranges[0] = merged.start until merged.end
            ranges[1] = merged.end until merged.end
            for (i in 1 until tokens.size) {
                words[i + 1] = tokens[i].value
                ranges[i + 1] = tokens[i].start until tokens[i].end
            }
        } else if (surah == 37 && ayah == 130 && qpcWords.size == 3 && tokens.size == 4) {
            for (i in 0..1) {
                words[i] = tokens[i].value
                ranges[i] = tokens[i].start until tokens[i].end
            }
            val first = tokens[2]
            val last = tokens[3]
            words[2] = text.substring(first.start, last.end)
            ranges[2] = first.start until last.end
        } else {
            error("Official/QPC word-boundary mismatch at " + surah + ":" + ayah)
        }
        return words to ranges
    }

    private fun tokenize(text: String): List<Token> {
        val raw = ArrayList<Token>()
        var i = 0
        while (i < text.length) {
            while (i < text.length && text[i].isWhitespace()) i++
            if (i >= text.length) break
            val start = i
            while (i < text.length && !text[i].isWhitespace()) i++
            raw.add(Token(text.substring(start, i), start, i))
        }
        val result = ArrayList<Token>()
        i = 0
        while (i < raw.size) {
            if (raw[i].value == "۞" && i + 1 < raw.size) {
                result.add(Token(text.substring(raw[i].start, raw[i + 1].end), raw[i].start, raw[i + 1].end))
                i += 2
            } else {
                result.add(raw[i++])
            }
        }
        return result
    }

    private fun offsetMap(source: String, target: String): IntArray {
        if (source.length == target.length) return IntArray(source.length + 1) { it }
        var prefix = 0
        while (prefix < source.length && prefix < target.length && source[prefix] == target[prefix]) prefix++
        var suffix = 0
        while (suffix < source.length - prefix && suffix < target.length - prefix &&
            source[source.length - 1 - suffix] == target[target.length - 1 - suffix]) suffix++
        val oldMiddle = source.length - prefix - suffix
        val newMiddle = target.length - prefix - suffix
        return IntArray(source.length + 1) { i ->
            when {
                i <= prefix -> i
                i >= source.length - suffix -> (i + target.length - source.length).coerceIn(0, target.length)
                oldMiddle == 0 -> prefix
                else -> (prefix + ((i - prefix).toDouble() * newMiddle / oldMiddle).toInt()).coerceIn(0, target.length)
            }
        }
    }

    private fun parseCsv(line: String): List<String> {
        val fields = ArrayList<String>()
        val value = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { value.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { fields.add(value.toString()); value.setLength(0) }
                else -> value.append(c)
            }
            i++
        }
        require(!quoted) { "Unclosed CSV quote" }
        fields.add(value.toString().removeSuffix("\r"))
        return fields
    }

    private fun isMarker(value: String): Boolean =
        value.isNotBlank() && value.all { it == '۝' || it in '٠'..'٩' || it in '0'..'9' }
}
