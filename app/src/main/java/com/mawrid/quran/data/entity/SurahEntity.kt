package com.mawrid.quran.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Surah metadata table. Populated from the pre-built quran_hafs.db asset.
 * Surah metadata retained by Mawrid's Hafs Quran database.
 */
@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int,

    @ColumnInfo(name = "name_ar")
    val nameAr: String,

    @ColumnInfo(name = "name_en")
    val nameEn: String,

    @ColumnInfo(name = "ayah_count")
    val ayahCount: Int,

    @ColumnInfo(name = "revelation_type")
    val revelationType: String, // "Meccan" | "Medinan"

    @ColumnInfo(name = "page_start")
    val pageStart: Int
)
