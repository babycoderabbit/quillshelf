package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.ReadingProgressDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.mapper.toEntity
import com.quillshelf.reader.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadingProgressRepositoryImpl @Inject constructor(
    private val readingProgressDao: ReadingProgressDao
) : ReadingProgressRepository {

    override fun observeProgress(bookId: Long): Flow<ReadingProgress?> =
        readingProgressDao.observeProgress(bookId).map { it?.toDomain() }

    override fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgress>> =
        readingProgressDao.observeRecentlyRead(limit).map { list -> list.map { it.toDomain() } }

    override fun observeAllProgress(): Flow<List<ReadingProgress>> =
        readingProgressDao.observeAllProgress().map { list -> list.map { it.toDomain() } }

    override fun observeProgressCount(): Flow<Int> =
        readingProgressDao.observeProgressCount()

    override suspend fun saveProgress(progress: ReadingProgress) {
        readingProgressDao.upsertProgress(progress.toEntity())
    }

    override suspend fun deleteProgress(bookId: Long) {
        readingProgressDao.deleteProgress(bookId)
    }
}
