package com.mawrid.quran.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

/** Word-by-word gloss. `word` is the 1-based Quran.com/QPC word position inside the ayah. */
@Entity(tableName = "word_meanings", primaryKeys = ["surah_id", "ayah_number", "word"], indices = [Index("surah_id")])
data class WordMeaningEntity(
    @ColumnInfo(name = "surah_id") val surahId: Int,
    @ColumnInfo(name = "ayah_number") val ayahNumber: Int,
    @ColumnInfo(name = "word") val word: Int,
    @ColumnInfo(name = "gloss") val gloss: String,
    @ColumnInfo(name = "translit") val translit: String
)

@Entity(tableName = "translations", primaryKeys = ["translation_id", "surah_id", "ayah_number"], indices = [Index("translation_id", "surah_id")])
data class TranslationEntity(
    @ColumnInfo(name = "translation_id") val translationId: Int,
    @ColumnInfo(name = "surah_id") val surahId: Int,
    @ColumnInfo(name = "ayah_number") val ayahNumber: Int,
    @ColumnInfo(name = "text") val text: String
)
