package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity

@Dao
interface ResourceDao {

    // -------------------------------------------------------------------------
    // Word-by-word meanings
    // -------------------------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(items: List<WordMeaningEntity>)

    @Query(
        """
        SELECT * FROM word_meanings
        WHERE surah_id = :s AND ayah_number = :a
        ORDER BY word
        """
    )
    suspend fun wordsOf(s: Int, a: Int): List<WordMeaningEntity>

    @Query("SELECT COUNT(DISTINCT surah_id) FROM word_meanings")
    suspend fun wordSurahCount(): Int

    @Query("DELETE FROM word_meanings")
    suspend fun clearWords()


    // -------------------------------------------------------------------------
    // Translations
    // -------------------------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslations(items: List<TranslationEntity>)

    @Query(
        """
        SELECT * FROM translations
        WHERE translation_id = :id AND surah_id = :s
        ORDER BY ayah_number
        """
    )
    suspend fun translationsOfSurah(
        id: Int,
        s: Int
    ): List<TranslationEntity>

    @Query(
        """
        SELECT COUNT(DISTINCT surah_id) FROM translations
        WHERE translation_id = :id
        """
    )
    suspend fun translationSurahCount(id: Int): Int

    @Query("DELETE FROM translations WHERE translation_id = :id")
    suspend fun clearTranslation(id: Int)


    // -------------------------------------------------------------------------
    // Tafsirs
    // -------------------------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTafsirs(items: List<TafsirEntity>)

    @Query(
        """
        SELECT * FROM tafsirs
        WHERE tafsir_id = :id
          AND surah_id = :s
          AND ayah_number = :a
        LIMIT 1
        """
    )
    suspend fun tafsirOfAyah(
        id: String,
        s: Int,
        a: Int
    ): TafsirEntity?

    @Query(
        """
        SELECT * FROM tafsirs
        WHERE tafsir_id = :id
          AND surah_id = :s
        ORDER BY ayah_number
        """
    )
    suspend fun tafsirsOfSurah(
        id: String,
        s: Int
    ): List<TafsirEntity>

    @Query(
        """
        SELECT COUNT(DISTINCT surah_id) FROM tafsirs
        WHERE tafsir_id = :id
        """
    )
    suspend fun tafsirSurahCount(id: String): Int

    @Query("DELETE FROM tafsirs WHERE tafsir_id = :id")
    suspend fun clearTafsir(id: String)
}