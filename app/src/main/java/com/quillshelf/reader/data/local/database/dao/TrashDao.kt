package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {

    @Query("SELECT * FROM trash_records WHERE book_id = :bookId LIMIT 1")
    suspend fun getTrashRecord(bookId: Long): TrashRecordEntity?

    @Query("SELECT * FROM trash_records ORDER BY trashed_timestamp DESC")
    fun observeAllTrash(): Flow<List<TrashRecordEntity>>

    @Query("SELECT book_id FROM trash_records")
    suspend fun getTrashedBookIds(): List<Long>

    @Query("SELECT * FROM trash_records WHERE trashed_timestamp <= :cutoffTimestamp")
    suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecordEntity>

    @Upsert
    suspend fun upsertTrashRecord(record: TrashRecordEntity)

    @Query("DELETE FROM trash_records WHERE book_id = :bookId")
    suspend fun deleteTrashRecord(bookId: Long)
}
