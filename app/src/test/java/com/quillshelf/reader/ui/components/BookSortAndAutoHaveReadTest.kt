package com.quillshelf.reader.ui.components

import com.quillshelf.reader.data.engine.DocumentEngineRegistry
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DocumentRepositoryImpl
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.ui.library.BookWithProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSortAndAutoHaveReadTest {

    private val bookAlpha = BookWithProgress(
        book = Book(
            id = 1L,
            title = "Zebra Original",
            titleOverride = "Alpha Custom",
            filePath = "/books/zeta.pdf",
            format = BookFormat.PDF,
            dateAdded = 100L,
            fileSizeBytes = 500L,
            lastModified = 200L
        ),
        progress = ReadingProgress(
            bookId = 1L,
            textPosition = "offset:10",
            characterOffset = 10L,
            percentageComplete = 0.2f,
            lastReadTimestamp = 300L
        )
    )

    private val bookBeta = BookWithProgress(
        book = Book(
            id = 2L,
            title = "beta Book",
            filePath = "/books/alpha.epub",
            format = BookFormat.EPUB,
            dateAdded = 200L,
            fileSizeBytes = 2000L,
            lastModified = 100L
        ),
        progress = ReadingProgress(
            bookId = 2L,
            textPosition = "offset:50",
            characterOffset = 50L,
            percentageComplete = 0.5f,
            lastReadTimestamp = 900L
        )
    )

    private val bookGamma = BookWithProgress(
        book = Book(
            id = 3L,
            title = "Gamma Book",
            filePath = "/books/mid.txt",
            format = BookFormat.TXT,
            dateAdded = 300L,
            fileSizeBytes = 1000L,
            lastModified = 500L
        ),
        progress = null
    )

    private val sampleBooks = listOf(bookGamma, bookAlpha, bookBeta)

    @Test
    fun sortBooks_byName_usesDisplayTitleCaseInsensitive() {
        val sorted = sortBooks(sampleBooks, BookSortOption.NAME)
        assertEquals(listOf(1L, 2L, 3L), sorted.map { it.book.id })
    }

    @Test
    fun sortBooks_byFileName_usesFileNameCaseInsensitive() {
        val sorted = sortBooks(sampleBooks, BookSortOption.FILE_NAME)
        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.book.id })
    }

    @Test
    fun sortBooks_byFileFormat_sortsByFormatNameAscending() {
        val sorted = sortBooks(sampleBooks, BookSortOption.FILE_FORMAT)
        assertEquals(listOf(BookFormat.EPUB, BookFormat.PDF, BookFormat.TXT), sorted.map { it.book.format })
    }

    @Test
    fun sortBooks_byFileSize_sortsDescending() {
        val sorted = sortBooks(sampleBooks, BookSortOption.FILE_SIZE)
        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.book.id })
    }

    @Test
    fun sortBooks_byModifiedTime_sortsDescending() {
        val sorted = sortBooks(sampleBooks, BookSortOption.MODIFIED_TIME)
        assertEquals(listOf(3L, 1L, 2L), sorted.map { it.book.id })
    }

    @Test
    fun sortBooks_byDateRead_sortsDescendingWithNullAsZero() {
        val sorted = sortBooks(sampleBooks, BookSortOption.DATE_READ)
        assertEquals(listOf(2L, 1L, 3L), sorted.map { it.book.id })
    }

    @Test
    fun updateReadingPosition_belowThreshold_doesNotMarkHaveRead() = runTest {
        val fakeBookRepo = FakeBookRepository()
        val fakeProgressRepo = FakeReadingProgressRepository()
        val repository = DocumentRepositoryImpl(
            bookRepository = fakeBookRepo,
            chapterRepository = FakeChapterRepository(),
            readingProgressRepository = fakeProgressRepo,
            engineRegistry = DocumentEngineRegistry(emptySet())
        )

        repository.updateReadingPosition(bookId = 42L, characterOffset = 97L, totalCharacterCount = 100L)

        assertFalse(fakeBookRepo.haveReadCalls.contains(42L to true))
        assertEquals(0.97f, fakeProgressRepo.savedProgress.single().percentageComplete)
    }

    @Test
    fun updateReadingPosition_atOrAboveThreshold_marksHaveRead() = runTest {
        val fakeBookRepo = FakeBookRepository()
        val fakeProgressRepo = FakeReadingProgressRepository()
        val repository = DocumentRepositoryImpl(
            bookRepository = fakeBookRepo,
            chapterRepository = FakeChapterRepository(),
            readingProgressRepository = fakeProgressRepo,
            engineRegistry = DocumentEngineRegistry(emptySet())
        )

        repository.updateReadingPosition(bookId = 42L, characterOffset = 98L, totalCharacterCount = 100L)
        assertTrue(fakeBookRepo.haveReadCalls.contains(42L to true))

        fakeBookRepo.haveReadCalls.clear()
        repository.updateReadingPosition(bookId = 43L, characterOffset = 100L, totalCharacterCount = 100L)
        assertTrue(fakeBookRepo.haveReadCalls.contains(43L to true))
    }

    @Test
    fun updateReadingPosition_zeroTotalCharacters_doesNotMarkHaveRead() = runTest {
        val fakeBookRepo = FakeBookRepository()
        val fakeProgressRepo = FakeReadingProgressRepository()
        val repository = DocumentRepositoryImpl(
            bookRepository = fakeBookRepo,
            chapterRepository = FakeChapterRepository(),
            readingProgressRepository = fakeProgressRepo,
            engineRegistry = DocumentEngineRegistry(emptySet())
        )

        repository.updateReadingPosition(bookId = 44L, characterOffset = 10L, totalCharacterCount = 0L)
        assertTrue(fakeBookRepo.haveReadCalls.isEmpty())
    }

    private class FakeBookRepository : BookRepository {
        val haveReadCalls = mutableListOf<Pair<Long, Boolean>>()

        override fun observeAllBooks(): Flow<List<Book>> = flowOf(emptyList())
        override fun observeTrashedBooks(): Flow<List<Book>> = flowOf(emptyList())
        override fun observeBookById(bookId: Long): Flow<Book?> = flowOf(null)
        override fun observeBookCount(): Flow<Int> = flowOf(0)
        override suspend fun getBookByFilePath(filePath: String): Book? = null
        override suspend fun updateBookError(bookId: Long, error: String?) = Unit
        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) = Unit
        override suspend fun setToRead(bookId: Long, toRead: Boolean) = Unit
        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {
            haveReadCalls += bookId to haveRead
        }
        override suspend fun clearAllFavorites() = Unit
        override suspend fun clearAllToRead() = Unit
        override suspend fun clearAllHaveRead() = Unit
        override suspend fun deleteBookById(bookId: Long) = Unit
        override suspend fun updateBookMetadata(
            bookId: Long,
            titleOverride: String?,
            author: String?,
            series: String?
        ) = Unit
    }

    private class FakeChapterRepository : ChapterRepository {
        override fun observeChaptersForBook(bookId: Long): Flow<List<Chapter>> = flowOf(emptyList())
        override fun observeChapterCount(): Flow<Int> = flowOf(0)
        override suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): Chapter? = null
        override suspend fun replaceChaptersForBook(bookId: Long, chapters: List<Chapter>) = Unit
    }

    private class FakeReadingProgressRepository : ReadingProgressRepository {
        val savedProgress = mutableListOf<ReadingProgress>()

        override fun observeProgress(bookId: Long): Flow<ReadingProgress?> = flowOf(null)
        override fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgress>> = flowOf(emptyList())
        override fun observeProgressCount(): Flow<Int> = flowOf(0)
        override suspend fun saveProgress(progress: ReadingProgress) {
            savedProgress += progress
        }
        override suspend fun deleteProgress(bookId: Long) = Unit
    }
}
