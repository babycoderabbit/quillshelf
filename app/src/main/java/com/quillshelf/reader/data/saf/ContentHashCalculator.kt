package com.quillshelf.reader.data.saf

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object ContentHashCalculator {

    private const val BUFFER_SIZE = 32 * 1024

    fun computeSha256(file: File): String? {
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString(separator = "") { byte ->
                "%02x".format(byte)
            }
        }.getOrNull()
    }
}
