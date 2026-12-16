package com.quillshelf.reader.data.scanner

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.saf.SafDocumentScanner
import com.quillshelf.reader.domain.model.BookFormat
import javax.inject.Inject
import javax.inject.Singleton

data class SyncResult(
    val addedCount: Int,
    val updatedCount: Int,
    val removedCount: Int,
    val totalCount: Int
)

@Singleton
class LibrarySynchronizer @Inject constructor(
    private val bookDao: BookDao,
    private val safDocumentScanner: SafDocumentScanner
) {

    suspend fun sync(
        treeUriString: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SyncResult {
        val discoveredDocs = safDocumentScanner.scanTree(treeUriString)
        val discoveredByPath = discoveredDocs.associateBy { it.documentUri }

        val existingBooks = bookDao.getAllBooksOnce()
        val existingByPath = existingBooks.associateBy { it.filePath }

        val toInsert = mutableListOf<BookEntity>()
        val toUpdate = mutableListOf<BookEntity>()

        for ((path, doc) in discoveredByPath) {
            val existing = existingByPath[path]
            if (existing == null) {
                toInsert.add(
                    BookEntity(
                        title = BookFormat.extractTitleFromFileName(doc.displayName),
                        author = null,
                        filePath = doc.documentUri,
                        format = doc.format,
                        coverImagePath = null,
                        dateAdded = nowMillis,
                        fileSizeBytes = doc.sizeBytes,
                        lastModified = doc.lastModified
                    )
                )
            } else if (
                existing.lastModified != doc.lastModified ||
                existing.fileSizeBytes != doc.sizeBytes ||
                existing.format != doc.format
            ) {
                toUpdate.add(
                    existing.copy(
                        format = doc.format,
                        fileSizeBytes = doc.sizeBytes,
                        lastModified = doc.lastModified
                    )
                )
            }
        }

        val toDeletePaths = existingByPath.keys.filter { it !in discoveredByPath }

        if (toInsert.isNotEmpty()) {
            bookDao.insertBooks(toInsert)
        }
        if (toUpdate.isNotEmpty()) {
            bookDao.updateBooks(toUpdate)
        }
        if (toDeletePaths.isNotEmpty()) {
            toDeletePaths.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                bookDao.deleteByFilePaths(chunk)
            }
        }

        return SyncResult(
            addedCount = toInsert.size,
            updatedCount = toUpdate.size,
            removedCount = toDeletePaths.size,
            totalCount = discoveredByPath.size
        )
    }

    private companion object {
        const val DELETE_CHUNK_SIZE = 500
    }
}
