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

    override fun observeBookById(bookId: Long): Flow<Book?> =
        bookDao.observeBookById(bookId).map { it?.toDomain() }

    override fun observeBookCount(): Flow<Int> =
        bookDao.observeBookCount()

    override suspend fun getBookByFilePath(filePath: String): Book? =
        bookDao.getBookByFilePath(filePath)?.toDomain()

    override suspend fun updateBookError(bookId: Long, error: String?) {
        bookDao.updateBookError(bookId, error)
    }
}
