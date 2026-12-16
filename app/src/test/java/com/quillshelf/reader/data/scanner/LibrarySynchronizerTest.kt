package com.quillshelf.reader.data.scanner

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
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
import org.junit.Test

class LibrarySynchronizerTest {

    private class FakeBookDao : BookDao {
        private val booksFlow = MutableStateFlow<List<BookEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllBooks(): Flow<List<BookEntity>> = booksFlow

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

        override suspend fun deleteByFilePaths(filePaths: List<String>) {
            val pathSet = filePaths.toSet()
            booksFlow.value = booksFlow.value.filterNot { it.filePath in pathSet }
        }

        override suspend fun deleteAll() {
            booksFlow.value = emptyList()
        }
    }

    private class FakeSafDocumentScanner : SafDocumentScanner {
        var documents: List<DiscoveredDocument> = emptyList()

        override suspend fun scanTree(treeUriString: String): List<DiscoveredDocument> = documents
    }

    @Test
    fun `sync inserts, updates on modification, preserves id, and removes deleted files`() = runTest {
        val fakeDao = FakeBookDao()
        val fakeScanner = FakeSafDocumentScanner()
        val synchronizer = LibrarySynchronizer(fakeDao, fakeScanner)

        fakeScanner.documents = listOf(
            DiscoveredDocument(
                documentUri = "content://tree/doc1",
                displayName = "The_Hobbit.epub",
                format = BookFormat.EPUB,
                sizeBytes = 1024L,
                lastModified = 100L,
                relativePath = "The_Hobbit.epub"
            ),
            DiscoveredDocument(
                documentUri = "content://tree/doc2",
                displayName = "Notes.md",
                format = BookFormat.MD,
                sizeBytes = 256L,
                lastModified = 200L,
                relativePath = "Notes.md"
            )
        )

        val firstSync = synchronizer.sync("content://tree", nowMillis = 1000L)
        assertEquals(SyncResult(addedCount = 2, updatedCount = 0, removedCount = 0, totalCount = 2), firstSync)

        val initialBook1 = fakeDao.getBookByFilePath("content://tree/doc1")
        assertNotNull(initialBook1)
        assertEquals("The Hobbit", initialBook1?.title)
        val originalBook1Id = initialBook1!!.id

        // Rescan with no changes -> idempotent
        val secondSync = synchronizer.sync("content://tree", nowMillis = 2000L)
        assertEquals(SyncResult(addedCount = 0, updatedCount = 0, removedCount = 0, totalCount = 2), secondSync)

        // Modify doc1 and remove doc2, add doc3
        fakeScanner.documents = listOf(
            DiscoveredDocument(
                documentUri = "content://tree/doc1",
                displayName = "The_Hobbit.epub",
                format = BookFormat.EPUB,
                sizeBytes = 2048L,
                lastModified = 300L,
                relativePath = "The_Hobbit.epub"
            ),
            DiscoveredDocument(
                documentUri = "content://tree/doc3",
                displayName = "Spec.docx",
                format = BookFormat.DOCX,
                sizeBytes = 512L,
                lastModified = 400L,
                relativePath = "Spec.docx"
            )
        )

        val thirdSync = synchronizer.sync("content://tree", nowMillis = 3000L)
        assertEquals(SyncResult(addedCount = 1, updatedCount = 1, removedCount = 1, totalCount = 2), thirdSync)

        val updatedBook1 = fakeDao.getBookByFilePath("content://tree/doc1")
        assertEquals(originalBook1Id, updatedBook1?.id)
        assertEquals(2048L, updatedBook1?.fileSizeBytes)
        assertEquals(300L, updatedBook1?.lastModified)

        assertNull(fakeDao.getBookByFilePath("content://tree/doc2"))
        assertNotNull(fakeDao.getBookByFilePath("content://tree/doc3"))
    }
}
