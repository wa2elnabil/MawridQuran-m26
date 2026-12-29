package com.mawrid.quran.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

/**
 * Word-by-word gloss.
 * `word` is the 1-based word position inside the ayah.
 */
@Entity(
    tableName = "word_meanings",
    primaryKeys = ["surah_id", "ayah_number", "word"],
    indices = [Index("surah_id")]
)
data class WordMeaningEntity(
    @ColumnInfo(name = "surah_id")
    val surahId: Int,

    @ColumnInfo(name = "ayah_number")
    val ayahNumber: Int,

    @ColumnInfo(name = "word")
    val word: Int,

    @ColumnInfo(name = "gloss")
    val gloss: String,

    @ColumnInfo(name = "translit")
    val translit: String
)

/**
 * Downloaded Quran translation.
 */
@Entity(
    tableName = "translations",
    primaryKeys = ["translation_id", "surah_id", "ayah_number"],
    indices = [Index("translation_id", "surah_id")]
)
data class TranslationEntity(
    @ColumnInfo(name = "translation_id")
    val translationId: Int,

    @ColumnInfo(name = "surah_id")
    val surahId: Int,

    @ColumnInfo(name = "ayah_number")
    val ayahNumber: Int,

    @ColumnInfo(name = "text")
    val text: String
)

/**
 * Downloaded tafsir text for an individual ayah.
 *
 * tafsirId is the stable edition slug from the static tafsir catalogue,
 * not the numeric ID used by unrelated services.
 */
@Entity(
    tableName = "tafsirs",
    primaryKeys = ["tafsir_id", "surah_id", "ayah_number"],
    indices = [Index("tafsir_id", "surah_id")]
)
data class TafsirEntity(
    @ColumnInfo(name = "tafsir_id")
    val tafsirId: String,

    @ColumnInfo(name = "surah_id")
    val surahId: Int,

    @ColumnInfo(name = "ayah_number")
    val ayahNumber: Int,

    @ColumnInfo(name = "text")
    val text: String
)
@Entity(tableName = "word_roots", primaryKeys = ["surah_id", "ayah_number", "word_number"], indices = [Index("root_arabic"), Index("root_buckwalter")])
data class WordRootEntity(
    @ColumnInfo(name = "surah_id") val surahId: Int,
    @ColumnInfo(name = "ayah_number") val ayahNumber: Int,
    @ColumnInfo(name = "word_number") val wordNumber: Int,
    @ColumnInfo(name = "root_arabic") val rootArabic: String,
    @ColumnInfo(name = "root_buckwalter") val rootBuckwalter: String,
    @ColumnInfo(name = "root_word_count") val rootWordCount: Int,
    @ColumnInfo(name = "unique_word_forms") val uniqueWordForms: Int
)
