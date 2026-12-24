package com.mawrid.quran.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mawrid.quran.data.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmarks ORDER BY surah_id ASC, ayah_number ASC")
    fun getAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE surah_id = :surahId AND ayah_number = :ayahNumber
        LIMIT 1
        """
    )
    suspend fun getBookmark(surahId: Int, ayahNumber: Int): BookmarkEntity?

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE surah_id = :surahId AND ayah_number = :ayahNumber
        LIMIT 1
        """
    )
    fun observeBookmark(surahId: Int, ayahNumber: Int): Flow<BookmarkEntity?>

    @Query("SELECT * FROM bookmarks WHERE surah_id = :surahId")
    fun observeBySurah(surahId: Int): Flow<List<BookmarkEntity>>

    @Query(
        """
        SELECT DISTINCT collection_name FROM bookmarks
        ORDER BY collection_name COLLATE NOCASE ASC
        """
    )
    fun observeCollectionNames(): Flow<List<String>>

    @Query(
        """
        UPDATE bookmarks
        SET collection_name = :collectionName
        WHERE surah_id = :surahId AND ayah_number = :ayahNumber
        """
    )
    suspend fun moveToCollection(
        surahId: Int,
        ayahNumber: Int,
        collectionName: String
    )

    @Query(
        """
        UPDATE bookmarks
        SET collection_name = :newName
        WHERE collection_name = :oldName
        """
    )
    suspend fun renameCollection(oldName: String, newName: String)

    @Query(
        """
        UPDATE bookmarks
        SET collection_name = 'Unsorted'
        WHERE collection_name = :collectionName
        """
    )
    suspend fun removeCollection(collectionName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity): Long

    @Query(
        "DELETE FROM bookmarks WHERE surah_id = :surahId AND ayah_number = :ayahNumber"
    )
    suspend fun deleteByAyah(surahId: Int, ayahNumber: Int)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()
}