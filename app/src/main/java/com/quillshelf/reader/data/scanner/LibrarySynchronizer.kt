package com.quillshelf.reader.data.scanner

import com.quillshelf.reader.data.local.database.dao.BookDao
import com.quillshelf.reader.data.local.database.dao.TrashDao
import com.quillshelf.reader.data.local.database.entity.BookEntity
import com.quillshelf.reader.data.saf.DiscoveredDocument
import com.quillshelf.reader.data.saf.SafDocumentScanner
import com.quillshelf.reader.domain.model.BookFormat
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    private val syncMutex = Mutex()

    suspend fun sync(
        treeUriString: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SyncResult = syncMutex.withLock {
        val existingBooks = bookDao.getAllBooksOnce()

        val existingByPath = existingBooks.associateBy { it.filePath }.toMutableMap()
        val existingByHash = existingBooks
            .filter { !it.contentHash.isNullOrBlank() }
            .associateBy { it.contentHash!! }
            .toMutableMap()
        val existingMetadata = existingBooks.associate { it.filePath to (it.fileSizeBytes to it.lastModified) }
        val existingHashes = existingBooks
            .mapNotNull { book -> book.contentHash?.takeIf { it.isNotBlank() }?.let { book.filePath to it } }
            .toMap()

        val matchedExistingIds = HashSet<Long>()
        val seenBatchHashes = HashSet<String>()
        val seenBatchPaths = HashSet<String>()
        var addedCount = 0
        var updatedCount = 0

        suspend fun persistBatch(batch: List<DiscoveredDocument>) {
            val batchToInsert = mutableListOf<BookEntity>()
            val batchToUpdate = mutableListOf<BookEntity>()

            for (doc in batch) {
                val hashKey = doc.contentHash?.takeIf { it.isNotBlank() }
                if (!seenBatchPaths.add(doc.documentUri)) continue
                if (hashKey != null && !seenBatchHashes.add(hashKey)) continue

                val existingByExactPath = existingByPath[doc.documentUri]
                val existingByContentHash = hashKey?.let { existingByHash[it] }
                val existing = existingByExactPath ?: existingByContentHash

                if (existing == null) {
                    batchToInsert.add(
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
                        val updated = existing.copy(
                            filePath = targetPath,
                            format = doc.format,
                            fileSizeBytes = doc.sizeBytes,
                            lastModified = doc.lastModified,
                            contentHash = newHash
                        )
                        batchToUpdate.add(updated)
                        existingByPath[existing.filePath] = updated
                        existingByPath[targetPath] = updated
                        if (!newHash.isNullOrBlank()) {
                            existingByHash[newHash] = updated
                        }
                    }
                }
            }

            if (batchToInsert.isNotEmpty()) {
                val insertedIds = bookDao.insertBooks(batchToInsert)
                batchToInsert.forEachIndexed { index, entity ->
                    val id = insertedIds.getOrNull(index) ?: -1L
                    if (id > 0L) {
                        addedCount++
                        val persisted = entity.copy(id = id)
                        existingByPath[persisted.filePath] = persisted
                        if (!persisted.contentHash.isNullOrBlank()) {
                            existingByHash[persisted.contentHash] = persisted
                        }
                        matchedExistingIds.add(id)
                    } else {
                        val existing = existingByPath[entity.filePath]
                            ?: bookDao.getBookByFilePath(entity.filePath)
                        if (existing != null && existing.id > 0L) {
                            existingByPath[existing.filePath] = existing
                            if (!existing.contentHash.isNullOrBlank()) {
                                existingByHash[existing.contentHash] = existing
                            }
                            matchedExistingIds.add(existing.id)
                        }
                    }
                }
            }
            if (batchToUpdate.isNotEmpty()) {
                bookDao.updateBooks(batchToUpdate)
                updatedCount += batchToUpdate.size
            }
        }

        val discoveredDocs = safDocumentScanner.scanTreeProgressive(
            treeUriString = treeUriString,
            existingMetadata = existingMetadata,
            existingHashes = existingHashes,
            onBatchDiscovered = { batch -> persistBatch(batch) }
        )

        val deduplicatedDocs = deduplicateDiscoveredDocs(
            docs = discoveredDocs,
            existingPaths = existingByPath.keys
        )

        // Preserve trashed books during the 7-day grace period, and never wipe the library
        // if a scan unexpectedly returns zero documents (e.g., unreadable/unmounted storage).
        val shouldSkipDeletions = discoveredDocs.isEmpty() && existingBooks.isNotEmpty()
        val toDeletePaths = if (shouldSkipDeletions) {
            emptyList()
        } else {
            val latestTrashedIds = trashDao.getTrashedBookIds().toSet()
            existingBooks
                .filter { it.id !in matchedExistingIds && it.id !in latestTrashedIds }
                .map { it.filePath }
        }

        if (toDeletePaths.isNotEmpty()) {
            toDeletePaths.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                bookDao.deleteByFilePaths(chunk)
            }
        }

        return@withLock SyncResult(
            addedCount = addedCount,
            updatedCount = updatedCount,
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
