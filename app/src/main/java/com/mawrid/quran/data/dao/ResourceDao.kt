package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity
import com.mawrid.quran.data.entity.WordRootEntity

data class TranslationSurahCount(val translationId: Int, val surahCount: Int)
data class TafsirSurahCount(val tafsirId: String, val surahCount: Int)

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



    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWordRoots(items: List<WordRootEntity>)

    @Query("SELECT * FROM word_roots WHERE surah_id=:surah AND ayah_number=:ayah AND word_number=:word LIMIT 1")
    suspend fun wordRoot(surah: Int, ayah: Int, word: Int): WordRootEntity?

    @Query("SELECT * FROM word_roots WHERE root_arabic=:root ORDER BY surah_id, ayah_number, word_number")
    suspend fun wordRootsForRoot(root: String): List<WordRootEntity>

    @Query("SELECT COUNT(*) FROM word_roots")
    suspend fun wordRootCount(): Int

    @Query("DELETE FROM word_roots")
    suspend fun clearWordRoots()

    @Transaction
    suspend fun replaceWordRoots(items: List<WordRootEntity>) {
        clearWordRoots()
        items.chunked(500).forEach { insertWordRoots(it) }
    }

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

    @Query("SELECT translation_id AS translationId, COUNT(DISTINCT surah_id) AS surahCount FROM translations GROUP BY translation_id")
    suspend fun translationSurahCounts(): List<TranslationSurahCount>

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

    @Query("SELECT tafsir_id AS tafsirId, COUNT(DISTINCT surah_id) AS surahCount FROM tafsirs GROUP BY tafsir_id")
    suspend fun tafsirSurahCounts(): List<TafsirSurahCount>

    @Query("DELETE FROM tafsirs WHERE tafsir_id = :id")
    suspend fun clearTafsir(id: String)
}