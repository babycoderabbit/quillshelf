package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.Book
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeAllBooks(): Flow<List<Book>>
    fun observeBookById(bookId: Long): Flow<Book?>
    fun observeBookCount(): Flow<Int>
    suspend fun getBookByFilePath(filePath: String): Book?
    suspend fun updateBookError(bookId: Long, error: String?)
}
