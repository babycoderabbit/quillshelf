package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.Book
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeAllBooks(): Flow<List<Book>>
    fun observeTrashedBooks(): Flow<List<Book>>
    fun observeBookById(bookId: Long): Flow<Book?>
    fun observeBookCount(): Flow<Int>
    suspend fun getBookByFilePath(filePath: String): Book?
    suspend fun updateBookError(bookId: Long, error: String?)
    suspend fun setFavorite(bookId: Long, isFavorite: Boolean)
    suspend fun setToRead(bookId: Long, toRead: Boolean)
    suspend fun setHaveRead(bookId: Long, haveRead: Boolean)
    suspend fun clearAllFavorites()
    suspend fun clearAllToRead()
    suspend fun clearAllHaveRead()
    suspend fun deleteBookById(bookId: Long)
    suspend fun updateBookMetadata(
        bookId: Long,
        titleOverride: String?,
        author: String?,
        series: String?
    )
}
