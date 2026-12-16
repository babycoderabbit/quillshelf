package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.quillshelf.reader.data.local.database.entity.ChapterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChapterDao {

    @Query("SELECT * FROM chapters WHERE book_id = :bookId ORDER BY order_index ASC")
    fun observeChaptersForBook(bookId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE book_id = :bookId AND order_index = :orderIndex LIMIT 1")
    suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): ChapterEntity?

    @Query("SELECT COUNT(*) FROM chapters")
    fun observeChapterCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM chapters WHERE book_id = :bookId")
    suspend fun deleteChaptersForBook(bookId: Long)

    @Transaction
    suspend fun replaceChaptersForBook(bookId: Long, chapters: List<ChapterEntity>) {
        deleteChaptersForBook(bookId)
        if (chapters.isNotEmpty()) {
            insertChapters(chapters)
        }
    }
}
