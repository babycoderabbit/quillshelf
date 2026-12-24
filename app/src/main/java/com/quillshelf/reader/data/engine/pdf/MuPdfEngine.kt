package com.quillshelf.reader.data.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import com.artifex.mupdf.fitz.Document as FitzDocument
import com.artifex.mupdf.fitz.Font
import com.artifex.mupdf.fitz.Image
import com.artifex.mupdf.fitz.Matrix
import com.artifex.mupdf.fitz.Outline
import com.artifex.mupdf.fitz.Point
import com.artifex.mupdf.fitz.Quad
import com.artifex.mupdf.fitz.Rect
import com.artifex.mupdf.fitz.StructuredText
import com.artifex.mupdf.fitz.StructuredTextWalker
import com.artifex.mupdf.fitz.android.AndroidDrawDevice
import com.quillshelf.reader.data.engine.DocumentEngine
import com.quillshelf.reader.data.engine.DocumentInputSource
import com.quillshelf.reader.data.engine.common.ChapterDetectionHeuristic
import com.quillshelf.reader.data.engine.common.ReflowBlockResult
import com.quillshelf.reader.data.engine.common.ReflowEngine
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.ceil

internal data class PdfBlockBounds(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float
)

internal data class ExtractedPdfBlock(
    val bbox: PdfBlockBounds,
    val runs: List<StyledTextRun>,
    val isImageOrVector: Boolean = false
)

internal data class ExtractedPdfPage(
    val pageIndex: Int,
    val pageY0: Float,
    val pageHeight: Float,
    val blocks: List<ExtractedPdfBlock>
)

private val STANDALONE_PAGE_NUMBER_REGEX = Regex(
    """^\s*[-–—|•·()\[\]]*\s*(?:page\s*)?\d{1,5}(?:\s*(?:/|of)\s*\d{1,5})?\s*[-–—|•·()\[\]]*\s*$""",
    RegexOption.IGNORE_CASE
)

private val STANDALONE_ROMAN_REGEX = Regex(
    """^\s*[-–—|•·()\[\]]*\s*[ivxlcdm]{1,6}\s*[-–—|•·()\[\]]*\s*$""",
    RegexOption.IGNORE_CASE
)

internal fun filterPageNumbersAndRunningHeaders(
    pages: List<ExtractedPdfPage>
): List<ExtractedPdfPage> {
    if (pages.isEmpty()) return pages

    fun isInMarginBand(block: ExtractedPdfBlock, page: ExtractedPdfPage): Boolean {
        val h = page.pageHeight.coerceAtLeast(1f)
        val topLimit = page.pageY0 + h * 0.10f
        val bottomLimit = page.pageY0 + h * 0.89f
        return block.bbox.y1 <= topLimit || block.bbox.y0 >= bottomLimit
    }

    fun blockPlainText(block: ExtractedPdfBlock): String {
        return block.runs.joinToString("") { if (it.isParagraphBreak) " " else it.text }.trim()
    }

    fun normalizeMarginText(text: String): String {
        return text.replace(Regex("""\d+"""), "#")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .lowercase()
    }

    val repeatingNormalized = mutableSetOf<String>()
    if (pages.size >= 3) {
        val threshold = minOf(3, ceil(pages.size * 0.4f).toInt()).coerceAtLeast(2)
        val countsByKey = mutableMapOf<String, MutableSet<Int>>()
        for (page in pages) {
            for (block in page.blocks) {
                if (block.isImageOrVector) continue
                if (!isInMarginBand(block, page)) continue
                val text = blockPlainText(block)
                if (text.isEmpty() || text.length > 120) continue
                val key = normalizeMarginText(text)
                if (key.isEmpty()) continue
                countsByKey.getOrPut(key) { mutableSetOf() }.add(page.pageIndex)
            }
        }
        for ((key, pageSet) in countsByKey) {
            if (pageSet.size >= threshold || pageSet.size.toFloat() / pages.size.toFloat() >= 0.4f) {
                repeatingNormalized.add(key)
            }
        }
    }

    return pages.map { page ->
        val kept = page.blocks.filter { block ->
            if (block.isImageOrVector) return@filter true
            if (!isInMarginBand(block, page)) return@filter true
            val text = blockPlainText(block)
            if (text.isEmpty()) return@filter true
            if (STANDALONE_PAGE_NUMBER_REGEX.matches(text)) return@filter false
            if (STANDALONE_ROMAN_REGEX.matches(text)) return@filter false
            if (pages.size >= 3 && text.length <= 120) {
                val key = normalizeMarginText(text)
                if (key in repeatingNormalized) return@filter false
            }
            true
        }
        page.copy(blocks = kept)
    }
}

