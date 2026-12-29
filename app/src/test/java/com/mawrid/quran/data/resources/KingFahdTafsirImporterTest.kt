package com.mawrid.quran.data.resources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class KingFahdTafsirImporterTest {
    private val expected = mapOf(1 to setOf(1, 2), 2 to setOf(1))
    private fun csv(vararg rows: String) = rows.joinToString(10.toChar().toString())

    @Test
    fun parsesTafsirColumnWithoutImportingQuranText() {
        val source = csv(
            "sura_no,aya_no,aya_text,aya_tafseer",
            "1,1,canonical text,شرح، ومعه فاصلة",
            "1,2,canonical text,تفسير ثان",
            "2,1,canonical text,تفسير ثالث"
        )
        val result = KingFahdTafsirImporter.parseCsv(source, expected)
        assertEquals(3, result.size)
        assertEquals("شرح، ومعه فاصلة", result.first().text)
        assertEquals(StaticContentCatalog.KING_FAHD_MUYASSAR_ID, result.first().tafsirId)
    }

    @Test
    fun rejectsMissingAyah() {
        val source = csv("sura_no,aya_no,tafsir", "1,1,شرح")
        assertThrows(IllegalArgumentException::class.java) {
            KingFahdTafsirImporter.parseCsv(source, expected)
        }
    }

    @Test
    fun rejectsDuplicateAyah() {
        val source = csv("sura_no,aya_no,tafsir", "1,1,شرح", "1,1,آخر", "1,2,شرح", "2,1,شرح")
        assertThrows(IllegalArgumentException::class.java) {
            KingFahdTafsirImporter.parseCsv(source, expected)
        }
    }
}