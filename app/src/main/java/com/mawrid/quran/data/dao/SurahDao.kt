package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.mawrid.quran.data.entity.SurahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SurahDao {

    @Query("SELECT * FROM surahs ORDER BY id ASC")
    fun getAllSurahs(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs ORDER BY id ASC")
    suspend fun getAllSurahsOnce(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE id = :id")
    suspend fun getSurahById(id: Int): SurahEntity?

    @Query("SELECT * FROM surahs WHERE name_ar LIKE '%' || :query || '%' OR name_en LIKE '%' || :query || '%' ORDER BY id ASC")
    suspend fun searchSurahs(query: String): List<SurahEntity>
}
