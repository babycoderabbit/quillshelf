package com.quillshelf.reader.data.saf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SafLibraryManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun takePersistableReadPermission(treeUri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    fun releasePersistableReadPermission(treeUriString: String) {
        runCatching {
            val uri = Uri.parse(treeUriString)
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun hasValidReadPermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val targetUri = Uri.parse(treeUriString)
        val hasPersistedGrant = context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == targetUri && permission.isReadPermission
        }
        if (!hasPersistedGrant) return false

        return runCatching {
            DocumentFile.fromTreeUri(context, targetUri)?.canRead() == true
        }.getOrDefault(false)
    }

    fun buildChildrenUri(treeUriString: String): Uri? {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        }.getOrNull()
    }
}
