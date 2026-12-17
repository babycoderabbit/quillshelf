package com.quillshelf.reader.data.scanner

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.saf.DiscoveredDocument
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
    private val trashDao: TrashDao,
    private val safDocumentScanner: SafDocumentScanner
) {

    suspend fun sync(
        treeUriString: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SyncResult {
        val discoveredDocs = safDocumentScanner.scanTree(treeUriString)
        val existingBooks = bookDao.getAllBooksOnce()
        val trashedIds = trashDao.getTrashedBookIds().toSet()

        val existingByPath = existingBooks.associateBy { it.filePath }
        val existingByHash = existingBooks
            .filter { !it.contentHash.isNullOrBlank() }
            .associateBy { it.contentHash!! }

        val deduplicatedDocs = deduplicateDiscoveredDocs(
            docs = discoveredDocs,
            existingPaths = existingByPath.keys
        )

        val toInsert = mutableListOf<BookEntity>()
        val toUpdate = mutableListOf<BookEntity>()
        val matchedExistingIds = HashSet<Long>()

        for (doc in deduplicatedDocs) {
            val existingByExactPath = existingByPath[doc.documentUri]
            val existingByContentHash = doc.contentHash?.let { existingByHash[it] }
            val existing = existingByExactPath ?: existingByContentHash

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
                        lastModified = doc.lastModified,
                        contentHash = doc.contentHash
                    )
                )
            } else {
                matchedExistingIds.add(existing.id)
                val targetPath = if (existingByExactPath != null) {
                    existing.filePath
                } else {
                    doc.documentUri
                }
                val newHash = doc.contentHash ?: existing.contentHash
                if (
                    existing.filePath != targetPath ||
                    existing.lastModified != doc.lastModified ||
                    existing.fileSizeBytes != doc.sizeBytes ||
                    existing.format != doc.format ||
                    existing.contentHash != newHash
                ) {
                    toUpdate.add(
                        existing.copy(
                            filePath = targetPath,
                            format = doc.format,
                            fileSizeBytes = doc.sizeBytes,
                            lastModified = doc.lastModified,
                            contentHash = newHash
                        )
                    )
                }
            }
        }

        // Preserve trashed books during the 7-day grace period
        val toDeletePaths = existingBooks
            .filter { it.id !in matchedExistingIds && it.id !in trashedIds }
            .map { it.filePath }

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
            totalCount = deduplicatedDocs.size
        )
    }

    private fun deduplicateDiscoveredDocs(
        docs: List<DiscoveredDocument>,
        existingPaths: Set<String>
    ): List<DiscoveredDocument> {
        val uniqueByPath = docs.associateBy { it.documentUri }.values.toList()
        val grouped = uniqueByPath.groupBy { doc ->
            doc.contentHash?.takeIf { it.isNotBlank() } ?: "path:${doc.documentUri}"
        }
        return grouped.values.map { group ->
            if (group.size == 1) {
                group.first()
            } else {
                group.sortedWith(
                    compareByDescending<DiscoveredDocument> { it.documentUri in existingPaths }
                        .thenBy { it.documentUri.length }
                        .thenBy { it.documentUri }
                ).first()
            }
        }
    }

    private companion object {
        const val DELETE_CHUNK_SIZE = 500
    }
}
