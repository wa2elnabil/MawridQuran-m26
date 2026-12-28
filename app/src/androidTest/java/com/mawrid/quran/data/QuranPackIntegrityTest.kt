package com.mawrid.quran.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mawrid.quran.R
import com.mawrid.quran.data.db.QuranDatabase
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
        } finally {
            db.close()
            target.delete()
        }
    }
}
