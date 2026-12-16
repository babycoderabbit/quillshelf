package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.Annotation
import kotlinx.coroutines.flow.Flow

interface AnnotationRepository {
    fun observeAnnotationsForBook(bookId: Long): Flow<List<Annotation>>
    fun observeAnnotationsForChapter(chapterId: Long): Flow<List<Annotation>>
    fun observeAnnotationCount(): Flow<Int>
    suspend fun saveAnnotation(annotation: Annotation): Long
    suspend fun deleteAnnotation(annotationId: Long)
}
