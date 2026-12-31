package com.quillshelf.reader.data.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.artifex.mupdf.fitz.Document as FitzDocument
import com.artifex.mupdf.fitz.Image as FitzImage
import com.artifex.mupdf.fitz.Matrix
import com.artifex.mupdf.fitz.Point
import com.artifex.mupdf.fitz.Quad
import com.artifex.mupdf.fitz.Rect
import com.artifex.mupdf.fitz.StructuredText
import com.artifex.mupdf.fitz.StructuredTextWalker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

data class PdfPageLink(
    val leftFrac: Float,
    val topFrac: Float,
    val rightFrac: Float,
    val bottomFrac: Float,
    val targetPage: Int? = null,
    val externalUri: String? = null
)

data class PdfPageWord(
    val text: String,
    val leftFrac: Float,
    val topFrac: Float,
    val rightFrac: Float,
    val bottomFrac: Float
)

/**
 * Thread-safe PDF page bitmap renderer backed by Android's built-in PdfRenderer (API 21+)
 * and an in-memory LruCache so scanned/image-only PDFs and Original Pages mode render crisply.
 */
object PdfBitmapRenderer {

    private const val MAX_CACHE_KB = 24 * 1024 // 24 MB
    private const val MAX_BITMAP_BYTES = 16L * 1024L * 1024L // 16 MB per rendered page bitmap

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val linksCache = LruCache<String, List<PdfPageLink>>(128)
    private val wordsCache = LruCache<String, List<PdfPageWord>>(64)

    private val handleLock = Any()
    private var activeFilePath: String? = null
    private var cachedTempFile: File? = null
    private var cachedPfd: ParcelFileDescriptor? = null
    private var cachedRenderer: PdfRenderer? = null
    private var cachedFitzDoc: FitzDocument? = null
    private var cachedLocalPath: String? = null

    /**
     * Normalizes a `file://` URI or plain filesystem path to a real path string.
     * Returns null for `content://` URIs.
     */
    internal fun normalizePlainPath(rawPath: String): String? {
        return when {
            rawPath.startsWith("content://", ignoreCase = true) -> null
            rawPath.startsWith("file:", ignoreCase = true) -> Uri.parse(rawPath).path
            else -> rawPath
        }
    }

    /**
     * Returns a readable local [File] for [filePath], caching `content://` URIs in a single
     * active temp file under `context.cacheDir/pdf_cache` so large PDFs are never loaded into RAM.
     */
    internal fun getOrCacheLocalFile(context: Context, filePath: String): File? {
        synchronized(handleLock) {
            switchActiveFileIfNeededLocked(filePath)
            val existingLocal = cachedLocalPath?.let { File(it) }
            if (existingLocal != null && existingLocal.exists() && existingLocal.canRead() && existingLocal.length() > 0L) {
                return existingLocal
            }

            val plain = normalizePlainPath(filePath)
            val resolvedFile = if (plain != null) {
                val f = File(plain)
                if (f.exists() && f.canRead()) f else null
            } else {
                val cacheDir = File(context.cacheDir, "pdf_cache").apply { mkdirs() }
                val safeName = "active_${filePath.hashCode().toUInt().toString(16)}.pdf"
                val tempFile = File(cacheDir, safeName)
                cacheDir.listFiles { file ->
                    file.isFile && file.name.startsWith("active_") && file.name.endsWith(".pdf") && file.name != safeName
                }?.forEach { stale ->
                    runCatching { stale.delete() }
                }
                val copied = runCatching {
                    context.contentResolver.openInputStream(Uri.parse(filePath))?.use { input ->
                        tempFile.outputStream().use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    } != null && tempFile.exists() && tempFile.length() > 0L
                }.getOrDefault(false)
                if (copied) {
                    cachedTempFile = tempFile
                    tempFile
                } else {
                    runCatching { tempFile.delete() }
                    null
                }
            }

            cachedLocalPath = resolvedFile?.absolutePath
            return resolvedFile
        }
    }

