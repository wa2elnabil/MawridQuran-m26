package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity

@Dao
interface ResourceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(items: List<WordMeaningEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslations(items: List<TranslationEntity>)

    @Query("SELECT * FROM word_meanings WHERE surah_id = :s AND ayah_number = :a ORDER BY word")
    suspend fun wordsOf(s: Int, a: Int): List<WordMeaningEntity>

    @Query("SELECT COUNT(DISTINCT surah_id) FROM word_meanings")
    suspend fun wordSurahCount(): Int

    @Query("SELECT * FROM translations WHERE translation_id = :id AND surah_id = :s")
    suspend fun translationsOfSurah(id: Int, s: Int): List<TranslationEntity>

    @Query("SELECT COUNT(DISTINCT surah_id) FROM translations WHERE translation_id = :id")
    suspend fun translationSurahCount(id: Int): Int

    @Query("DELETE FROM word_meanings")
    suspend fun clearWords()

    @Query("DELETE FROM translations WHERE translation_id = :id")
    suspend fun clearTranslation(id: Int)
}
