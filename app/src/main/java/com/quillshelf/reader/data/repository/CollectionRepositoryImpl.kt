package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.CollectionDao
import com.quillshelf.reader.data.local.database.entity.CollectionBookCrossRef
import com.quillshelf.reader.data.local.database.entity.CollectionEntity
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollectionRepositoryImpl @Inject constructor(
    private val collectionDao: CollectionDao
) : CollectionRepository {

    override fun observeAllCollections(): Flow<List<BookCollection>> =
        collectionDao.observeAllCollections().map { list -> list.map { it.toDomain() } }

    override fun observeBooksInCollection(collectionId: Long): Flow<List<Book>> =
        collectionDao.observeBooksInCollection(collectionId).map { list -> list.map { it.toDomain() } }

    override fun observeCollectionsForBook(bookId: Long): Flow<List<BookCollection>> =
        collectionDao.observeCollectionsForBook(bookId).map { list -> list.map { it.toDomain() } }

    override suspend fun findByNameIgnoreCase(name: String): BookCollection? =
        collectionDao.getCollectionByNameIgnoreCase(name.trim())?.toDomain()

    override suspend fun createCollection(name: String, createdAt: Long): Long =
        collectionDao.insertCollection(
            CollectionEntity(
                name = name.trim(),
                createdAt = createdAt
            )
        )

    override suspend fun renameCollection(collectionId: Long, newName: String) {
        collectionDao.renameCollection(collectionId, newName.trim())
    }

    override suspend fun deleteCollection(collectionId: Long) {
        collectionDao.deleteCollection(collectionId)
    }

    override suspend fun addBookToCollection(collectionId: Long, bookId: Long, addedAt: Long) {
        collectionDao.addBookToCollection(
            CollectionBookCrossRef(
                collectionId = collectionId,
                bookId = bookId,
                addedAt = addedAt
            )
        )
    }

    override suspend fun removeBookFromCollection(collectionId: Long, bookId: Long) {
        collectionDao.removeBookFromCollection(collectionId, bookId)
    }
}