    /**
     * Releases cached native PDF renderer, file descriptor, MuPDF document, and any temp cache file.
     * When [filePath] is provided, only releases handles if it matches the currently active file.
     */
    fun release(filePath: String? = null) {
        synchronized(handleLock) {
            if (filePath != null && activeFilePath != filePath) return
            runCatching { cachedRenderer?.close() }
            cachedRenderer = null
            runCatching { cachedPfd?.close() }
            cachedPfd = null
            runCatching { cachedFitzDoc?.destroy() }
            cachedFitzDoc = null
            cachedTempFile?.let { oldTemp ->
                runCatching { oldTemp.delete() }
            }
            cachedTempFile = null
            cachedLocalPath = null
            activeFilePath = null
        }
    }

    private fun switchActiveFileIfNeededLocked(filePath: String) {
        if (activeFilePath == filePath) return
        runCatching { cachedRenderer?.close() }
        cachedRenderer = null
        runCatching { cachedPfd?.close() }
        cachedPfd = null
        runCatching { cachedFitzDoc?.destroy() }
        cachedFitzDoc = null
        cachedTempFile?.let { oldTemp ->
            runCatching { oldTemp.delete() }
        }
        cachedTempFile = null
        cachedLocalPath = null
        activeFilePath = filePath
    }

