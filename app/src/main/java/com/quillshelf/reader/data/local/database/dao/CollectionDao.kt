package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.CollectionBookCrossRef
import com.quillshelf.reader.data.local.database.entity.CollectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {

    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCollections(): Flow<List<CollectionEntity>>

    @Query(
        "SELECT b.* FROM books b " +
            "INNER JOIN collection_books cb ON b.id = cb.book_id " +
            "WHERE cb.collection_id = :collectionId " +
            "AND b.id NOT IN (SELECT book_id FROM trash_records) " +
            "ORDER BY cb.added_at DESC, b.title COLLATE NOCASE ASC"
    )
    fun observeBooksInCollection(collectionId: Long): Flow<List<BookEntity>>

    @Query(
        "SELECT c.* FROM collections c " +
            "INNER JOIN collection_books cb ON c.id = cb.collection_id " +
            "WHERE cb.book_id = :bookId " +
            "ORDER BY c.name COLLATE NOCASE ASC"
    )
    fun observeCollectionsForBook(bookId: Long): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getCollectionByNameIgnoreCase(name: String): CollectionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Query("UPDATE collections SET name = :newName WHERE id = :collectionId")
    suspend fun renameCollection(collectionId: Long, newName: String)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookToCollection(crossRef: CollectionBookCrossRef)

    @Query("DELETE FROM collection_books WHERE collection_id = :collectionId AND book_id = :bookId")
    suspend fun removeBookFromCollection(collectionId: Long, bookId: Long)
}
