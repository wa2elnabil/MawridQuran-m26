
package com.mawrid.quran.data.search

import android.content.Context

/** One canonical Unicode ayah and its exact word boundaries. */
data class QpcAyahData(
    val surah: Int,
    val ayah: Int,
    val text: String,
    val layoutWords: List<String>,
    val tokenRanges: List<IntRange>
)

/**
 * Unicode text is read directly from the QPC V4 words.csv data.
 *
 * This keeps the Unicode reader on the same word source as the
 * 1441H page layout instead of combining a separate Quran text
 * source with independent layout metadata.
 *
 * Printed ayah-number tokens are excluded here because the
 * Unicode reader renders the ayah marker after the final word.
 */
object QpcText {

    private data class AyahWords(
        val surah: Int,
        val ayah: Int,
        val words: MutableList<String> = ArrayList()
    )

    fun load(context: Context): List<QpcAyahData> {
        val ayahs = LinkedHashMap<Int, AyahWords>()

        context.assets.open("qpc/words.csv").bufferedReader(
            Charsets.UTF_8
        ).useLines { lines ->

            val iterator = lines.iterator()

            require(iterator.hasNext()) {
                "QPC words.csv is empty"
            }

            val header = iterator.next()

            require(
                header.startsWith(
                    "id,location,surah,ayah,word,text"
                )
            ) {
                "Unexpected QPC words.csv header"
            }

            while (iterator.hasNext()) {
                val row = iterator.next()
                if (row.isBlank()) continue

                val fields = row.split(',', limit = 6)

                require(fields.size == 6) {
                    "Invalid QPC word record: $row"
                }

                val surah = fields[2].toIntOrNull()
                    ?: error("Invalid surah in QPC word record")

                val ayah = fields[3].toIntOrNull()
                    ?: error("Invalid ayah in QPC word record")

                val wordNumber = fields[4].toIntOrNull()
                    ?: error("Invalid word number in QPC word record")

                val sourceText = fields[5]
                    .trim()
                    .removeSurrounding("\"")
                    .replace("\"\"", "\"")

                require(surah in 1..114 && ayah > 0) {
                    "Invalid Quran location: $surah:$ayah"
                }

                if (isAyahMarker(sourceText)) {
                    continue
                }

                require(sourceText.isNotBlank()) {
                    "Empty Unicode word at $surah:$ayah:$wordNumber"
                }

                val key = surah * 1000 + ayah

                val record = ayahs.getOrPut(key) {
                    AyahWords(surah, ayah)
                }

                require(wordNumber == record.words.size + 1) {
                    "Non-sequential QPC words at $surah:$ayah: " +
                        "expected ${record.words.size + 1}, found $wordNumber"
                }

                record.words.add(sourceText)
            }
        }

        require(ayahs.size == 6236) {
            "Expected 6,236 QPC ayahs; found ${ayahs.size}"
        }

        val result = ArrayList<QpcAyahData>(6236)

        for (record in ayahs.values) {
            require(record.words.isNotEmpty()) {
                "Empty QPC ayah at ${record.surah}:${record.ayah}"
            }

            val text = StringBuilder()
            val ranges = ArrayList<IntRange>(record.words.size)

            for (word in record.words) {
                if (text.isNotEmpty()) {
                    text.append(' ')
                }

                val start = text.length
                text.append(word)
                ranges.add(start until text.length)
            }

            result.add(
                QpcAyahData(
                    surah = record.surah,
                    ayah = record.ayah,
                    text = text.toString(),
                    layoutWords = record.words.toList(),
                    tokenRanges = ranges
                )
            )
        }

        val sorted = result.sortedWith(
            compareBy<QpcAyahData> { it.surah }
                .thenBy { it.ayah }
        )

        require(sorted.size == 6236) {
            "QPC Unicode text is incomplete"
        }

        require(sorted.sumOf { it.layoutWords.size } > 77000) {
            "QPC Unicode word data appears incomplete"
        }

        return sorted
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
