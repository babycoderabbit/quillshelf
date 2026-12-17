package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.domain.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookRepositoryImpl @Inject constructor(
    private val bookDao: BookDao
) : BookRepository {

    override fun observeAllBooks(): Flow<List<Book>> =
        bookDao.observeAllBooks().map { entities -> entities.map { it.toDomain() } }

    override fun observeTrashedBooks(): Flow<List<Book>> =
        bookDao.observeTrashedBooks().map { entities -> entities.map { it.toDomain() } }

    override fun observeBookById(bookId: Long): Flow<Book?> =
        bookDao.observeBookById(bookId).map { it?.toDomain() }

    override fun observeBookCount(): Flow<Int> =
        bookDao.observeBookCount()

    override suspend fun getBookByFilePath(filePath: String): Book? =
        bookDao.getBookByFilePath(filePath)?.toDomain()

    override suspend fun updateBookError(bookId: Long, error: String?) {
        bookDao.updateBookError(bookId, error)
    }

    override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {
        bookDao.setFavorite(bookId, isFavorite)
    }

    override suspend fun setToRead(bookId: Long, toRead: Boolean) {
        bookDao.setToRead(bookId, toRead)
    }

    override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {
        bookDao.setHaveRead(bookId, haveRead)
    }

    override suspend fun clearAllFavorites() {
        bookDao.clearAllFavorites()
    }

    override suspend fun clearAllToRead() {
        bookDao.clearAllToRead()
    }

    override suspend fun clearAllHaveRead() {
        bookDao.clearAllHaveRead()
    }

    override suspend fun deleteBookById(bookId: Long) {
        bookDao.deleteBookById(bookId)
    }

    override suspend fun updateBookMetadata(
        bookId: Long,
        titleOverride: String?,
        author: String?,
        series: String?
    ) {
        bookDao.updateBookMetadata(
            bookId = bookId,
            titleOverride = titleOverride?.trim()?.ifEmpty { null },
            author = author?.trim()?.ifEmpty { null },
            series = series?.trim()?.ifEmpty { null }
        )
    }
}
