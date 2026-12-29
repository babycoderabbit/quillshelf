package com.quillshelf.reader.data.trash

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages physical file moves into and out of the app-private trash directory
 * (`<filesDir>/trash`) so trashed books disappear from device folders during
 * the 7-day grace period and can be restored to their original paths.
 */
@Singleton
class TrashFileManager(
    private val trashDir: File
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, "trash"))

    fun trashedFileFor(bookId: Long, originalFilePath: String): File {
        val originalName = File(originalFilePath).name.ifBlank { "book_$bookId" }
        return File(trashDir, "${bookId}_$originalName")
    }

    fun moveFileToTrash(bookId: Long, originalFilePath: String): Boolean {
        val source = File(originalFilePath)
        if (!source.exists() || !source.isFile) return false
        if (!trashDir.exists() && !trashDir.mkdirs()) return false

        val destination = trashedFileFor(bookId, originalFilePath)
        return moveFile(source, destination)
    }

    fun restoreFileFromTrash(bookId: Long, originalFilePath: String): Boolean {
        val trashedFile = trashedFileFor(bookId, originalFilePath)
        if (!trashedFile.exists() || !trashedFile.isFile) return false

        val target = File(originalFilePath)
        target.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        return moveFile(trashedFile, target)
    }

    fun deleteTrashedFile(bookId: Long, originalFilePath: String): Boolean {
        var deleted = false
        val trashedFile = trashedFileFor(bookId, originalFilePath)
        if (trashedFile.exists()) {
            deleted = runCatching { trashedFile.delete() }.getOrDefault(false) || deleted
        }
        val originalFile = File(originalFilePath)
        if (originalFile.exists()) {
            deleted = runCatching { originalFile.delete() }.getOrDefault(false) || deleted
        }
        return deleted
    }

    private fun moveFile(source: File, destination: File): Boolean {
        if (source.absolutePath == destination.absolutePath) return true
        if (destination.exists()) {
            runCatching { destination.delete() }
        }
        if (runCatching { source.renameTo(destination) }.getOrDefault(false)) {
            return true
        }
        return runCatching {
            source.inputStream().use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (!source.delete()) {
                runCatching { destination.delete() }
                false
            } else {
                true
            }
        }.getOrElse {
            runCatching { destination.delete() }
            false
        }
    }
}
