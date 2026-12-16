package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AnnotationDao {

    @Query("SELECT * FROM annotations WHERE book_id = :bookId ORDER BY timestamp DESC")
    fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE chapter_id = :chapterId ORDER BY timestamp DESC")
    fun observeAnnotationsForChapter(chapterId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT COUNT(*) FROM annotations")
    fun observeAnnotationCount(): Flow<Int>

    @Upsert
    suspend fun upsertAnnotation(annotation: AnnotationEntity): Long

    @Query("DELETE FROM annotations WHERE id = :id")
    suspend fun deleteAnnotation(id: Long)
}
