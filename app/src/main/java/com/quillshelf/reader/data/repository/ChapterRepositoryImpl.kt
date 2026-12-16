package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.ChapterDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.mapper.toEntity
import com.quillshelf.reader.domain.model.Chapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChapterRepositoryImpl @Inject constructor(
    private val chapterDao: ChapterDao
) : ChapterRepository {

    override fun observeChaptersForBook(bookId: Long): Flow<List<Chapter>> =
        chapterDao.observeChaptersForBook(bookId).map { list -> list.map { it.toDomain() } }

    override fun observeChapterCount(): Flow<Int> =
        chapterDao.observeChapterCount()

    override suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): Chapter? =
        chapterDao.getChapterByBookAndOrder(bookId, orderIndex)?.toDomain()

    override suspend fun replaceChaptersForBook(bookId: Long, chapters: List<Chapter>) {
        chapterDao.replaceChaptersForBook(
            bookId = bookId,
            chapters = chapters.map { it.toEntity() }
        )
    }
}
