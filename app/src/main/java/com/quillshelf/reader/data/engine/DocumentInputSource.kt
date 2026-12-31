package com.quillshelf.reader.data.engine

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

interface DocumentInputSource {
    fun openInputStream(uriString: String): InputStream?
    fun readBytes(uriString: String): ByteArray

    fun readBytesBounded(uriString: String, maxBytes: Int = DEFAULT_MAX_BYTES): ByteArray {
        val stream = openInputStream(uriString)
            ?: error("Unable to open input stream for path/URI: $uriString")
        return stream.use { input -> readStreamBounded(input, maxBytes) }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 16 * 1024 * 1024 // 16 MB
    }
}

internal fun readStreamBounded(input: InputStream, maxBytes: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var totalRead = 0L
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        totalRead += read
        if (totalRead > maxBytes) {
            val maxMb = (maxBytes / (1024 * 1024)).coerceAtLeast(1)
            throw IllegalStateException(
                "Document is too large to open safely (exceeds $maxMb MB limit)."
            )
        }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

@Singleton
class SafDocumentInputSource @Inject constructor(
    @ApplicationContext private val context: Context
) : DocumentInputSource {

    override fun openInputStream(uriString: String): InputStream? {
        if (uriString.startsWith("/")) {
            val file = File(uriString)
            return if (file.exists() && file.canRead()) file.inputStream() else null
        }
        val uri = Uri.parse(uriString)
        return if (uri.scheme == "file") {
            uri.path?.let { File(it).inputStream() }
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    override fun readBytes(uriString: String): ByteArray {
        return openInputStream(uriString)?.use { it.readBytes() }
            ?: error("Unable to open input stream for path/URI: $uriString")
    }

    override fun readBytesBounded(uriString: String, maxBytes: Int): ByteArray {
        val fileToCheck = when {
            uriString.startsWith("/") -> File(uriString)
            uriString.startsWith("file://", ignoreCase = true) -> Uri.parse(uriString).path?.let { File(it) }
            else -> null
        }
        if (fileToCheck != null && fileToCheck.exists() && fileToCheck.length() > maxBytes) {
            val maxMb = (maxBytes / (1024 * 1024)).coerceAtLeast(1)
            throw IllegalStateException(
                "Document is too large to open safely (exceeds $maxMb MB limit)."
            )
        }
        return openInputStream(uriString)?.use { readStreamBounded(it, maxBytes) }
            ?: error("Unable to open input stream for path/URI: $uriString")
    }
}
