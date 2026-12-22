package com.mawrid.quran.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mawrid.quran.data.dao.ResourceDao
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity

/** Downloaded, re-downloadable content (word meanings, translations). Safe to rebuild. */
@Database(entities = [WordMeaningEntity::class, TranslationEntity::class], version = 1, exportSchema = false)
abstract class ResourceDatabase : RoomDatabase() {
    abstract fun resourceDao(): ResourceDao

    companion object {
        @Volatile
        private var INSTANCE: ResourceDatabase? = null

        fun getInstance(context: Context): ResourceDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, ResourceDatabase::class.java, "mawrid_resources.db")
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
