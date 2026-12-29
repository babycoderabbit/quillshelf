package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.engine.DocumentEngineRegistry
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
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
        val parsed = runCatching { engine.parse(book) }
            .onFailure { throwable ->
                val message = (throwable.message ?: "Failed to open ${book.format.name} file")
                    .take(180)
                bookRepository.updateBookError(book.id, message)
            }
            .getOrThrow()

        bookRepository.updateBookError(book.id, null)

        val safeDocument = if (parsed.chapters.isEmpty()) {
            parsed.copy(
                chapters = listOf(
                    DocumentChapter(
                        title = parsed.title,
                        orderIndex = 0,
                        startOffset = 0L,
                        endOffset = parsed.totalCharacterCount,
                        blocks = emptyList()
                    )
                ),
                hasChapterStructure = false
            )
        } else {
            parsed
        }

        if (safeDocument.hasChapterStructure) {
            val chapterEntities = safeDocument.chapters.map { docChapter ->
                Chapter(
                    bookId = book.id,
                    chapterTitle = docChapter.title,
                    startPosition = docChapter.startOffset,
                    orderIndex = docChapter.orderIndex
                )
            }
            val existingChapters = chapterRepository.observeChaptersForBook(book.id).firstOrNull().orEmpty()
            val chaptersUnchanged = existingChapters.size == chapterEntities.size &&
                existingChapters.zip(chapterEntities).all { (existing, parsedChapter) ->
                    existing.orderIndex == parsedChapter.orderIndex &&
                        existing.chapterTitle == parsedChapter.chapterTitle &&
                        existing.startPosition == parsedChapter.startPosition
                }
            if (!chaptersUnchanged) {
                chapterRepository.replaceChaptersForBook(book.id, chapterEntities)
            }
        } else {
            chapterRepository.replaceChaptersForBook(book.id, emptyList())
        }

        return safeDocument
    }

    override suspend fun updateReadingPosition(
        bookId: Long,
        characterOffset: Long,
        totalCharacterCount: Long,
        pdfPageIndex: Int?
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

        val previousPct = readingProgressRepository.observeProgress(bookId)
            .firstOrNull()?.percentageComplete ?: 0f

        readingProgressRepository.saveProgress(
            ReadingProgress(
                bookId = bookId,
                textPosition = if (pdfPageIndex != null) "pdf_page:$pdfPageIndex" else "offset:$clampedOffset",
                characterOffset = clampedOffset,
                percentageComplete = percentage,
                lastReadTimestamp = System.currentTimeMillis()
            )
        )

        if (previousPct < HAVE_READ_THRESHOLD && percentage >= HAVE_READ_THRESHOLD) {
            bookRepository.setHaveRead(bookId, true)
        }
    }

    companion object {
        const val HAVE_READ_THRESHOLD = 0.98f
    }
}
