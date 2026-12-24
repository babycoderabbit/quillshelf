package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.TrashRecord
import kotlinx.coroutines.flow.Flow

interface TrashRepository {
    fun observeAllTrash(): Flow<List<TrashRecord>>
    suspend fun moveToTrash(bookId: Long, originalFilePath: String, timestamp: Long = System.currentTimeMillis())
    suspend fun restoreFromTrash(bookId: Long)
    suspend fun deletePermanently(bookId: Long, filePath: String)
    suspend fun emptyTrash(): Int
    suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecord>
    suspend fun purgeExpiredTrash(cutoffTimestamp: Long): Int
}
