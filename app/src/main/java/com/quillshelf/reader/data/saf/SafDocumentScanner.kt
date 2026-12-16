package com.quillshelf.reader.data.saf

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.BookFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface SafDocumentScanner {
    suspend fun scanTree(treeUriString: String): List<DiscoveredDocument>
}

@Singleton
class SafDocumentScannerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : SafDocumentScanner {

    override suspend fun scanTree(treeUriString: String): List<DiscoveredDocument> =
        withContext(ioDispatcher) {
            val treeUri = Uri.parse(treeUriString)
            val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val discovered = mutableListOf<DiscoveredDocument>()
            scanDirectory(
                treeUri = treeUri,
                parentDocumentId = rootDocumentId,
                relativePrefix = "",
                out = discovered
            )
            discovered
        }

    private fun scanDirectory(
        treeUri: Uri,
        parentDocumentId: String,
        relativePrefix: String,
        out: MutableList<DiscoveredDocument>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            parentDocumentId
        )

        context.contentResolver.query(
            childrenUri,
            DOCUMENT_PROJECTION,
            null,
            null,
            null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modifiedCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = if (idCol >= 0) cursor.getString(idCol) else continue
                val displayName = if (nameCol >= 0) cursor.getString(nameCol) else continue
                if (displayName.startsWith(".")) continue

                val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else ""
                val relativePath = if (relativePrefix.isEmpty()) {
                    displayName
                } else {
                    "$relativePrefix/$displayName"
                }

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    scanDirectory(
                        treeUri = treeUri,
                        parentDocumentId = docId,
                        relativePrefix = relativePath,
                        out = out
                    )
                } else {
                    val format = BookFormat.fromFileName(displayName) ?: continue
                    val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                        cursor.getLong(sizeCol)
                    } else {
                        0L
                    }
                    val lastModified = if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) {
                        cursor.getLong(modifiedCol)
                    } else {
                        0L
                    }
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    out.add(
                        DiscoveredDocument(
                            documentUri = docUri.toString(),
                            displayName = displayName,
                            format = format,
                            sizeBytes = sizeBytes,
                            lastModified = lastModified,
                            relativePath = relativePath
                        )
                    )
                }
            }
        }
    }

    private companion object {
        val DOCUMENT_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
    }
}
