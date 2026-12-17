package com.quillshelf.reader.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * Loads, generates, and caches real book cover thumbnails (PDF page 0 via PdfRenderer and
 * EPUB cover images via zip inspection) in both an in-memory LruCache and disk cache.
 */
object BookCoverLoader {

    private const val MAX_CACHE_KB = 16 * 1024 // 16 MB
    private val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp")

    private val memoryCache = object : LruCache<Long, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: Long, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun loadCover(context: Context, book: Book): Bitmap? = withContext(Dispatchers.IO) {
        memoryCache.get(book.id)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        val coversDir = File(context.cacheDir, "covers").apply { mkdirs() }
        val cacheFile = File(coversDir, "cover_${book.id}_${book.fileSizeBytes}.jpg")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val decoded = BitmapFactory.decodeFile(cacheFile.absolutePath)
            if (decoded != null) {
                memoryCache.put(book.id, decoded)
                return@withContext decoded
            }
        }

        val generated = when (book.format) {
            BookFormat.PDF -> renderPdfCover(context, book.filePath)
            BookFormat.EPUB -> extractEpubCover(context, book.filePath)
            else -> null
        }

        if (generated != null) {
            runCatching {
                FileOutputStream(cacheFile).use { out ->
                    generated.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
            }
            memoryCache.put(book.id, generated)
        }
        generated
    }

    private fun renderPdfCover(context: Context, filePath: String): Bitmap? {
        return runCatching {
            openFileDescriptor(context, filePath)?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val targetWidth = 360
                        val aspect = if (page.width > 0) {
                            page.height.toFloat() / page.width.toFloat()
                        } else {
                            1.414f
                        }
                        val targetHeight = (targetWidth * aspect).toInt().coerceIn(1, 720)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    private fun extractEpubCover(context: Context, filePath: String): Bitmap? {
        return runCatching {
            val bytes = if (filePath.startsWith("content://")) {
                extractEpubCoverFromStream(context, Uri.parse(filePath))
            } else {
                extractEpubCoverFromFile(File(filePath))
            }
            bytes?.let { decodeSampledBitmap(it, maxDim = 420) }
        }.getOrNull()
    }

    private fun extractEpubCoverFromFile(file: File): ByteArray? {
        if (!file.exists() || !file.canRead()) return null
        ZipFile(file).use { zip ->
            val entries = zip.entries().asSequence()
                .filter { !it.isDirectory && isImageEntry(it.name) }
                .toList()
            val best = entries.firstOrNull { it.name.lowercase().contains("cover") }
                ?: entries.maxByOrNull { it.size }
                ?: return null
            return zip.getInputStream(best).use { it.readBytes() }
        }
    }

    private fun extractEpubCoverFromStream(context: Context, uri: Uri): ByteArray? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        var fallbackBytes: ByteArray? = null
        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && isImageEntry(entry.name)) {
                    val data = zis.readBytes()
                    if (entry.name.lowercase().contains("cover")) {
                        return data
                    }
                    if (fallbackBytes == null || data.size > fallbackBytes.size) {
                        fallbackBytes = data
                    }
                }
                entry = zis.nextEntry
            }
        }
        return fallbackBytes
    }

    private fun isImageEntry(name: String): Boolean {
        val lower = name.lowercase()
        return IMAGE_EXTENSIONS.any { lower.endsWith(it) }
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun openFileDescriptor(context: Context, filePath: String): ParcelFileDescriptor? {
        return if (filePath.startsWith("content://")) {
            context.contentResolver.openFileDescriptor(Uri.parse(filePath), "r")
        } else {
            val file = File(filePath)
            if (file.exists() && file.canRead()) {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                null
            }
        }
    }
}

@Composable
fun rememberBookCoverBitmap(book: Book): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = book.id,
        key2 = book.filePath,
        key3 = book.fileSizeBytes
    ) {
        if (book.format == BookFormat.PDF || book.format == BookFormat.EPUB) {
            value = BookCoverLoader.loadCover(context, book)?.asImageBitmap()
        }
    }
    return bitmap
}
