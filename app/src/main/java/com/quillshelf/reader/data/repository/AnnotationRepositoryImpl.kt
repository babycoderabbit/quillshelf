package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.AnnotationDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.mapper.toEntity
import com.quillshelf.reader.domain.model.Annotation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnnotationRepositoryImpl @Inject constructor(
    private val annotationDao: AnnotationDao
) : AnnotationRepository {

    override fun observeAnnotationsForBook(bookId: Long): Flow<List<Annotation>> =
        annotationDao.observeAnnotationsForBook(bookId).map { list -> list.map { it.toDomain() } }

    override fun observeAnnotationsForChapter(chapterId: Long): Flow<List<Annotation>> =
        annotationDao.observeAnnotationsForChapter(chapterId)
            .map { list -> list.map { it.toDomain() } }

    override fun observeAnnotationCount(): Flow<Int> =
        annotationDao.observeAnnotationCount()

    override suspend fun saveAnnotation(annotation: Annotation): Long =
        annotationDao.upsertAnnotation(annotation.toEntity())

    override suspend fun deleteAnnotation(annotationId: Long) {
        annotationDao.deleteAnnotation(annotationId)
    }
}
