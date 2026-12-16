package com.quillshelf.reader.data.mapper

import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.ChapterEntity
import com.quillshelf.reader.data.local.database.entity.ReadingProgressEntity
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress

fun BookEntity.toDomain(): Book = Book(
    id = id,
    title = title,
    author = author,
    filePath = filePath,
    format = format,
    coverImagePath = coverImagePath,
    dateAdded = dateAdded,
    fileSizeBytes = fileSizeBytes,
    lastModified = lastModified,
    lastError = lastError
)

fun Book.toEntity(): BookEntity = BookEntity(
    id = id,
    title = title,
    author = author,
    filePath = filePath,
    format = format,
    coverImagePath = coverImagePath,
    dateAdded = dateAdded,
    fileSizeBytes = fileSizeBytes,
    lastModified = lastModified,
    lastError = lastError
)

fun ReadingProgressEntity.toDomain(): ReadingProgress = ReadingProgress(
    bookId = bookId,
    textPosition = textPosition,
    characterOffset = characterOffset,
    percentageComplete = percentageComplete,
    lastReadTimestamp = lastReadTimestamp
)

fun ReadingProgress.toEntity(): ReadingProgressEntity = ReadingProgressEntity(
    bookId = bookId,
    textPosition = textPosition,
    characterOffset = characterOffset,
    percentageComplete = percentageComplete,
    lastReadTimestamp = lastReadTimestamp
)

fun ChapterEntity.toDomain(): Chapter = Chapter(
    id = id,
    bookId = bookId,
    chapterTitle = chapterTitle,
    startPosition = startPosition,
    orderIndex = orderIndex
)

fun Chapter.toEntity(): ChapterEntity = ChapterEntity(
    id = id,
    bookId = bookId,
    chapterTitle = chapterTitle,
    startPosition = startPosition,
    orderIndex = orderIndex
)

fun AnnotationEntity.toDomain(): Annotation = Annotation(
    id = id,
    bookId = bookId,
    chapterId = chapterId,
    highlightedText = highlightedText,
    note = note,
    position = position,
    color = color,
    timestamp = timestamp
)

fun Annotation.toEntity(): AnnotationEntity = AnnotationEntity(
    id = id,
    bookId = bookId,
    chapterId = chapterId,
    highlightedText = highlightedText,
    note = note,
    position = position,
    color = color,
    timestamp = timestamp
)
