package com.quillshelf.reader.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import java.io.File

data class ExternalAppTarget(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?
)

/**
 * Helpers for sharing local book files via FileProvider, querying all installed apps
 * capable of opening a book format via PackageManager, and copying selected books
 * into a user-picked SAF directory.
 */
object BookFileSharer {

    fun queryOpenWithApps(context: Context, book: Book): List<ExternalAppTarget> {
        val uri = uriForBook(context, book) ?: return emptyList()
        val mime = mimeTypeForFormat(book.format)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val pm = context.packageManager
        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                viewIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        return resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .map { info ->
                ExternalAppTarget(
                    packageName = info.activityInfo.packageName,
                    activityName = info.activityInfo.name,
                    label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { info.activityInfo.packageName },
                    icon = runCatching { info.loadIcon(pm) }.getOrNull()
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun openWithApp(context: Context, book: Book, target: ExternalAppTarget) {
        val uri = uriForBook(context, book) ?: run {
            Toast.makeText(context, "File not found on storage", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeTypeForFormat(book.format))
            component = ComponentName(target.packageName, target.activityName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Unable to open with ${target.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWithChooser(context: Context, book: Book) {
        val uri = uriForBook(context, book) ?: run {
            Toast.makeText(context, "File not found on storage", Toast.LENGTH_SHORT).show()
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeTypeForFormat(book.format))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, "Open ${book.displayTitle} with")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(chooser) }.onFailure {
            Toast.makeText(context, "No compatible app found", Toast.LENGTH_SHORT).show()
        }
    }

    private fun uriForBook(context: Context, book: Book): Uri? {
        if (book.filePath.startsWith("content://")) {
            return Uri.parse(book.filePath)
        }
        val file = File(book.filePath)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }.getOrNull()
    }

    fun shareBooks(context: Context, books: List<Book>) {
        val uris = ArrayList<Uri>()
        books.forEach { book ->
            uriForBook(context, book)?.let { uris.add(it) }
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
            val mime = mimeTypeForFormat(book.format)
            val ok = if (book.filePath.startsWith("content://")) {
                runCatching {
                    val sourceUri = Uri.parse(book.filePath)
                    val sourceDoc = DocumentFile.fromSingleUri(context, sourceUri)
                    val fileName = sourceDoc?.name?.takeIf { it.isNotBlank() }
                        ?: "${book.displayTitle}.${book.format.name.lowercase()}"
                    val destFile = targetDir.createFile(mime, fileName) ?: return@runCatching false
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        context.contentResolver.openOutputStream(destFile.uri)?.use { out ->
                            input.copyTo(out)
                            true
                        } ?: false
                    } ?: false
                }.getOrDefault(false)
            } else {
                val source = File(book.filePath)
                if (!source.exists() || !source.isFile) return@forEach
                val destFile = targetDir.createFile(mime, source.name) ?: return@forEach
                runCatching {
                    context.contentResolver.openOutputStream(destFile.uri)?.use { out ->
                        source.inputStream().use { input ->
                            input.copyTo(out)
                            true
                        }
                    } ?: false
                }.getOrDefault(false)
            }
            if (ok) copiedCount++
        }
        return copiedCount
    }

    fun mimeTypeForFormat(format: BookFormat?): String = when (format) {
        BookFormat.PDF -> "application/pdf"
        BookFormat.EPUB -> "application/epub+zip"
        BookFormat.MOBI -> "application/x-mobipocket-ebook"
        BookFormat.MD -> "text/markdown"
        BookFormat.TXT -> "text/plain"
        BookFormat.DOCX -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        null -> "*/*"
    }
}
