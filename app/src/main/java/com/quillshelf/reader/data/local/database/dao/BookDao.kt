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

    @Query("SELECT * FROM books ORDER BY date_added DESC, title COLLATE NOCASE ASC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observeBookById(id: Long): Flow<BookEntity?>

    @Query("SELECT COUNT(*) FROM books")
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

    @Query("DELETE FROM books WHERE file_path IN (:filePaths)")
    suspend fun deleteByFilePaths(filePaths: List<String>)

    @Query("DELETE FROM books")
    suspend fun deleteAll()
}
