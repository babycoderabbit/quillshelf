package com.quillshelf.reader.data.engine

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

interface DocumentInputSource {
    fun openInputStream(uriString: String): InputStream?
    fun readBytes(uriString: String): ByteArray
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
}
