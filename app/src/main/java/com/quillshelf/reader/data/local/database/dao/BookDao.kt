package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.quillshelf.reader.data.local.database.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query(
        "SELECT * FROM books " +
            "WHERE id NOT IN (SELECT book_id FROM trash_records) " +
            "ORDER BY date_added DESC, title COLLATE NOCASE ASC"
    )
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query(
        "SELECT * FROM books " +
            "WHERE id IN (SELECT book_id FROM trash_records) " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeTrashedBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observeBookById(id: Long): Flow<BookEntity?>

    @Query(
        "SELECT COUNT(*) FROM books " +
            "WHERE id NOT IN (SELECT book_id FROM trash_records)"
    )
    fun observeBookCount(): Flow<Int>

    @Query("SELECT * FROM books")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Query("SELECT * FROM books WHERE file_path = :filePath LIMIT 1")
    suspend fun getBookByFilePath(filePath: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBooks(books: List<BookEntity>): List<Long>

    @Update
    suspend fun updateBooks(books: List<BookEntity>)

    @Query("UPDATE books SET last_error = :error WHERE id = :bookId")
    suspend fun updateBookError(bookId: Long, error: String?)

    @Query("UPDATE books SET is_favorite = :isFavorite WHERE id = :bookId")
    suspend fun setFavorite(bookId: Long, isFavorite: Boolean)

    @Query("UPDATE books SET to_read = :toRead WHERE id = :bookId")
    suspend fun setToRead(bookId: Long, toRead: Boolean)

    @Query("UPDATE books SET have_read = :haveRead WHERE id = :bookId")
    suspend fun setHaveRead(bookId: Long, haveRead: Boolean)

    @Query("UPDATE books SET is_favorite = 0 WHERE is_favorite = 1")
    suspend fun clearAllFavorites()

    @Query("UPDATE books SET to_read = 0 WHERE to_read = 1")
    suspend fun clearAllToRead()

    @Query("UPDATE books SET have_read = 0 WHERE have_read = 1")
    suspend fun clearAllHaveRead()

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query(
        "UPDATE books SET title_override = :titleOverride, author = :author, series = :series " +
            "WHERE id = :bookId"
    )
    suspend fun updateBookMetadata(
        bookId: Long,
        titleOverride: String?,
        author: String?,
        series: String?
    )

    @Query("DELETE FROM books WHERE file_path IN (:filePaths)")
    suspend fun deleteByFilePaths(filePaths: List<String>)

    @Query("DELETE FROM books")
    suspend fun deleteAll()
}