    private fun getOrOpenRendererLocked(context: Context, filePath: String): PdfRenderer? {
        switchActiveFileIfNeededLocked(filePath)
        cachedRenderer?.let { return it }
        val localFile = getOrCacheLocalFile(context, filePath) ?: return null
        return runCatching {
            val pfd = ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(pfd)
            } catch (t: Throwable) {
                runCatching { pfd.close() }
                throw t
            }
            cachedPfd = pfd
            cachedRenderer = renderer
            renderer
        }.getOrElse {
            runCatching { cachedRenderer?.close() }
            runCatching { cachedPfd?.close() }
            cachedRenderer = null
            cachedPfd = null
            null
        }
    }

    private fun getOrOpenFitzDocLocked(context: Context, filePath: String): FitzDocument? {
        switchActiveFileIfNeededLocked(filePath)
        cachedFitzDoc?.let { return it }
        val localFile = getOrCacheLocalFile(context, filePath) ?: return null
        return runCatching {
            val doc = FitzDocument.openDocument(localFile.absolutePath)
            cachedFitzDoc = doc
            doc
        }.getOrNull()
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

        synchronized(handleLock) {
            runCatching {
                val renderer = getOrOpenRendererLocked(context, filePath) ?: return@synchronized null
                if (pageIndex !in 0 until renderer.pageCount) return@synchronized null
                renderer.openPage(pageIndex).use { page ->
                    val aspect = if (page.width > 0) {
                        page.height.toFloat() / page.width.toFloat()
                    } else {
                        1.414f
                    }
                    var renderWidth = safeWidth
                    var renderHeight = (renderWidth * aspect).toInt().coerceIn(1, 4096)
                    val estimatedBytes = renderWidth.toLong() * renderHeight.toLong() * 4L
                    if (estimatedBytes > MAX_BITMAP_BYTES) {
                        val scale = sqrt(MAX_BITMAP_BYTES.toDouble() / estimatedBytes.toDouble())
                        renderWidth = (renderWidth * scale).toInt().coerceIn(1, safeWidth)
                        renderHeight = (renderHeight * scale).toInt().coerceIn(1, 4096)
                    }
                    val bitmap = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmapCache.put(cacheKey, bitmap)
                    bitmap
                }
            }.getOrNull()
        }
    }

    suspend fun getPageCount(
        context: Context,
        filePath: String
    ): Int = withContext(Dispatchers.IO) {
        synchronized(handleLock) {
            runCatching {
                getOrOpenRendererLocked(context, filePath)?.pageCount ?: 0
            }.getOrDefault(0)
        }
    }

    suspend fun getPageLinks(
        context: Context,
        filePath: String,
        pageIndex: Int
    ): List<PdfPageLink> = withContext(Dispatchers.IO) {
        if (pageIndex < 0) return@withContext emptyList()
        val cacheKey = "$filePath#links#$pageIndex"
        linksCache.get(cacheKey)?.let { return@withContext it }

        val extracted = synchronized(handleLock) {
            runCatching {
                val pdfDoc = getOrOpenFitzDocLocked(context, filePath) ?: return@runCatching emptyList()
                if (pageIndex >= pdfDoc.countPages()) return@runCatching emptyList()
                val page = pdfDoc.loadPage(pageIndex)
                try {
                    val pageBounds = page.bounds
                    val pageWidth = (pageBounds.x1 - pageBounds.x0).coerceAtLeast(1f)
                    val pageHeight = (pageBounds.y1 - pageBounds.y0).coerceAtLeast(1f)
                    val rawLinks = page.links ?: return@runCatching emptyList()
                    rawLinks.mapNotNull { link ->
                        val rect = link.bounds ?: return@mapNotNull null
                        val leftFrac = ((rect.x0 - pageBounds.x0) / pageWidth).coerceIn(0f, 1f)
                        val topFrac = ((rect.y0 - pageBounds.y0) / pageHeight).coerceIn(0f, 1f)
                        val rightFrac = ((rect.x1 - pageBounds.x0) / pageWidth).coerceIn(0f, 1f)
                        val bottomFrac = ((rect.y1 - pageBounds.y0) / pageHeight).coerceIn(0f, 1f)
                        val uri = link.uri?.trim().orEmpty()
                        val isWebOrMail = uri.startsWith("http://", ignoreCase = true) ||
                            uri.startsWith("https://", ignoreCase = true) ||
                            uri.startsWith("mailto:", ignoreCase = true)
                        if (isWebOrMail) {
                            PdfPageLink(
                                leftFrac = leftFrac,
                                topFrac = topFrac,
                                rightFrac = rightFrac,
                                bottomFrac = bottomFrac,
                                externalUri = uri
                            )
                        } else {
                            val targetPage = runCatching {
                                val loc = pdfDoc.resolveLink(link)
                                pdfDoc.pageNumberFromLocation(loc)
                            }.getOrDefault(-1)
                            if (targetPage >= 0) {
                                PdfPageLink(
                                    leftFrac = leftFrac,
                                    topFrac = topFrac,
                                    rightFrac = rightFrac,
                                    bottomFrac = bottomFrac,
                                    targetPage = targetPage
                                )
                            } else {
                                null
                            }
                        }
                    }
                } finally {
                    page.destroy()
                }
            }.getOrDefault(emptyList())
        }

        linksCache.put(cacheKey, extracted)
        extracted
    }

    suspend fun renderCroppedImage(
        context: Context,
        filePath: String,
        pageIndex: Int,
        cropRect: List<Float>,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (cropRect.size < 4 || targetWidthPx <= 0 || pageIndex < 0) return@withContext null
        val safeWidth = targetWidthPx.coerceIn(480, 1800)
        val rectKey = cropRect.joinToString(",") { "%.3f".format(it) }
        val cacheKey = "$filePath#crop#$pageIndex#$safeWidth#$rectKey"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        val pageBitmap = renderPage(context, filePath, pageIndex, safeWidth) ?: return@withContext null
        val left = (cropRect[0] * pageBitmap.width).toInt().coerceIn(0, (pageBitmap.width - 1).coerceAtLeast(0))
        val top = (cropRect[1] * pageBitmap.height).toInt().coerceIn(0, (pageBitmap.height - 1).coerceAtLeast(0))
        val right = (cropRect[2] * pageBitmap.width).toInt().coerceIn(left + 1, pageBitmap.width)
        val bottom = (cropRect[3] * pageBitmap.height).toInt().coerceIn(top + 1, pageBitmap.height)
        val cropW = (right - left).coerceAtLeast(1)
        val cropH = (bottom - top).coerceAtLeast(1)
        runCatching {
            val cropped = Bitmap.createBitmap(pageBitmap, left, top, cropW, cropH)
            bitmapCache.put(cacheKey, cropped)
            cropped
        }.getOrNull()
    }

    suspend fun getPageWords(
        context: Context,
        filePath: String,
        pageIndex: Int
    ): List<PdfPageWord> = withContext(Dispatchers.IO) {
        if (pageIndex < 0) return@withContext emptyList()
        val cacheKey = "$filePath#words#$pageIndex"
        wordsCache.get(cacheKey)?.let { return@withContext it }

        val extracted = synchronized(handleLock) {
            runCatching {
                val pdfDoc = getOrOpenFitzDocLocked(context, filePath) ?: return@runCatching emptyList()
                if (pageIndex >= pdfDoc.countPages()) return@runCatching emptyList()
                val page = pdfDoc.loadPage(pageIndex)
                try {
                    val stext = page.toStructuredText()
                    try {
                        val pageBounds = page.bounds
                        val pageWidth = (pageBounds.x1 - pageBounds.x0).coerceAtLeast(1f)
                        val pageHeight = (pageBounds.y1 - pageBounds.y0).coerceAtLeast(1f)
                        val words = mutableListOf<PdfPageWord>()
                        stext.walk(object : StructuredTextWalker {
                            private val wordBuilder = StringBuilder()
                            private var minX = Float.MAX_VALUE
                            private var minY = Float.MAX_VALUE
                            private var maxX = -Float.MAX_VALUE
                            private var maxY = -Float.MAX_VALUE

                            private fun flushWord() {
                                if (wordBuilder.isNotEmpty() && minX < maxX && minY < maxY) {
                                    words.add(
                                        PdfPageWord(
                                            text = wordBuilder.toString(),
                                            leftFrac = ((minX - pageBounds.x0) / pageWidth).coerceIn(0f, 1f),
                                            topFrac = ((minY - pageBounds.y0) / pageHeight).coerceIn(0f, 1f),
                                            rightFrac = ((maxX - pageBounds.x0) / pageWidth).coerceIn(0f, 1f),
                                            bottomFrac = ((maxY - pageBounds.y0) / pageHeight).coerceIn(0f, 1f)
                                        )
                                    )
                                }
                                wordBuilder.clear()
                                minX = Float.MAX_VALUE
                                minY = Float.MAX_VALUE
                                maxX = -Float.MAX_VALUE
                                maxY = -Float.MAX_VALUE
                            }

                            override fun onImageBlock(bbox: Rect?, transform: Matrix?, image: FitzImage?) = Unit
                            override fun beginTextBlock(bbox: Rect?, flags: Int) = Unit
                            override fun endTextBlock() = flushWord()
                            override fun beginLine(bbox: Rect?, wmode: Int, dir: Point?) = Unit
                            override fun endLine() = flushWord()
                            override fun beginStruct(standard: String?, raw: String?, index: Int) = Unit
                            override fun endStruct() = Unit
                            override fun onVector(bbox: Rect?, info: StructuredTextWalker.VectorInfo?, argb: Int) = Unit

                            override fun onChar(
                                c: Int,
                                origin: Point?,
                                font: com.artifex.mupdf.fitz.Font?,
                                size: Float,
                                quad: Quad?,
                                argb: Int,
                                flags: Int,
                                bidi: Int
                            ) {
                                if (Character.isWhitespace(c)) {
                                    flushWord()
                                    return
                                }
                                if (quad != null) {
                                    val qMinX = minOf(quad.ul_x, quad.ur_x, quad.ll_x, quad.lr_x)
                                    val qMaxX = maxOf(quad.ul_x, quad.ur_x, quad.ll_x, quad.lr_x)
                                    val qMinY = minOf(quad.ul_y, quad.ur_y, quad.ll_y, quad.lr_y)
                                    val qMaxY = maxOf(quad.ul_y, quad.ur_y, quad.ll_y, quad.lr_y)
                                    if (qMinX < minX) minX = qMinX
                                    if (qMinY < minY) minY = qMinY
                                    if (qMaxX > maxX) maxX = qMaxX
                                    if (qMaxY > maxY) maxY = qMaxY
                                }
                                wordBuilder.appendCodePoint(c)
                            }
                        })
                        words
                    } finally {
                        stext.destroy()
                    }
                } finally {
                    page.destroy()
                }
            }.getOrDefault(emptyList())
        }

        wordsCache.put(cacheKey, extracted)
        extracted
    }
}
