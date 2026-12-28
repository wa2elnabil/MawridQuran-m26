package com.mawrid.quran.data.db

/**
 * Read-only Hafs database from assets. [text_uthmani] is the Unicode source of truth
 * for fallback display and must remain bit-for-bit aligned with the engine corpus.
 */


import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mawrid.quran.data.dao.AyahDao
import com.mawrid.quran.data.dao.SurahDao
import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.entity.SurahEntity

/**
 * Read-only Quran database loaded from the pre-populated asset.
 *
 * Read-only Hafs database bundled with Mawrid. Its text_uthmani column is synchronized
 * with the Quran Tajweed Engine's canonical Uthmani text; existing page/juz/hizb metadata
 * is retained to preserve the app's verified 15-line Madinah navigation.
 *
 * Expected tables: surahs, ayahs with columns matching SurahEntity / AyahEntity.
 */
@Database(
    entities = [SurahEntity::class, AyahEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QuranDatabase : RoomDatabase() {
    abstract fun surahDao(): SurahDao
    abstract fun ayahDao(): AyahDao

    companion object {
        const val DB_NAME = "quran_hafs.db"
        const val ASSET_PATH = "quran_hafs.db"

        @Volatile
        private var INSTANCE: QuranDatabase? = null

        fun getInstance(context: Context): QuranDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuranDatabase::class.java,
                    DB_NAME
                )
                    .createFromAsset(ASSET_PATH)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
