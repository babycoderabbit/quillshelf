package com.quillshelf.reader.data.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Thread-safe PDF page bitmap renderer backed by Android's built-in PdfRenderer (API 21+)
 * and an in-memory LruCache so scanned/image-only PDFs and Original Pages mode render crisply.
 */
object PdfBitmapRenderer {

    private const val MAX_CACHE_KB = 24 * 1024 // 24 MB

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun renderPage(
        context: Context,
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (targetWidthPx <= 0 || pageIndex < 0) return@withContext null
        val safeWidth = targetWidthPx.coerceIn(320, 2048)
        val cacheKey = "$filePath#$pageIndex#$safeWidth"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        runCatching {
            openFileDescriptor(context, filePath)?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val aspect = if (page.width > 0) {
                            page.height.toFloat() / page.width.toFloat()
                        } else {
                            1.414f
                        }
                        val targetHeight = (safeWidth * aspect).toInt().coerceIn(1, 4096)
                        val bitmap = Bitmap.createBitmap(safeWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(cacheKey, bitmap)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    suspend fun getPageCount(
        context: Context,
        filePath: String
    ): Int = withContext(Dispatchers.IO) {
        runCatching {
            openFileDescriptor(context, filePath)?.use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            } ?: 0
        }.getOrDefault(0)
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
