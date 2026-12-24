package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow

interface ReadingProgressRepository {
    fun observeProgress(bookId: Long): Flow<ReadingProgress?>
    fun observeRecentlyRead(limit: Int = 10): Flow<List<ReadingProgress>>
    fun observeAllProgress(): Flow<List<ReadingProgress>> = observeRecentlyRead(limit = 10_000)
    fun observeProgressCount(): Flow<Int>
    suspend fun saveProgress(progress: ReadingProgress)
    suspend fun deleteProgress(bookId: Long)
}
