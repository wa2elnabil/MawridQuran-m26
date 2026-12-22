package com.mawrid.quran.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Ayah metadata for Hafs 'an 'Asim. The canonical display text is supplied by the
 * bundled Quran Tajweed Engine text asset and synchronized into this database asset.
 * text_clean is retained for schema compatibility; reader search is built from the
 * canonical engine text in QuranIndex.
 */
@Entity(
    tableName = "ayahs",
    indices = [
        Index(value = ["surah_id", "ayah_number"], unique = true),
        Index(value = ["page"]),
        Index(value = ["juz"]),
        Index(value = ["text_clean"])
    ]
)
data class AyahEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int,

    @ColumnInfo(name = "surah_id")
    val surahId: Int,

    @ColumnInfo(name = "ayah_number")
    val ayahNumber: Int,

    @ColumnInfo(name = "text_uthmani")
    val textUthmani: String,

    @ColumnInfo(name = "text_clean")
    val textClean: String,

    @ColumnInfo(name = "page")
    val page: Int,

    @ColumnInfo(name = "juz")
    val juz: Int,

    @ColumnInfo(name = "line_number")
    val lineNumber: Int,

    @ColumnInfo(name = "hizb")
    val hizb: Int = 0
)
