package com.quillshelf.reader.data.mapper

import com.quillshelf.reader.data.local.database.entity.AnnotationEntity
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.BookReaderSettingsEntity
import com.quillshelf.reader.data.local.database.entity.ChapterEntity
import com.quillshelf.reader.data.local.database.entity.CollectionEntity
import com.quillshelf.reader.data.local.database.entity.DictionaryEntryEntity
import com.quillshelf.reader.data.local.database.entity.ReadingProgressEntity
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import com.quillshelf.reader.domain.model.BookReaderSettings
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.DictionaryEntry
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.TrashRecord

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
    lastError = lastError,
    isFavorite = isFavorite,
    toRead = toRead,
    haveRead = haveRead,
    series = series,
    titleOverride = titleOverride,
    contentHash = contentHash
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
    lastError = lastError,
    isFavorite = isFavorite,
    toRead = toRead,
    haveRead = haveRead,
    series = series,
    titleOverride = titleOverride,
    contentHash = contentHash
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

fun TrashRecordEntity.toDomain(): TrashRecord = TrashRecord(
    bookId = bookId,
    originalFilePath = originalFilePath,
    trashedTimestamp = trashedTimestamp
)

fun TrashRecord.toEntity(): TrashRecordEntity = TrashRecordEntity(
    bookId = bookId,
    originalFilePath = originalFilePath,
    trashedTimestamp = trashedTimestamp
)

fun CollectionEntity.toDomain(): BookCollection = BookCollection(
    id = id,
    name = name,
    createdAt = createdAt
)

fun BookCollection.toEntity(): CollectionEntity = CollectionEntity(
    id = id,
    name = name,
    createdAt = createdAt
)

fun BookReaderSettingsEntity.toDomain(): BookReaderSettings = BookReaderSettings(
    bookId = bookId,
    colorMode = runCatching { ReaderColorMode.valueOf(colorMode) }
        .getOrDefault(ReaderColorMode.FOLLOW_SYSTEM),
    pageFlipStyle = runCatching { PageFlipStyle.valueOf(pageFlipStyle) }
        .getOrDefault(PageFlipStyle.HORIZONTAL),
    volumeButtonsFlip = volumeButtonsFlip,
    fontSizeSp = fontSizeSp.coerceIn(12f, 28f),
    fontFamily = runCatching { ReaderFontFamily.valueOf(fontFamily) }
        .getOrDefault(ReaderFontFamily.SERIF),
    textDirection = runCatching { ReaderTextDirection.valueOf(textDirection) }
        .getOrDefault(ReaderTextDirection.SYSTEM),
    pageMarginDp = pageMarginDp.coerceIn(8, 48),
    progressIndicatorMode = runCatching { ProgressIndicatorMode.valueOf(progressIndicatorMode) }
        .getOrDefault(ProgressIndicatorMode.LINE)
)

fun BookReaderSettings.toEntity(): BookReaderSettingsEntity = BookReaderSettingsEntity(
    bookId = bookId,
    colorMode = colorMode.name,
    pageFlipStyle = pageFlipStyle.name,
    volumeButtonsFlip = volumeButtonsFlip,
    fontSizeSp = fontSizeSp.coerceIn(12f, 28f),
    fontFamily = fontFamily.name,
    textDirection = textDirection.name,
    pageMarginDp = pageMarginDp.coerceIn(8, 48),
    progressIndicatorMode = progressIndicatorMode.name
)

fun DictionaryEntryEntity.toDomain(): DictionaryEntry = DictionaryEntry(
    id = id,
    word = word,
    definition = definition,
    createdAt = createdAt
)

fun DictionaryEntry.toEntity(): DictionaryEntryEntity = DictionaryEntryEntity(
    id = id,
    word = word,
    definition = definition,
    createdAt = createdAt
)
