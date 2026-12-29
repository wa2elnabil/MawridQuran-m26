package com.mawrid.quran.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mawrid.quran.R
import com.mawrid.quran.data.db.QuranDatabase
import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.MushafLine
import com.mawrid.quran.data.search.QpcText
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.util.RawData
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class QuranPackIntegrityTest {
    @Test
    fun canonicalQuranDatabaseHas114SurahsAnd6236Ayahs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = QuranDatabase.getInstance(context).openHelper.readableDatabase

        val surahs = db.query("SELECT COUNT(*) FROM surahs").use {
            it.moveToFirst()
            it.getInt(0)
        }
        val stats = db.query(
            "SELECT COUNT(*), COUNT(DISTINCT surah_id || ':' || ayah_number), " +
                "MIN(page), MAX(page), " +
                "SUM(CASE WHEN text_uthmani IS NULL OR TRIM(text_uthmani) = '' THEN 1 ELSE 0 END) " +
                "FROM ayahs"
        ).use {
            it.moveToFirst()
            IntArray(5) { column -> it.getInt(column) }
        }

        assertEquals(114, surahs)
        assertEquals(6236, stats[0])
        assertEquals(6236, stats[1])
        assertEquals(1, stats[2])
        assertEquals(604, stats[3])
        assertEquals(0, stats[4])
    }

    @Test
    fun qpcWordSourceCoversTheCanonicalMushafInOrder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val qpcAyahs = com.mawrid.quran.data.search.QpcText.load(context)

        assertEquals(6236, qpcAyahs.size)
        assertTrue(qpcAyahs.sumOf { it.layoutWords.size } > 77000)

        var previousSurah = 0
        var previousAyah = 0
        for (row in qpcAyahs) {
            assertTrue(row.surah in 1..114)
            assertTrue(row.ayah > 0)
            assertTrue(row.layoutWords.isNotEmpty())
            assertEquals(row.layoutWords.size, row.tokenRanges.size)
            assertEquals(row.layoutWords.joinToString(" "), row.text)

            if (row.surah == previousSurah) {
                assertEquals(previousAyah + 1, row.ayah)
            } else {
                assertEquals(previousSurah + 1, row.surah)
                assertEquals(1, row.ayah)
            }
            previousSurah = row.surah
            previousAyah = row.ayah
        }
        assertEquals(114, previousSurah)
    }


    @Test
    fun qpcPageLayoutCoversEveryCanonicalWordInMadinahGeometry() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = QuranDatabase.getInstance(context).openHelper.readableDatabase
        val ayahs = ArrayList<AyahEntity>(6236)

        db.query(
            "SELECT id, surah_id, ayah_number, text_uthmani, text_clean, page, juz, line_number, hizb " +
                "FROM ayahs ORDER BY id"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                ayahs.add(
                    AyahEntity(
                        id = cursor.getInt(0),
                        surahId = cursor.getInt(1),
                        ayahNumber = cursor.getInt(2),
                        textUthmani = cursor.getString(3),
                        textClean = cursor.getString(4),
                        page = cursor.getInt(5),
                        juz = cursor.getInt(6),
                        lineNumber = cursor.getInt(7),
                        hizb = cursor.getInt(8)
                    )
                )
            }
        }

        val qpcAyahs = QpcText.load(context)
        val index = QuranIndex(ayahs, qpcAyahs)
        val layout = MushafLayout.load(context)

        assertEquals(604, layout.pageCount)

        val seen = HashSet<String>(80_000)

        for (page in 1..604) {
            val lines = layout.lines(page, index)
            assertTrue("Page $page has no layout lines", lines.isNotEmpty())
            assertTrue("Page $page exceeds 15-line Madinah geometry", lines.size <= 15)

            for (line in lines) {
                if (line !is MushafLine.Words) continue
                for (word in line.words) {
                    val ayah = index.get(word.surah, word.ayah)
                    assertTrue("Missing word ayah at ${word.location}", ayah != null)
                    assertTrue(
                        "Invalid word number at ${word.location}",
                        word.word in 1..ayah!!.words.wordCount
                    )
                    assertTrue(
                        "Duplicate QPC word placement at ${word.location}",
                        seen.add(word.location)
                    )
                }
            }
        }

        val expected = qpcAyahs.sumOf { it.layoutWords.size }
        assertEquals(expected, seen.size)
    }

    @Test
    fun tajweedOffsetsAreValidForTheirCanonicalAyahStrings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = QuranDatabase.getInstance(context).openHelper.readableDatabase
        val textByKey = HashMap<String, String>(6400)
        db.query("SELECT surah_id, ayah_number, text_uthmani FROM ayahs").use { cursor ->
            while (cursor.moveToNext()) {
                textByKey[cursor.getInt(0).toString() + ":" + cursor.getInt(1)] =
                    cursor.getString(2)
            }
        }

        val root = JSONArray(RawData.readText(context, R.raw.engine_hafs_tajweed))
        assertEquals(6236, root.length())
        for (i in 0 until root.length()) {
            val ayah = root.getJSONObject(i)
            val key = ayah.getInt("s").toString() + ":" + ayah.getInt("a")
            val text = textByKey[key]
            assertTrue("Missing canonical ayah " + key, text != null)
            val spans = ayah.getJSONArray("n")
            for (j in 0 until spans.length()) {
                val span = spans.getJSONObject(j)
                val start = span.getInt("s")
                val end = span.getInt("e")
                assertTrue(
                    "Invalid Tajweed offsets at " + key,
                    start >= 0 && start < end && end <= text!!.length
                )
                assertTrue(span.getString("r").isNotBlank())
            }
        }
    }


    @Test
    fun qpcGlyphMapHasExpectedRecordCountAndValidLocations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val glyphs = org.json.JSONObject(
            context.assets.open("qpc/v4/glyphs.json").bufferedReader().use { it.readText() }
        )
        assertEquals(83668, glyphs.length())
        val keys = glyphs.keys()
        val seenIds = HashSet<Int>(83668)
        while (keys.hasNext()) {
            val item = glyphs.getJSONObject(keys.next())
            val id = item.getInt("id")
            val surah = item.getString("surah").toInt()
            val ayah = item.getString("ayah").toInt()
            val word = item.getString("word").toInt()
            assertTrue(id > 0 && seenIds.add(id))
            assertTrue(surah in 1..114)
            assertTrue(ayah > 0 && word > 0)
            assertTrue(item.getString("text").isNotEmpty())
        }
        assertEquals(83668, seenIds.size)
    }

    @Test
    fun qpcLayoutDatabasePassesSqliteIntegrityCheck() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val target = File(context.cacheDir, "qpc-layout-integrity.sqlite")
        context.assets.open("qpc/v4/layout.sqlite").use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }

        val db = SQLiteDatabase.openDatabase(
            target.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            val integrity = db.rawQuery("PRAGMA integrity_check", null).use {
                assertTrue(it.moveToFirst())
                it.getString(0)
            }
            assertEquals("ok", integrity.lowercase())
            val tableCount = db.rawQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'",
                null
            ).use {
                it.moveToFirst()
                it.getInt(0)
            }
            assertTrue("QPC layout has no application tables", tableCount > 0)

            val pageStats = db.rawQuery(
                "SELECT COUNT(DISTINCT page_number), MIN(page_number), MAX(page_number), COUNT(*) FROM pages",
                null
            ).use {
                assertTrue(it.moveToFirst())
                IntArray(4) { column -> it.getInt(column) }
            }
            assertEquals("QPC page coverage", 604, pageStats[0])
            assertEquals(1, pageStats[1])
            assertEquals(604, pageStats[2])
            assertTrue("QPC page line records are missing", pageStats[3] >= 604)
        } finally {
            db.close()
            target.delete()
        }
    }
}
