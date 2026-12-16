package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.Chapter
import kotlinx.coroutines.flow.Flow

interface ChapterRepository {
    fun observeChaptersForBook(bookId: Long): Flow<List<Chapter>>
    fun observeChapterCount(): Flow<Int>
    suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): Chapter?
    suspend fun replaceChaptersForBook(bookId: Long, chapters: List<Chapter>)
}
