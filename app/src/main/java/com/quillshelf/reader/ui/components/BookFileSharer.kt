package com.quillshelf.reader.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import java.io.File

/**
 * Helpers for sharing local book files via FileProvider and copying selected
 * books into a user-picked SAF directory.
 */
object BookFileSharer {

    fun shareBooks(context: Context, books: List<Book>) {
        val uris = ArrayList<Uri>()
        books.forEach { book ->
            val file = File(book.filePath)
            if (file.exists() && file.isFile) {
                runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }.getOrNull()?.let { uris.add(it) }
            }
        }

        if (uris.isEmpty()) {
            Toast.makeText(context, "Selected file(s) not found on storage", Toast.LENGTH_SHORT).show()
            return
        }

        val shareIntent = if (uris.size == 1) {
            val book = books.firstOrNull()
            Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeForFormat(book?.format)
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_SUBJECT, book?.displayTitle ?: "Book")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(shareIntent, "Share book${if (uris.size > 1) "s" else ""}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }

    fun copyBooksToTreeUri(context: Context, books: List<Book>, treeUri: Uri): Int {
        val targetDir = DocumentFile.fromTreeUri(context, treeUri) ?: return 0
        var copiedCount = 0
        books.forEach { book ->
            val source = File(book.filePath)
            if (!source.exists() || !source.isFile) return@forEach
            val mime = mimeTypeForFormat(book.format)
            val destFile = targetDir.createFile(mime, source.name) ?: return@forEach
            val ok = runCatching {
                context.contentResolver.openOutputStream(destFile.uri)?.use { out ->
                    source.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: false
            }.isSuccess
            if (ok) copiedCount++
        }
        return copiedCount
    }

    private fun mimeTypeForFormat(format: BookFormat?): String = when (format) {
        BookFormat.PDF -> "application/pdf"
        BookFormat.EPUB -> "application/epub+zip"
        BookFormat.MOBI -> "application/x-mobipocket-ebook"
        BookFormat.MD -> "text/markdown"
        BookFormat.TXT -> "text/plain"
        BookFormat.DOCX -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        null -> "*/*"
    }
}
