package com.quillshelf.reader

import com.quillshelf.reader.data.engine.DocumentEngineRegistry
import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DocumentRepositoryImpl
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.TrashRepositoryImpl
import com.quillshelf.reader.data.trash.TrashFileManager
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

class Phase3BookActionsTest {

    @Test
    fun favoriteAndToRead_canBeEnabledIndependentlyWithoutChangingHaveRead() = runBlocking {
        val repo = InMemoryPhase3BookRepository(
            listOf(
                Book(
                    id = 1L,
                    title = "Dune",
                    filePath = "/books/dune.epub",
                    format = BookFormat.EPUB,
                    dateAdded = 100L
                )
            )
        )

        repo.setFavorite(1L, true)
        repo.setToRead(1L, true)

        val updated = repo.getBook(1L)!!
        assertTrue(updated.isFavorite)
        assertTrue(updated.toRead)
        assertFalse(updated.haveRead)
    }

    @Test
    fun haveRead_autoPopulatesAt100Percent_andManualOverrideSticks() = runBlocking {
        val bookRepo = InMemoryPhase3BookRepository(
            listOf(
                Book(
                    id = 1L,
                    title = "Foundation",
                    filePath = "/books/foundation.epub",
                    format = BookFormat.EPUB,
                    dateAdded = 100L
                )
            )
        )
        val progressRepo = InMemoryPhase3ProgressRepository()
        val docRepo = DocumentRepositoryImpl(
            bookRepository = bookRepo,
            chapterRepository = NoOpChapterRepository(),
            readingProgressRepository = progressRepo,
            engineRegistry = DocumentEngineRegistry(emptySet())
        )

        // Start at 50% -> still not Have Read
        docRepo.updateReadingPosition(bookId = 1L, characterOffset = 500L, totalCharacterCount = 1000L)
        assertFalse(bookRepo.getBook(1L)!!.haveRead)

        // Reach 100% -> automatically marks Have Read = true
        docRepo.updateReadingPosition(bookId = 1L, characterOffset = 1000L, totalCharacterCount = 1000L)
        assertTrue(bookRepo.getBook(1L)!!.haveRead)

        // User manually unmarks Have Read = false
        bookRepo.setHaveRead(1L, false)
        assertFalse(bookRepo.getBook(1L)!!.haveRead)

        // Subsequent progress update at 100% must NOT overwrite manual override
        docRepo.updateReadingPosition(bookId = 1L, characterOffset = 1000L, totalCharacterCount = 1000L)
        assertFalse(bookRepo.getBook(1L)!!.haveRead)

        // Manual mark Have Read = true at 30% also sticks
        bookRepo.setHaveRead(1L, true)
        docRepo.updateReadingPosition(bookId = 1L, characterOffset = 300L, totalCharacterCount = 1000L)
        assertTrue(bookRepo.getBook(1L)!!.haveRead)
    }

