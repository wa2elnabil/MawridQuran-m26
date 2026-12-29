package com.mawrid.quran.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mawrid.quran.data.dao.BookmarkDao
import com.mawrid.quran.data.entity.BookmarkEntity

/**
 * User data only (bookmarks + notes).
 *
 * Existing user data must never be wiped during an upgrade.
 * Every schema change must have an explicit migration.
 */
@Database(
    entities = [BookmarkEntity::class],
    version = 3,
    exportSchema = true
)
abstract class UserDatabase : RoomDatabase() {

    abstract fun bookmarkDao(): BookmarkDao

    companion object {

        private const val DB_NAME = "mawrid_user.db"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE bookmarks ADD COLUMN color INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    ALTER TABLE bookmarks
                    ADD COLUMN collection_name TEXT NOT NULL DEFAULT 'Unsorted'
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: UserDatabase? = null

        fun getInstance(context: Context): UserDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3
                    )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}