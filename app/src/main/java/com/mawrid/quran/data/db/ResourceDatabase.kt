package com.mawrid.quran.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mawrid.quran.data.dao.ResourceDao
import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity
import com.mawrid.quran.data.entity.WordRootEntity

/**
 * Downloaded, re-downloadable Quran content:
 * - Word-by-word meanings
 * - Translations
 * - Tafsirs
 *
 * Existing downloaded content is preserved during database migrations.
 */
@Database(
    entities = [
        WordMeaningEntity::class,
        TranslationEntity::class,
        TafsirEntity::class,
        WordRootEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class ResourceDatabase : RoomDatabase() {

    abstract fun resourceDao(): ResourceDao

    companion object {

        @Volatile
        private var INSTANCE: ResourceDatabase? = null

        /**
         * Migration from version 1 to version 2.
         *
         * Adds the tafsirs table without modifying existing tables or data.
         */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tafsirs` (
                        `tafsir_id` TEXT NOT NULL,
                        `surah_id` INTEGER NOT NULL,
                        `ayah_number` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        PRIMARY KEY(`tafsir_id`, `surah_id`, `ayah_number`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_tafsirs_tafsir_id_surah_id`
                    ON `tafsirs` (`tafsir_id`, `surah_id`)
                    """.trimIndent()
                )
            }
        }


        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS word_roots (surah_id INTEGER NOT NULL, ayah_number INTEGER NOT NULL, word_number INTEGER NOT NULL, root_arabic TEXT NOT NULL, root_buckwalter TEXT NOT NULL, root_word_count INTEGER NOT NULL, unique_word_forms INTEGER NOT NULL, PRIMARY KEY(surah_id, ayah_number, word_number))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_word_roots_root_arabic ON word_roots(root_arabic)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_word_roots_root_buckwalter ON word_roots(root_buckwalter)")
            }
        }

        fun getInstance(context: Context): ResourceDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ResourceDatabase::class.java,
                    "mawrid_resources.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}