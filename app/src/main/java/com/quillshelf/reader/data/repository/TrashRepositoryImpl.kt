package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.trash.TrashFileManager
import com.quillshelf.reader.domain.model.TrashRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrashRepositoryImpl @Inject constructor(
    private val trashDao: TrashDao,
    private val bookDao: BookDao,
    private val trashFileManager: TrashFileManager
) : TrashRepository {

    override fun observeAllTrash(): Flow<List<TrashRecord>> =
        trashDao.observeAllTrash().map { list -> list.map { it.toDomain() } }

    override suspend fun moveToTrash(bookId: Long, originalFilePath: String, timestamp: Long) {
        trashFileManager.moveFileToTrash(bookId, originalFilePath)
        trashDao.upsertTrashRecord(
            TrashRecordEntity(
                bookId = bookId,
                originalFilePath = originalFilePath,
                trashedTimestamp = timestamp
            )
        )
    }

    override suspend fun restoreFromTrash(bookId: Long) {
        val record = trashDao.getTrashRecord(bookId) ?: return
        val isContentUri = record.originalFilePath.startsWith("content://")
        val canDeleteRecord = if (isContentUri) {
            true
        } else {
            val trashedFile = trashFileManager.trashedFileFor(bookId, record.originalFilePath)
            if (trashedFile.exists()) {
                runCatching {
                    trashFileManager.restoreFileFromTrash(bookId, record.originalFilePath)
                }.getOrDefault(false)
            } else {
                true
            }
        }
        if (canDeleteRecord) {
            trashDao.deleteTrashRecord(bookId)
        }
    }

    override suspend fun deletePermanently(bookId: Long, filePath: String) {
        runCatching {
            trashFileManager.deleteTrashedFile(bookId, filePath)
        }
        trashDao.deleteTrashRecord(bookId)
        bookDao.deleteBookById(bookId)
    }

    override suspend fun emptyTrash(): Int {
        val allRecords = trashDao.observeAllTrash().first()
        allRecords.forEach { record ->
            runCatching {
                deletePermanently(record.bookId, record.originalFilePath)
            }
        }
        return allRecords.size
    }

    override suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecord> =
        trashDao.getExpiredTrashRecords(cutoffTimestamp).map { it.toDomain() }

    override suspend fun purgeExpiredTrash(cutoffTimestamp: Long): Int {
        val expired = trashDao.getExpiredTrashRecords(cutoffTimestamp)
        expired.forEach { record ->
            deletePermanently(record.bookId, record.originalFilePath)
        }
        return expired.size
    }
}
