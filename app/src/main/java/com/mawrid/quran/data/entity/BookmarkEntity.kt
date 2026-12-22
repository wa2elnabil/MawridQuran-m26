package com.mawrid.quran.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["surah_id", "ayah_number"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "surah_id")
    val surahId: Int,

    @ColumnInfo(name = "ayah_number")
    val ayahNumber: Int,

    /** private note; empty when none */
    @ColumnInfo(name = "note")
    val note: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    /** index into BookmarkColors (0..5) */
    @ColumnInfo(name = "color", defaultValue = "0")
    val color: Int = 0
)
