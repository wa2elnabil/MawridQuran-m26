package com.mawrid.quran.data.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationIntegrityTest {

    @Test
    fun resourceV1ToV2PreservesDownloadedRowsAndAddsTafsirTable() {
        withDatabase(
            version = 1,
            create = { db ->
                db.execSQL(
                    """CREATE TABLE word_meanings (
                        surah_id INTEGER NOT NULL,
                        ayah_number INTEGER NOT NULL,
                        word INTEGER NOT NULL,
                        gloss TEXT NOT NULL,
                        translit TEXT NOT NULL,
                        PRIMARY KEY(surah_id, ayah_number, word)
                    )"""
                )
                db.execSQL("CREATE INDEX index_word_meanings_surah_id ON word_meanings(surah_id)")
                db.execSQL(
                    """CREATE TABLE translations (
                        translation_id INTEGER NOT NULL,
                        surah_id INTEGER NOT NULL,
                        ayah_number INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        PRIMARY KEY(translation_id, surah_id, ayah_number)
                    )"""
                )
                db.execSQL("CREATE INDEX index_translations_translation_id_surah_id ON translations(translation_id, surah_id)")
                db.execSQL("INSERT INTO word_meanings VALUES (1, 1, 1, 'gloss', 'translit')")
                db.execSQL("INSERT INTO translations VALUES (7, 1, 1, 'translation')")
            }
        ) { db ->
            ResourceDatabase.MIGRATION_1_2.migrate(db)

            assertEquals(1, scalar(db, "SELECT COUNT(*) FROM word_meanings"))
            assertEquals("gloss", stringValue(db, "SELECT gloss FROM word_meanings"))
            assertEquals(1, scalar(db, "SELECT COUNT(*) FROM translations"))
            assertEquals("translation", stringValue(db, "SELECT text FROM translations"))
            assertTrue(tableExists(db, "tafsirs"))
            assertTrue(indexExists(db, "index_tafsirs_tafsir_id_surah_id"))
        }
    }

    @Test
    fun userV2ToV3PreservesBookmarksAndAssignsUnsortedCollection() {
        withDatabase(
            version = 2,
            create = { db ->
                db.execSQL(
                    """CREATE TABLE bookmarks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        surah_id INTEGER NOT NULL,
                        ayah_number INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        color INTEGER NOT NULL DEFAULT 0
                    )"""
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX index_bookmarks_surah_id_ayah_number " +
                        "ON bookmarks(surah_id, ayah_number)"
                )
                db.execSQL("INSERT INTO bookmarks VALUES (42, 2, 255, 'note', 123456, 4)")
            }
        ) { db ->
            UserDatabase.MIGRATION_2_3.migrate(db)

            assertEquals(1, scalar(db, "SELECT COUNT(*) FROM bookmarks"))
            assertEquals("note", stringValue(db, "SELECT note FROM bookmarks WHERE id = 42"))
            assertEquals(4, scalar(db, "SELECT color FROM bookmarks WHERE id = 42"))
            assertEquals(
                "Unsorted",
                stringValue(db, "SELECT collection_name FROM bookmarks WHERE id = 42")
            )
        }
    }

    @Test
    fun userV1ToV3PreservesBookmarksAcrossBothMigrations() {
        withDatabase(
            version = 1,
            create = { db ->
                db.execSQL(
                    """CREATE TABLE bookmarks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        surah_id INTEGER NOT NULL,
                        ayah_number INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX index_bookmarks_surah_id_ayah_number " +
                        "ON bookmarks(surah_id, ayah_number)"
                )
                db.execSQL("INSERT INTO bookmarks VALUES (73, 18, 10, 'preserve me', 987654)")
            }
        ) { db ->
            UserDatabase.MIGRATION_1_2.migrate(db)
            UserDatabase.MIGRATION_2_3.migrate(db)

            assertEquals(1, scalar(db, "SELECT COUNT(*) FROM bookmarks"))
            assertEquals(
                "preserve me",
                stringValue(db, "SELECT note FROM bookmarks WHERE id = 73")
            )
            assertEquals(987654, scalar(db, "SELECT created_at FROM bookmarks WHERE id = 73"))
            assertEquals(0, scalar(db, "SELECT color FROM bookmarks WHERE id = 73"))
            assertEquals(
                "Unsorted",
                stringValue(db, "SELECT collection_name FROM bookmarks WHERE id = 73")
            )
        }
    }

    private fun withDatabase(
        version: Int,
        create: (SupportSQLiteDatabase) -> Unit,
        block: (SupportSQLiteDatabase) -> Unit
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = create(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            block(helper.writableDatabase)
        } finally {
            helper.close()
        }
    }

    private fun scalar(db: SupportSQLiteDatabase, sql: String): Int =
        db.query(sql).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private fun stringValue(db: SupportSQLiteDatabase, sql: String): String =
        db.query(sql).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getString(0)
        }

    private fun tableExists(db: SupportSQLiteDatabase, name: String): Boolean =
        scalar(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='$name'") == 1

    private fun indexExists(db: SupportSQLiteDatabase, name: String): Boolean =
        scalar(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND name='$name'") == 1
}
