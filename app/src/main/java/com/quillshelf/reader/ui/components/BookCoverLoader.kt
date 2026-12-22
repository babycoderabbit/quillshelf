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
    private val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp", ".gif")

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
            val allEntries = zip.entries().asSequence().filter { !it.isDirectory }.toList()
            val opfCoverHref = resolveOpfCoverHref(
                containerBytes = allEntries.firstOrNull {
                    it.name.equals("META-INF/container.xml", ignoreCase = true)
                }?.let { zip.getInputStream(it).use { s -> s.readBytes() } },
                readEntry = { path ->
                    allEntries.firstOrNull { it.name.equals(path, ignoreCase = true) }
                        ?.let { zip.getInputStream(it).use { s -> s.readBytes() } }
                }
            )
            if (opfCoverHref != null) {
                val match = allEntries.firstOrNull {
                    it.name.equals(opfCoverHref, ignoreCase = true) ||
                        it.name.endsWith("/$opfCoverHref", ignoreCase = true)
                }
                if (match != null) {
                    return zip.getInputStream(match).use { it.readBytes() }
                }
            }

            val imageEntries = allEntries.filter { isImageEntry(it.name) }
            val best = imageEntries.firstOrNull {
                val lower = it.name.lowercase()
                lower.contains("cover") || lower.contains("titlepage")
            } ?: imageEntries.maxByOrNull { it.size } ?: return null
            return zip.getInputStream(best).use { it.readBytes() }
        }
    }

    private fun extractEpubCoverFromStream(context: Context, uri: Uri): ByteArray? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val imageMap = linkedMapOf<String, ByteArray>()
        var containerBytes: ByteArray? = null
        val opfCandidates = mutableMapOf<String, ByteArray>()

        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name
                    when {
                        name.equals("META-INF/container.xml", ignoreCase = true) -> {
                            containerBytes = zis.readBytes()
                        }
                        name.endsWith(".opf", ignoreCase = true) -> {
                            opfCandidates[name] = zis.readBytes()
                        }
                        isImageEntry(name) -> {
                            imageMap[name] = zis.readBytes()
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }

        val opfCoverHref = resolveOpfCoverHref(
            containerBytes = containerBytes,
            readEntry = { path ->
                opfCandidates.entries.firstOrNull { it.key.equals(path, ignoreCase = true) }?.value
                    ?: opfCandidates.values.firstOrNull()
            }
        )
        if (opfCoverHref != null) {
            val match = imageMap.entries.firstOrNull {
                it.key.equals(opfCoverHref, ignoreCase = true) ||
                    it.key.endsWith("/$opfCoverHref", ignoreCase = true)
            }
            if (match != null) return match.value
        }

        return imageMap.entries.firstOrNull {
            val lower = it.key.lowercase()
            lower.contains("cover") || lower.contains("titlepage")
        }?.value ?: imageMap.values.maxByOrNull { it.size }
    }

    private fun resolveOpfCoverHref(
        containerBytes: ByteArray?,
        readEntry: (String) -> ByteArray?
    ): String? {
        val containerXml = containerBytes?.decodeToString() ?: return null
        val opfPath = Regex("""full-path\s*=\s*["']([^"']+\.opf)["']""", RegexOption.IGNORE_CASE)
            .find(containerXml)?.groupValues?.getOrNull(1) ?: return null
        val opfXml = readEntry(opfPath)?.decodeToString() ?: return null
        val opfDir = opfPath.substringBeforeLast('/', "")

        // EPUB 3: <item ... properties="cover-image" href="..."/>
        val epub3Href = Regex(
            """<item\b[^>]*properties\s*=\s*["'][^"']*\bcover-image\b[^"']*["'][^>]*href\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(opfXml)?.groupValues?.getOrNull(1)
            ?: Regex(
                """<item\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*properties\s*=\s*["'][^"']*\bcover-image\b[^"']*["']""",
                RegexOption.IGNORE_CASE
            ).find(opfXml)?.groupValues?.getOrNull(1)

        // EPUB 2: <meta name="cover" content="cover-id"/> -> <item id="cover-id" href="..."/>
        val epub2Href = if (epub3Href == null) {
            val coverId = Regex(
                """<meta\b[^>]*name\s*=\s*["']cover["'][^>]*content\s*=\s*["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(opfXml)?.groupValues?.getOrNull(1)
                ?: Regex(
                    """<meta\b[^>]*content\s*=\s*["']([^"']+)["'][^>]*name\s*=\s*["']cover["']""",
                    RegexOption.IGNORE_CASE
                ).find(opfXml)?.groupValues?.getOrNull(1)
            if (coverId != null) {
                val escapedId = Regex.escape(coverId)
                Regex(
                    """<item\b[^>]*id\s*=\s*["']$escapedId["'][^>]*href\s*=\s*["']([^"']+)["']""",
                    RegexOption.IGNORE_CASE
                ).find(opfXml)?.groupValues?.getOrNull(1)
                    ?: Regex(
                        """<item\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*id\s*=\s*["']$escapedId["']""",
                        RegexOption.IGNORE_CASE
                    ).find(opfXml)?.groupValues?.getOrNull(1)
            } else null
        } else null

        val rawHref = (epub3Href ?: epub2Href)?.trim() ?: return null
        val cleanHref = rawHref.substringBefore('#').removePrefix("./")
        return if (opfDir.isNotEmpty() && !cleanHref.startsWith("$opfDir/")) {
            "$opfDir/$cleanHref"
        } else {
            cleanHref
        }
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
