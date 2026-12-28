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
        TafsirEntity::class
    ],
    version = 2,
    exportSchema = false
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
        private val MIGRATION_1_2 = object : Migration(1, 2) {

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

        fun getInstance(context: Context): ResourceDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ResourceDatabase::class.java,
                    "mawrid_resources.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}