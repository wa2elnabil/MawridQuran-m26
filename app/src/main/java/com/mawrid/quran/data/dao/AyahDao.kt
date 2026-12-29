package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.mawrid.quran.data.entity.AyahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AyahDao {

    @Query("SELECT * FROM ayahs WHERE surah_id = :surahId ORDER BY ayah_number ASC")
    fun getAyahsBySurah(surahId: Int): Flow<List<AyahEntity>>

    @Query("SELECT * FROM ayahs WHERE surah_id = :surahId ORDER BY ayah_number ASC")
    suspend fun getAyahsBySurahOnce(surahId: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE page = :page ORDER BY line_number ASC, ayah_number ASC")
    suspend fun getAyahsByPage(page: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE page = :page ORDER BY line_number ASC, ayah_number ASC")
    fun observeAyahsByPage(page: Int): Flow<List<AyahEntity>>

    @Query("SELECT * FROM ayahs WHERE id = :id")
    suspend fun getAyahById(id: Int): AyahEntity?

    @Query("SELECT * FROM ayahs WHERE surah_id = :surahId AND ayah_number = :ayahNumber")
    suspend fun getAyah(surahId: Int, ayahNumber: Int): AyahEntity?

    @Query("SELECT * FROM ayahs WHERE juz = :juz ORDER BY surah_id ASC, ayah_number ASC")
    suspend fun getAyahsByJuz(juz: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs ORDER BY id ASC")
    suspend fun getAllOnce(): List<AyahEntity>

    @Query("SELECT DISTINCT page FROM ayahs ORDER BY page ASC")
    suspend fun getAllPages(): List<Int>

    @Query("SELECT MAX(page) FROM ayahs")
    suspend fun getMaxPage(): Int?

    @Query("SELECT * FROM ayahs WHERE page BETWEEN :startPage AND :endPage ORDER BY page ASC, line_number ASC")
    suspend fun getAyahsByPageRange(startPage: Int, endPage: Int): List<AyahEntity>
}
