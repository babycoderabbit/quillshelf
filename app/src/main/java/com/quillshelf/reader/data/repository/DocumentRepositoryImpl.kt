package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.engine.DocumentEngineRegistry
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.document.Document
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val bookRepository: BookRepository,
    private val chapterRepository: ChapterRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val engineRegistry: DocumentEngineRegistry
) : DocumentRepository {

    override suspend fun loadDocument(bookId: Long): Document {
        val book = bookRepository.observeBookById(bookId).firstOrNull()
            ?: error("Book not found for id=$bookId")

        val engine = engineRegistry.getEngine(book.format)
        val document = engine.parse(book)

        if (document.hasChapterStructure) {
            val chapterEntities = document.chapters.map { docChapter ->
                Chapter(
                    bookId = book.id,
                    chapterTitle = docChapter.title,
                    startPosition = docChapter.startOffset,
                    orderIndex = docChapter.orderIndex
                )
            }
            chapterRepository.replaceChaptersForBook(book.id, chapterEntities)
        } else {
            chapterRepository.replaceChaptersForBook(book.id, emptyList())
        }

        return document
    }

    override suspend fun updateReadingPosition(
        bookId: Long,
        characterOffset: Long,
        totalCharacterCount: Long
    ) {
        val clampedOffset = if (totalCharacterCount > 0L) {
            characterOffset.coerceIn(0L, totalCharacterCount)
        } else {
            characterOffset.coerceAtLeast(0L)
        }
        val percentage = if (totalCharacterCount > 0L) {
            (clampedOffset.toDouble() / totalCharacterCount.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        readingProgressRepository.saveProgress(
            ReadingProgress(
                bookId = bookId,
                textPosition = "offset:$clampedOffset",
                characterOffset = clampedOffset,
                percentageComplete = percentage,
                lastReadTimestamp = System.currentTimeMillis()
            )
        )
    }
}
