package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.domain.model.TrashRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrashRepositoryImpl @Inject constructor(
    private val trashDao: TrashDao,
    private val bookDao: BookDao
) : TrashRepository {

    override fun observeAllTrash(): Flow<List<TrashRecord>> =
        trashDao.observeAllTrash().map { list -> list.map { it.toDomain() } }

    override suspend fun moveToTrash(bookId: Long, originalFilePath: String, timestamp: Long) {
        trashDao.upsertTrashRecord(
            TrashRecordEntity(
                bookId = bookId,
                originalFilePath = originalFilePath,
                trashedTimestamp = timestamp
            )
        )
    }

    override suspend fun restoreFromTrash(bookId: Long) {
        trashDao.deleteTrashRecord(bookId)
    }

    override suspend fun deletePermanently(bookId: Long, filePath: String) {
        runCatching { File(filePath).takeIf { it.exists() }?.delete() }
        trashDao.deleteTrashRecord(bookId)
        bookDao.deleteBookById(bookId)
    }

    override suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecord> =
        trashDao.getExpiredTrashRecords(cutoffTimestamp).map { it.toDomain() }
}