@Singleton
class MuPdfEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.PDF)

    private fun openFitzDocument(uriString: String): Pair<FitzDocument, File?> {
        val localFile = PdfBitmapRenderer.getOrCacheLocalFile(context, uriString)
        if (localFile != null && localFile.exists() && localFile.canRead()) {
            return FitzDocument.openDocument(localFile.absolutePath) to null
        }
        val plain = PdfBitmapRenderer.normalizePlainPath(uriString)
        if (plain != null) {
            val f = File(plain)
            if (f.exists() && f.canRead()) {
                return FitzDocument.openDocument(f.absolutePath) to null
            }
        }
        val cacheDir = File(context.cacheDir, "pdf_cache").apply { mkdirs() }
        val tempFile = File.createTempFile("mupdf_", ".pdf", cacheDir)
        try {
            val stream = inputSource.openInputStream(uriString)
                ?: error("Unable to open PDF input stream: $uriString")
            stream.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            return FitzDocument.openDocument(tempFile.absolutePath) to tempFile
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        }
    }

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        val (pdfDoc, tempFile) = openFitzDocument(book.filePath)
        try {
            val metaTitle = pdfDoc.getMetaData(FitzDocument.META_INFO_TITLE)?.trim().orEmpty()
            val metaAuthor = pdfDoc.getMetaData(FitzDocument.META_INFO_AUTHOR)?.trim()?.ifEmpty { null }
            val resolvedTitle = metaTitle.ifEmpty { book.title }
            val resolvedAuthor = metaAuthor ?: book.author

            val pageCount = pdfDoc.countPages()
            val extractedPages = mutableListOf<ExtractedPdfPage>()

            for (pageIndex in 0 until pageCount) {
                if (pageIndex % 25 == 0) {
                    currentCoroutineContext().ensureActive()
                }
                val page = pdfDoc.loadPage(pageIndex)
                val pageBounds = page.bounds
                val stext = page.toStructuredText()
                try {
                    val pageBlocks = extractBlocksFromStructuredText(stext, pageIndex, pageBounds)
                    extractedPages.add(
                        ExtractedPdfPage(
                            pageIndex = pageIndex,
                            pageY0 = pageBounds.y0,
                            pageHeight = (pageBounds.y1 - pageBounds.y0).coerceAtLeast(1f),
                            blocks = pageBlocks
                        )
                    )
                } finally {
                    stext.destroy()
                    page.destroy()
                }
            }

            val filteredPages = filterPageNumbersAndRunningHeaders(extractedPages)
            val runs = filteredPages.flatMap { page ->
                page.blocks.flatMap { it.runs }
            }

            // Ensure every block keeps its non-null pdfPageIndex
            val reflowedBlocks = ReflowEngine.mergeBrokenPdfParagraphs(ReflowEngine.reflow(runs)).map { result ->
                if (result.block.pdfPageIndex != null) {
                    result
                } else {
                    result.copy(block = result.block.copy(pdfPageIndex = result.pageIndex))
                }
            }
            val bodyFontSize = ReflowEngine.computeBodyFontSize(runs)

            val outline = runCatching { pdfDoc.loadOutline() }.getOrNull()
            val (chapters, hasStructure) = runCatching {
                val detected = if (!outline.isNullOrEmpty()) {
                    buildChaptersFromOutline(
                        pdfDoc = pdfDoc,
                        outline = outline,
                        reflowedBlocks = reflowedBlocks,
                        fallbackTitle = resolvedTitle
                    )
                } else {
                    ChapterDetectionHeuristic.detectChapters(
                        blocks = reflowedBlocks,
                        bodyFontSize = bodyFontSize,
                        fallbackTitle = resolvedTitle
                    )
                }
                detected to true
            }.getOrElse {
                val flatEnd = reflowedBlocks.lastOrNull()?.let {
                    it.block.startOffset + it.block.text.length
                } ?: 0L
                listOf(
                    DocumentChapter(
                        title = resolvedTitle,
                        orderIndex = 0,
                        startOffset = 0L,
                        endOffset = flatEnd,
                        blocks = reflowedBlocks.map { it.block }
                    )
                ) to false
            }

            val totalChars = reflowedBlocks.lastOrNull()?.let {
                it.block.startOffset + it.block.text.length
            } ?: 0L

            Document(
                bookId = book.id,
                title = resolvedTitle,
                author = resolvedAuthor,
                format = BookFormat.PDF,
                chapters = chapters,
                totalCharacterCount = totalChars,
                hasChapterStructure = hasStructure,
                pdfPageCount = pageCount
            )
        } finally {
            pdfDoc.destroy()
            tempFile?.let { runCatching { it.delete() } }
        }
    }

    suspend fun renderPageBitmap(
        uriString: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(ioDispatcher) {
        if (targetWidthPx <= 0) return@withContext null
        val (pdfDoc, tempFile) = openFitzDocument(uriString)
        try {
            val pageCount = pdfDoc.countPages()
            if (pageIndex !in 0 until pageCount) return@withContext null
            val page = pdfDoc.loadPage(pageIndex)
            try {
                AndroidDrawDevice.drawPageFitWidth(page, targetWidthPx)
            } finally {
                page.destroy()
            }
        } finally {
            pdfDoc.destroy()
            tempFile?.let { runCatching { it.delete() } }
        }
    }

    private fun extractBlocksFromStructuredText(
        stext: StructuredText,
        pageIndex: Int,
        pageBounds: Rect
    ): List<ExtractedPdfBlock> {
        val pageWidth = (pageBounds.x1 - pageBounds.x0).coerceAtLeast(1f)
        val pageHeight = (pageBounds.y1 - pageBounds.y0).coerceAtLeast(1f)
        val blocks = mutableListOf<ExtractedPdfBlock>()
        val imageRects = mutableListOf<Rect>()
        val vectorClusters = mutableListOf<Pair<Int, FloatArray>>()

        stext.walk(object : StructuredTextWalker {
            private val currentBlockRuns = mutableListOf<StyledTextRun>()
            private var currentBlockBounds = PdfBlockBounds(pageBounds.x0, pageBounds.y0, pageBounds.x1, pageBounds.y1)
            private val runBuilder = StringBuilder()
            private var currentFontSize = 0f
            private var currentBold = false
            private var currentItalic = false
            private var lineHadContent = false

            private fun flushRun() {
                if (runBuilder.isNotEmpty()) {
                    currentBlockRuns.add(
                        StyledTextRun(
                            text = runBuilder.toString(),
                            fontSize = currentFontSize,
                            isBold = currentBold,
                            isItalic = currentItalic,
                            pageIndex = pageIndex
                        )
                    )
                    runBuilder.clear()
                }
            }

            override fun onImageBlock(bbox: Rect?, transform: Matrix?, image: Image?) {
                if (bbox == null) return
                val w = bbox.x1 - bbox.x0
                val h = bbox.y1 - bbox.y0
                if (w < 36f || h < 36f) return
                val leftFrac = ((bbox.x0 - pageBounds.x0) / pageWidth).coerceIn(0f, 1f)
                val topFrac = ((bbox.y0 - pageBounds.y0) / pageHeight).coerceIn(0f, 1f)
                val rightFrac = ((bbox.x1 - pageBounds.x0) / pageWidth).coerceIn(0f, 1f)
                val bottomFrac = ((bbox.y1 - pageBounds.y0) / pageHeight).coerceIn(0f, 1f)
                if (rightFrac - leftFrac < 0.04f || bottomFrac - topFrac < 0.03f) return
                imageRects.add(bbox)

                flushRun()
                val imgRuns = listOf(
                    StyledTextRun(
                        text = "[Image]",
                        pageIndex = pageIndex,
                        imagePageIndex = pageIndex,
                        imageCropRect = listOf(leftFrac, topFrac, rightFrac, bottomFrac)
                    ),
                    StyledTextRun(
                        text = "",
                        pageIndex = pageIndex,
                        isParagraphBreak = true
                    )
                )
                blocks.add(
                    ExtractedPdfBlock(
                        bbox = PdfBlockBounds(bbox.x0, bbox.y0, bbox.x1, bbox.y1),
                        runs = imgRuns,
                        isImageOrVector = true
                    )
                )
            }

            override fun beginTextBlock(bbox: Rect?, flags: Int) {
                currentBlockRuns.clear()
                runBuilder.clear()
                lineHadContent = false
                currentBlockBounds = if (bbox != null) {
                    PdfBlockBounds(bbox.x0, bbox.y0, bbox.x1, bbox.y1)
                } else {
                    PdfBlockBounds(pageBounds.x0, pageBounds.y0, pageBounds.x1, pageBounds.y1)
                }
            }

            override fun endTextBlock() {
                flushRun()
                if (lineHadContent && currentBlockRuns.isNotEmpty()) {
                    currentBlockRuns.add(
                        StyledTextRun(
                            text = "",
                            pageIndex = pageIndex,
                            isParagraphBreak = true
                        )
                    )
                    blocks.add(
                        ExtractedPdfBlock(
                            bbox = currentBlockBounds,
                            runs = currentBlockRuns.toList(),
                            isImageOrVector = false
                        )
                    )
                }
                currentBlockRuns.clear()
            }

            override fun beginLine(bbox: Rect?, wmode: Int, dir: Point?) {
                if (lineHadContent && runBuilder.isNotEmpty() && !runBuilder.endsWith(" ") && !runBuilder.endsWith("-")) {
                    runBuilder.append(' ')
                }
            }

            override fun endLine() {
                flushRun()
                if (lineHadContent && currentBlockRuns.lastOrNull()?.isParagraphBreak == false) {
                    val lastText = currentBlockRuns.last().text
                    if (lastText.endsWith("-")) {
                        currentBlockRuns.add(
                            StyledTextRun(
                                text = "",
                                pageIndex = pageIndex,
                                isSoftLineBreak = true
                            )
                        )
                    } else if (!lastText.endsWith(" ")) {
                        currentBlockRuns.add(
                            StyledTextRun(
                                text = " ",
                                fontSize = currentFontSize,
                                isBold = currentBold,
                                isItalic = currentItalic,
                                pageIndex = pageIndex
                            )
                        )
                    }
                }
            }

            override fun onChar(
                c: Int,
                origin: Point?,
                font: Font?,
                size: Float,
                quad: Quad?,
                argb: Int,
                flags: Int,
                bidi: Int
            ) {
                val bold = (font?.isBold() == true) ||
                    ((flags and StructuredText.CHAR_FLAGS_BOLD) != 0)
                val italic = font?.isItalic() == true
                val effectiveSize = if (size > 0f) size else 12f

                if (runBuilder.isNotEmpty() &&
                    (bold != currentBold || italic != currentItalic || abs(effectiveSize - currentFontSize) > 0.5f)
                ) {
                    flushRun()
                }

                currentBold = bold
                currentItalic = italic
                currentFontSize = effectiveSize
                runBuilder.appendCodePoint(c)
                lineHadContent = true
            }

            override fun beginStruct(standard: String?, raw: String?, index: Int) = Unit

            override fun endStruct() = Unit

            override fun onVector(bbox: Rect?, info: StructuredTextWalker.VectorInfo?, argb: Int) {
                if (bbox == null) return
                val w = bbox.x1 - bbox.x0
                val h = bbox.y1 - bbox.y0
                if (w < 4f && h < 4f) return
                if (w > pageWidth * 0.92f && h > pageHeight * 0.92f) return

                val pad = 20f
                val startCheck = (vectorClusters.size - 8).coerceAtLeast(0)
                for (i in vectorClusters.lastIndex downTo startCheck) {
                    val box = vectorClusters[i].second
                    if (bbox.x0 <= box[2] + pad && bbox.x1 >= box[0] - pad &&
                        bbox.y0 <= box[3] + pad && bbox.y1 >= box[1] - pad
                    ) {
                        box[0] = minOf(box[0], bbox.x0)
                        box[1] = minOf(box[1], bbox.y0)
                        box[2] = maxOf(box[2], bbox.x1)
                        box[3] = maxOf(box[3], bbox.y1)
                        return
                    }
                }
                if (vectorClusters.size < 40) {
                    vectorClusters.add(
                        blocks.size to floatArrayOf(bbox.x0, bbox.y0, bbox.x1, bbox.y1)
                    )
                }
            }
        })

        // Emit clustered vector illustrations in reading order
        val validVectors = vectorClusters.filter { (_, box) ->
            val vw = box[2] - box[0]
            val vh = box[3] - box[1]
            if (vw < 50f || vh < 42f) return@filter false
            if (vw > pageWidth * 0.94f && vh > pageHeight * 0.90f) return@filter false
            val area = vw * vh
            val overlapsImage = imageRects.any { img ->
                val ix0 = maxOf(box[0], img.x0)
                val iy0 = maxOf(box[1], img.y0)
                val ix1 = minOf(box[2], img.x1)
                val iy1 = minOf(box[3], img.y1)
                ix1 > ix0 && iy1 > iy0 && ((ix1 - ix0) * (iy1 - iy0)) > area * 0.4f
            }
            !overlapsImage
        }
        for ((insertIdx, box) in validVectors.asReversed()) {
            val safeIdx = insertIdx.coerceIn(0, blocks.size)
            val leftFrac = ((box[0] - pageBounds.x0 - 4f) / pageWidth).coerceIn(0f, 1f)
            val topFrac = ((box[1] - pageBounds.y0 - 4f) / pageHeight).coerceIn(0f, 1f)
            val rightFrac = ((box[2] - pageBounds.x0 + 4f) / pageWidth).coerceIn(0f, 1f)
            val bottomFrac = ((box[3] - pageBounds.y0 + 4f) / pageHeight).coerceIn(0f, 1f)
            blocks.add(
                safeIdx,
                ExtractedPdfBlock(
                    bbox = PdfBlockBounds(box[0], box[1], box[2], box[3]),
                    runs = listOf(
                        StyledTextRun(
                            text = "[Image]",
                            pageIndex = pageIndex,
                            imagePageIndex = pageIndex,
                            imageCropRect = listOf(leftFrac, topFrac, rightFrac, bottomFrac)
                        ),
                        StyledTextRun(
                            text = "",
                            pageIndex = pageIndex,
                            isParagraphBreak = true
                        )
                    ),
                    isImageOrVector = true
                )
            )
        }
        return blocks
    }

    private fun buildChaptersFromOutline(
        pdfDoc: FitzDocument,
        outline: Array<Outline>,
        reflowedBlocks: List<ReflowBlockResult>,
        fallbackTitle: String
    ): List<DocumentChapter> {
        if (reflowedBlocks.isEmpty()) {
            return listOf(
                DocumentChapter(
                    title = fallbackTitle,
                    orderIndex = 0,
                    startOffset = 0L,
                    endOffset = 0L,
                    blocks = emptyList()
                )
            )
        }

        data class OutlineEntry(val title: String, val pageIndex: Int)

        val entries = mutableListOf<OutlineEntry>()
        fun flatten(items: Array<Outline>?) {
            if (items == null) return
            for (item in items) {
                val title = item.title?.trim().orEmpty()
                if (title.isNotEmpty()) {
                    val pageIdx = runCatching {
                        val loc = pdfDoc.resolveLink(item)
                        pdfDoc.pageNumberFromLocation(loc)
                    }.getOrDefault(-1)
                    if (pageIdx >= 0) {
                        entries.add(OutlineEntry(title = title, pageIndex = pageIdx))
                    }
                }
                flatten(item.down)
            }
        }
        flatten(outline)

        if (entries.isEmpty()) {
            return listOf(
                DocumentChapter(
                    title = fallbackTitle,
                    orderIndex = 0,
                    startOffset = reflowedBlocks.first().block.startOffset,
                    endOffset = reflowedBlocks.last().block.startOffset + reflowedBlocks.last().block.text.length,
                    blocks = reflowedBlocks.map { it.block }
                )
            )
        }

        // Map each outline entry to the first block index on or after its target page
        val chapterStarts = entries
            .sortedBy { it.pageIndex }
            .mapNotNull { entry ->
                val blockIdx = reflowedBlocks.indexOfFirst { it.pageIndex >= entry.pageIndex }
                if (blockIdx >= 0) blockIdx to entry.title else null
            }
            .distinctBy { it.first }

        if (chapterStarts.isEmpty()) {
            return listOf(
                DocumentChapter(
                    title = fallbackTitle,
                    orderIndex = 0,
                    startOffset = reflowedBlocks.first().block.startOffset,
                    endOffset = reflowedBlocks.last().block.startOffset + reflowedBlocks.last().block.text.length,
                    blocks = reflowedBlocks.map { it.block }
                )
            )
        }

        val chapters = mutableListOf<DocumentChapter>()
        if (chapterStarts.first().first > 0) {
            val frontMatterBlocks = reflowedBlocks.subList(0, chapterStarts.first().first).map { it.block }
            chapters.add(
                DocumentChapter(
                    title = fallbackTitle,
                    orderIndex = chapters.size,
                    startOffset = frontMatterBlocks.first().startOffset,
                    endOffset = frontMatterBlocks.last().startOffset + frontMatterBlocks.last().text.length,
                    blocks = frontMatterBlocks
                )
            )
        }

        for (i in chapterStarts.indices) {
            val startIdx = chapterStarts[i].first
            val endExclusive = if (i + 1 < chapterStarts.size) chapterStarts[i + 1].first else reflowedBlocks.size
            if (startIdx >= endExclusive) continue
            val slice = reflowedBlocks.subList(startIdx, endExclusive).map { it.block }
            chapters.add(
                DocumentChapter(
                    title = chapterStarts[i].second,
                    orderIndex = chapters.size,
                    startOffset = slice.first().startOffset,
                    endOffset = slice.last().startOffset + slice.last().text.length,
                    blocks = slice
                )
            )
        }

        return chapters
    }
}
