package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import kotlinx.coroutines.flow.Flow

interface CollectionRepository {
    fun observeAllCollections(): Flow<List<BookCollection>>
    fun observeBooksInCollection(collectionId: Long): Flow<List<Book>>
    fun observeCollectionsForBook(bookId: Long): Flow<List<BookCollection>>
    suspend fun findByNameIgnoreCase(name: String): BookCollection?
    suspend fun createCollection(name: String, createdAt: Long = System.currentTimeMillis()): Long
    suspend fun renameCollection(collectionId: Long, newName: String)
    suspend fun deleteCollection(collectionId: Long)
    suspend fun addBookToCollection(collectionId: Long, bookId: Long, addedAt: Long = System.currentTimeMillis())
    suspend fun removeBookFromCollection(collectionId: Long, bookId: Long)
}
