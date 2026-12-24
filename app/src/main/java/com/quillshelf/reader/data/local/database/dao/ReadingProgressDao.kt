package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.quillshelf.reader.data.local.database.entity.ReadingProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingProgressDao {

    @Query("SELECT * FROM reading_progress WHERE book_id = :bookId LIMIT 1")
    fun observeProgress(bookId: Long): Flow<ReadingProgressEntity?>

    @Query(
        "SELECT * FROM reading_progress " +
            "WHERE book_id NOT IN (SELECT book_id FROM trash_records) " +
            "ORDER BY last_read_timestamp DESC LIMIT :limit"
    )
    fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgressEntity>>

    @Query(
        "SELECT * FROM reading_progress " +
            "WHERE book_id NOT IN (SELECT book_id FROM trash_records) " +
            "ORDER BY last_read_timestamp DESC"
    )
    fun observeAllProgress(): Flow<List<ReadingProgressEntity>>

    @Query("SELECT COUNT(*) FROM reading_progress")
    fun observeProgressCount(): Flow<Int>

    @Upsert
    suspend fun upsertProgress(progress: ReadingProgressEntity)

    @Query("DELETE FROM reading_progress WHERE book_id = :bookId")
    suspend fun deleteProgress(bookId: Long)
}
