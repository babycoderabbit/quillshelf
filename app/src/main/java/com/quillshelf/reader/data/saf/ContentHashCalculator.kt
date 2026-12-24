package com.quillshelf.reader.data.saf

import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.MessageDigest

object ContentHashCalculator {

    private const val FULL_HASH_THRESHOLD_BYTES = 256L * 1024L
    private const val SAMPLE_CHUNK_BYTES = 64 * 1024
    private const val BUFFER_SIZE = 32 * 1024

    /**
     * Computes a deterministic 64-character lowercase SHA-256 hex fingerprint.
     * Files <= 256 KB are hashed in full; larger files hash length + first/middle/last 64 KB
     * chunks so scanning stays fast (<2 ms per book) even on large PDFs.
     */
    fun computeSha256(file: File): String? {
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val length = file.length()
            if (length <= FULL_HASH_THRESHOLD_BYTES) {
                val buffer = ByteArray(BUFFER_SIZE)
                FileInputStream(file).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                    }
                }
            } else {
                val sizeHeader = ByteBuffer.allocate(8).putLong(length).array()
                digest.update(sizeHeader)
                val chunk = ByteArray(SAMPLE_CHUNK_BYTES)
                RandomAccessFile(file, "r").use { raf ->
                    // First 64 KB
                    raf.seek(0L)
                    readAndUpdate(raf, digest, chunk)

                    // Middle 64 KB
                    val midOffset = ((length - SAMPLE_CHUNK_BYTES) / 2L).coerceAtLeast(0L)
                    raf.seek(midOffset)
                    readAndUpdate(raf, digest, chunk)

                    // Last 64 KB
                    val endOffset = (length - SAMPLE_CHUNK_BYTES).coerceAtLeast(0L)
                    raf.seek(endOffset)
                    readAndUpdate(raf, digest, chunk)
                }
            }
            digest.digest().joinToString(separator = "") { byte ->
                "%02x".format(byte)
            }
        }.getOrNull()
    }

    private fun readAndUpdate(
        raf: RandomAccessFile,
        digest: MessageDigest,
        buffer: ByteArray
    ) {
        var totalRead = 0
        while (totalRead < buffer.size) {
            val read = raf.read(buffer, totalRead, buffer.size - totalRead)
            if (read <= 0) break
            totalRead += read
        }
        if (totalRead > 0) {
            digest.update(buffer, 0, totalRead)
        }
    }
}