    @Test
    fun trashFileManager_movesRestoresAndPurgesExpiredOnly() = runBlocking {
        val tempRoot = Files.createTempDirectory("quillshelf_trash_test").toFile()
        try {
            val libraryDir = File(tempRoot, "library").apply { mkdirs() }
            val trashDir = File(tempRoot, "trash")
            val file1 = File(libraryDir, "old_book.pdf").apply { writeText("old content") }
            val file2 = File(libraryDir, "recent_book.epub").apply { writeText("recent content") }

            val trashFileManager = TrashFileManager(trashDir)
            val trashDao = InMemoryTrashDao()
            val bookDao = InMemoryMinimalBookDao()
            val trashRepo = TrashRepositoryImpl(trashDao, bookDao, trashFileManager)

            val now = 1_000_000_000L
            val eightDaysAgo = now - TimeUnit.DAYS.toMillis(8)
            val twoDaysAgo = now - TimeUnit.DAYS.toMillis(2)

            // Move both files to trash
            trashRepo.moveToTrash(1L, file1.absolutePath, timestamp = eightDaysAgo)
            trashRepo.moveToTrash(2L, file2.absolutePath, timestamp = twoDaysAgo)

            assertFalse(file1.exists())
            assertFalse(file2.exists())
            assertTrue(trashFileManager.trashedFileFor(1L, file1.absolutePath).exists())
            assertTrue(trashFileManager.trashedFileFor(2L, file2.absolutePath).exists())

            // Purge older than 7 days -> deletes book 1 only
            val purgedCount = trashRepo.purgeExpiredTrash(now - TimeUnit.DAYS.toMillis(7))
            assertEquals(1, purgedCount)
            assertFalse(trashFileManager.trashedFileFor(1L, file1.absolutePath).exists())
            assertTrue(trashFileManager.trashedFileFor(2L, file2.absolutePath).exists())

            // Restore book 2 -> moves back to original path
            trashRepo.restoreFromTrash(2L)
            assertTrue(file2.exists())
            assertEquals("recent content", file2.readText())
            assertFalse(trashFileManager.trashedFileFor(2L, file2.absolutePath).exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private class InMemoryPhase3BookRepository(initial: List<Book>) : BookRepository {
        private val books = MutableStateFlow(initial)

        fun getBook(id: Long): Book? = books.value.firstOrNull { it.id == id }

        override fun observeAllBooks(): Flow<List<Book>> = books
        override fun observeTrashedBooks(): Flow<List<Book>> = MutableStateFlow(emptyList())
        override fun observeBookById(bookId: Long): Flow<Book?> =
            books.map { list -> list.firstOrNull { it.id == bookId } }

        override fun observeBookCount(): Flow<Int> = books.map { it.size }
        override suspend fun getBookByFilePath(filePath: String): Book? =
            books.value.firstOrNull { it.filePath == filePath }

        override suspend fun updateBookError(bookId: Long, error: String?) {}
        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {
            books.value = books.value.map { if (it.id == bookId) it.copy(isFavorite = isFavorite) else it }
        }

        override suspend fun setToRead(bookId: Long, toRead: Boolean) {
            books.value = books.value.map { if (it.id == bookId) it.copy(toRead = toRead) else it }
        }

        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {
            books.value = books.value.map { if (it.id == bookId) it.copy(haveRead = haveRead) else it }
        }

        override suspend fun clearAllFavorites() {}
        override suspend fun clearAllToRead() {}
        override suspend fun clearAllHaveRead() {}
        override suspend fun updateBookMetadata(
            bookId: Long,
            titleOverride: String?,
            author: String?,
            series: String?
        ) {
            books.value = books.value.map {
                if (it.id == bookId) it.copy(titleOverride = titleOverride, author = author, series = series) else it
            }
        }

        override suspend fun deleteBookById(bookId: Long) {}
    }

    private class InMemoryPhase3ProgressRepository : ReadingProgressRepository {
        private val map = MutableStateFlow<Map<Long, ReadingProgress>>(emptyMap())

        override fun observeProgress(bookId: Long): Flow<ReadingProgress?> = map.map { it[bookId] }
        override fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgress>> =
            map.map { it.values.sortedByDescending { p -> p.lastReadTimestamp }.take(limit) }

        override fun observeProgressCount(): Flow<Int> = map.map { it.size }
        override suspend fun saveProgress(progress: ReadingProgress) {
            map.value = map.value + (progress.bookId to progress)
        }

        override suspend fun deleteProgress(bookId: Long) {
            map.value = map.value - bookId
        }
    }

    private class NoOpChapterRepository : ChapterRepository {
        override fun observeChaptersForBook(bookId: Long): Flow<List<Chapter>> = MutableStateFlow(emptyList())
        override fun observeChapterCount(): Flow<Int> = MutableStateFlow(0)
        override suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): Chapter? = null
        override suspend fun replaceChaptersForBook(bookId: Long, chapters: List<Chapter>) {}
    }

    private class InMemoryTrashDao : TrashDao {
        private val records = MutableStateFlow<List<TrashRecordEntity>>(emptyList())

        override suspend fun getTrashRecord(bookId: Long): TrashRecordEntity? =
            records.value.firstOrNull { it.bookId == bookId }

        override fun observeAllTrash(): Flow<List<TrashRecordEntity>> = records
        override suspend fun getTrashedBookIds(): List<Long> = records.value.map { it.bookId }
        override suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecordEntity> =
            records.value.filter { it.trashedTimestamp <= cutoffTimestamp }

        override suspend fun upsertTrashRecord(record: TrashRecordEntity) {
            records.value = records.value.filterNot { it.bookId == record.bookId } + record
        }

        override suspend fun deleteTrashRecord(bookId: Long) {
            records.value = records.value.filterNot { it.bookId == bookId }
        }
    }

    private class InMemoryMinimalBookDao : BookDao {
        val deletedIds = mutableListOf<Long>()
        override fun observeAllBooks(): Flow<List<BookEntity>> = MutableStateFlow(emptyList())
        override fun observeTrashedBooks(): Flow<List<BookEntity>> = MutableStateFlow(emptyList())
        override fun observeBookById(id: Long): Flow<BookEntity?> = MutableStateFlow(null)
        override fun observeBookCount(): Flow<Int> = MutableStateFlow(0)
        override suspend fun getAllBooksOnce(): List<BookEntity> = emptyList()
        override suspend fun getBookByFilePath(filePath: String): BookEntity? = null
        override suspend fun insertBooks(books: List<BookEntity>): List<Long> = emptyList()
        override suspend fun updateBooks(books: List<BookEntity>) {}
        override suspend fun updateBookError(bookId: Long, error: String?) {}
        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {}
        override suspend fun setToRead(bookId: Long, toRead: Boolean) {}
        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {}
        override suspend fun clearAllFavorites() {}
        override suspend fun clearAllToRead() {}
        override suspend fun clearAllHaveRead() {}
        override suspend fun updateBookMetadata(bookId: Long, titleOverride: String?, author: String?, series: String?) {}
        override suspend fun deleteBookById(bookId: Long) {
            deletedIds.add(bookId)
        }

        override suspend fun deleteByFilePaths(filePaths: List<String>) {}
        override suspend fun deleteAll() {}
    }
}
