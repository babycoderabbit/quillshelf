package com.quillshelf.reader.data.scanner

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.local.database.entity.TrashRecordEntity
import com.quillshelf.reader.data.saf.DiscoveredDocument
import com.quillshelf.reader.data.saf.SafDocumentScanner
import com.quillshelf.reader.domain.model.BookFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySynchronizerTest {

    private class FakeBookDao : BookDao {
        private val booksFlow = MutableStateFlow<List<BookEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllBooks(): Flow<List<BookEntity>> = booksFlow

        override fun observeTrashedBooks(): Flow<List<BookEntity>> = booksFlow.map { emptyList() }

        override fun observeBookById(id: Long): Flow<BookEntity?> =
            booksFlow.map { list -> list.firstOrNull { it.id == id } }

        override fun observeBookCount(): Flow<Int> =
            booksFlow.map { it.size }

        override suspend fun getAllBooksOnce(): List<BookEntity> = booksFlow.value

        override suspend fun getBookByFilePath(filePath: String): BookEntity? =
            booksFlow.value.firstOrNull { it.filePath == filePath }

        override suspend fun insertBooks(books: List<BookEntity>): List<Long> {
            val current = booksFlow.value.toMutableList()
            val insertedIds = mutableListOf<Long>()
            for (book in books) {
                if (current.any { it.filePath == book.filePath }) {
                    insertedIds.add(-1L)
                } else {
                    val assignedId = if (book.id == 0L) nextId++ else book.id
                    current.add(book.copy(id = assignedId))
                    insertedIds.add(assignedId)
                }
            }
            booksFlow.value = current
            return insertedIds
        }

        override suspend fun updateBooks(books: List<BookEntity>) {
            val updatesById = books.associateBy { it.id }
            booksFlow.value = booksFlow.value.map { existing ->
                updatesById[existing.id] ?: existing
            }
        }

        override suspend fun updateBookError(bookId: Long, error: String?) {
            booksFlow.value = booksFlow.value.map { existing ->
                if (existing.id == bookId) existing.copy(lastError = error) else existing
            }
        }

        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {
            booksFlow.value = booksFlow.value.map { existing ->
                if (existing.id == bookId) existing.copy(isFavorite = isFavorite) else existing
            }
        }

        override suspend fun setToRead(bookId: Long, toRead: Boolean) {
            booksFlow.value = booksFlow.value.map { existing ->
                if (existing.id == bookId) existing.copy(toRead = toRead) else existing
            }
        }

        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {
            booksFlow.value = booksFlow.value.map { existing ->
                if (existing.id == bookId) existing.copy(haveRead = haveRead) else existing
            }
        }

        override suspend fun clearAllFavorites() {
            booksFlow.value = booksFlow.value.map { it.copy(isFavorite = false) }
        }

        override suspend fun clearAllToRead() {
            booksFlow.value = booksFlow.value.map { it.copy(toRead = false) }
        }

        override suspend fun clearAllHaveRead() {
            booksFlow.value = booksFlow.value.map { it.copy(haveRead = false) }
        }

        override suspend fun deleteBookById(bookId: Long) {
            booksFlow.value = booksFlow.value.filterNot { it.id == bookId }
        }

        override suspend fun updateBookMetadata(
            bookId: Long,
            titleOverride: String?,
            author: String?,
            series: String?
        ) {
            booksFlow.value = booksFlow.value.map { existing ->
                if (existing.id == bookId) {
                    existing.copy(titleOverride = titleOverride, author = author, series = series)
                } else {
                    existing
                }
            }
        }

        override suspend fun deleteByFilePaths(filePaths: List<String>) {
            val pathSet = filePaths.toSet()
            booksFlow.value = booksFlow.value.filterNot { it.filePath in pathSet }
        }

        override suspend fun deleteAll() {
            booksFlow.value = emptyList()
        }
    }

    private class FakeTrashDao : TrashDao {
        private val trashFlow = MutableStateFlow<List<TrashRecordEntity>>(emptyList())

        override suspend fun getTrashRecord(bookId: Long): TrashRecordEntity? =
            trashFlow.value.firstOrNull { it.bookId == bookId }

        override fun observeAllTrash(): Flow<List<TrashRecordEntity>> = trashFlow

        override suspend fun getTrashedBookIds(): List<Long> = trashFlow.value.map { it.bookId }

        override suspend fun getExpiredTrashRecords(cutoffTimestamp: Long): List<TrashRecordEntity> =
            trashFlow.value.filter { it.trashedTimestamp <= cutoffTimestamp }

        override suspend fun upsertTrashRecord(record: TrashRecordEntity) {
            trashFlow.value = trashFlow.value.filterNot { it.bookId == record.bookId } + record
        }

        override suspend fun deleteTrashRecord(bookId: Long) {
            trashFlow.value = trashFlow.value.filterNot { it.bookId == bookId }
        }
    }

    private class FakeSafDocumentScanner : SafDocumentScanner {
        var documents: List<DiscoveredDocument> = emptyList()

        override suspend fun scanTree(treeUriString: String): List<DiscoveredDocument> = documents
    }

    @Test
    fun `sync inserts, updates on modification, preserves id and metadata, and removes deleted files`() = runTest {
        val fakeDao = FakeBookDao()
        val fakeTrashDao = FakeTrashDao()
        val fakeScanner = FakeSafDocumentScanner()
        val synchronizer = LibrarySynchronizer(fakeDao, fakeTrashDao, fakeScanner)

        fakeScanner.documents = listOf(
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Books/The_Hobbit.epub",
                displayName = "The_Hobbit.epub",
                format = BookFormat.EPUB,
                sizeBytes = 1024L,
                lastModified = 100L,
                relativePath = "Books/The_Hobbit.epub",
                contentHash = "hash-hobbit"
            ),
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Notes.md",
                displayName = "Notes.md",
                format = BookFormat.MD,
                sizeBytes = 256L,
                lastModified = 200L,
                relativePath = "Notes.md",
                contentHash = "hash-notes"
            )
        )

        val firstSync = synchronizer.sync("device://all_storage", nowMillis = 1000L)
        assertEquals(SyncResult(addedCount = 2, updatedCount = 0, removedCount = 0, totalCount = 2), firstSync)

        val initialBook1 = fakeDao.getBookByFilePath("/storage/emulated/0/Books/The_Hobbit.epub")!!
        val originalBook1Id = initialBook1.id
        fakeDao.setFavorite(originalBook1Id, true)
        fakeDao.setToRead(originalBook1Id, true)
        fakeDao.setHaveRead(originalBook1Id, true)
        fakeDao.updateBookMetadata(originalBook1Id, "Hobbit Custom", "J.R.R. Tolkien", "Middle-earth")

        // Rescan with no changes -> idempotent
        val secondSync = synchronizer.sync("device://all_storage", nowMillis = 2000L)
        assertEquals(SyncResult(addedCount = 0, updatedCount = 0, removedCount = 0, totalCount = 2), secondSync)

        // Modify doc1 and remove doc2, add doc3
        fakeScanner.documents = listOf(
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Books/The_Hobbit.epub",
                displayName = "The_Hobbit.epub",
                format = BookFormat.EPUB,
                sizeBytes = 2048L,
                lastModified = 300L,
                relativePath = "Books/The_Hobbit.epub",
                contentHash = "hash-hobbit-v2"
            ),
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Spec.docx",
                displayName = "Spec.docx",
                format = BookFormat.DOCX,
                sizeBytes = 512L,
                lastModified = 400L,
                relativePath = "Spec.docx",
                contentHash = "hash-spec"
            )
        )

        val thirdSync = synchronizer.sync("device://all_storage", nowMillis = 3000L)
        assertEquals(SyncResult(addedCount = 1, updatedCount = 1, removedCount = 1, totalCount = 2), thirdSync)

        val updatedBook1 = fakeDao.getBookByFilePath("/storage/emulated/0/Books/The_Hobbit.epub")!!
        assertEquals(originalBook1Id, updatedBook1.id)
        assertEquals(2048L, updatedBook1.fileSizeBytes)
        assertTrue(updatedBook1.isFavorite)
        assertTrue(updatedBook1.toRead)
        assertTrue(updatedBook1.haveRead)
        assertEquals("Hobbit Custom", updatedBook1.titleOverride)
        assertEquals("Middle-earth", updatedBook1.series)

        assertNull(fakeDao.getBookByFilePath("/storage/emulated/0/Notes.md"))
        assertNotNull(fakeDao.getBookByFilePath("/storage/emulated/0/Spec.docx"))
    }

    @Test
    fun `deduplicates identical content across folders and preserves trashed books`() = runTest {
        val fakeDao = FakeBookDao()
        val fakeTrashDao = FakeTrashDao()
        val fakeScanner = FakeSafDocumentScanner()
        val synchronizer = LibrarySynchronizer(fakeDao, fakeTrashDao, fakeScanner)

        fakeScanner.documents = listOf(
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Books/Dune.epub",
                displayName = "Dune.epub",
                format = BookFormat.EPUB,
                sizeBytes = 4096L,
                lastModified = 100L,
                relativePath = "Books/Dune.epub",
                contentHash = "same-sha256-dune"
            ),
            DiscoveredDocument(
                documentUri = "/storage/emulated/0/Downloads/Backup/Dune_copy.epub",
                displayName = "Dune_copy.epub",
                format = BookFormat.EPUB,
                sizeBytes = 4096L,
                lastModified = 100L,
                relativePath = "Downloads/Backup/Dune_copy.epub",
                contentHash = "same-sha256-dune"
            )
        )

        val sync1 = synchronizer.sync("device://all_storage", nowMillis = 1000L)
        assertEquals(1, sync1.addedCount)
        assertEquals(1, sync1.totalCount)
        assertEquals(1, fakeDao.getAllBooksOnce().size)

        val dune = fakeDao.getAllBooksOnce().first()
        assertEquals("/storage/emulated/0/Books/Dune.epub", dune.filePath)

        // Move Dune to trash and remove from scan results -> must NOT be purged from Room
        fakeTrashDao.upsertTrashRecord(
            TrashRecordEntity(
                bookId = dune.id,
                originalFilePath = dune.filePath,
                trashedTimestamp = 2000L
            )
        )
        fakeScanner.documents = emptyList()

        val sync2 = synchronizer.sync("device://all_storage", nowMillis = 3000L)
        assertEquals(0, sync2.removedCount)
        assertEquals(1, fakeDao.getAllBooksOnce().size)
    }
}
