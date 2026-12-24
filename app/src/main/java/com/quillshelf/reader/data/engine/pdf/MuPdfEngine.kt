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
            val runs = mutableListOf<StyledTextRun>()

            for (pageIndex in 0 until pageCount) {
                if (pageIndex % 25 == 0) {
                    currentCoroutineContext().ensureActive()
                }
                val page = pdfDoc.loadPage(pageIndex)
                val pageBounds = page.bounds
                val stext = page.toStructuredText()
                try {
                    extractRunsFromStructuredText(stext, pageIndex, pageBounds, runs)
                } finally {
                    stext.destroy()
                    page.destroy()
                }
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

    private fun extractRunsFromStructuredText(
        stext: StructuredText,
        pageIndex: Int,
        pageBounds: Rect,
        outRuns: MutableList<StyledTextRun>
    ) {
        val pageWidth = (pageBounds.x1 - pageBounds.x0).coerceAtLeast(1f)
        val pageHeight = (pageBounds.y1 - pageBounds.y0).coerceAtLeast(1f)
        val baseRunIndex = outRuns.size
        val imageRects = mutableListOf<Rect>()
        val vectorClusters = mutableListOf<Pair<Int, FloatArray>>()

        stext.walk(object : StructuredTextWalker {
            private val runBuilder = StringBuilder()
            private var currentFontSize = 0f
            private var currentBold = false
            private var currentItalic = false
            private var lineHadContent = false

            private fun flushRun() {
                if (runBuilder.isNotEmpty()) {
                    outRuns.add(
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
                if (lineHadContent) {
                    outRuns.add(
                        StyledTextRun(
                            text = "",
                            pageIndex = pageIndex,
                            isParagraphBreak = true
                        )
                    )
                    lineHadContent = false
                }
                outRuns.add(
                    StyledTextRun(
                        text = "[Image]",
                        pageIndex = pageIndex,
                        imagePageIndex = pageIndex,
                        imageCropRect = listOf(leftFrac, topFrac, rightFrac, bottomFrac)
                    )
                )
                outRuns.add(
                    StyledTextRun(
                        text = "",
                        pageIndex = pageIndex,
                        isParagraphBreak = true
                    )
                )
            }

            override fun beginTextBlock(bbox: Rect?, flags: Int) {
                lineHadContent = false
            }

            override fun endTextBlock() {
                flushRun()
                if (lineHadContent) {
                    outRuns.add(
                        StyledTextRun(
                            text = "",
                            pageIndex = pageIndex,
                            isParagraphBreak = true
                        )
                    )
                }
            }

            override fun beginLine(bbox: Rect?, wmode: Int, dir: Point?) {
                if (lineHadContent && runBuilder.isNotEmpty() && !runBuilder.endsWith(" ") && !runBuilder.endsWith("-")) {
                    runBuilder.append(' ')
                }
            }

            override fun endLine() {
                flushRun()
                if (lineHadContent && outRuns.lastOrNull()?.isParagraphBreak == false) {
                    val lastText = outRuns.last().text
                    if (lastText.endsWith("-")) {
                        outRuns.add(
                            StyledTextRun(
                                text = "",
                                pageIndex = pageIndex,
                                isSoftLineBreak = true
                            )
                        )
                    } else if (!lastText.endsWith(" ")) {
                        outRuns.add(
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
                        outRuns.size to floatArrayOf(bbox.x0, bbox.y0, bbox.x1, bbox.y1)
                    )
                }
            }
        })

        // Emit clustered vector illustrations (e.g. stick figures, diagrams) in reading order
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
            val safeIdx = insertIdx.coerceIn(baseRunIndex, outRuns.size)
            val leftFrac = ((box[0] - pageBounds.x0 - 4f) / pageWidth).coerceIn(0f, 1f)
            val topFrac = ((box[1] - pageBounds.y0 - 4f) / pageHeight).coerceIn(0f, 1f)
            val rightFrac = ((box[2] - pageBounds.x0 + 4f) / pageWidth).coerceIn(0f, 1f)
            val bottomFrac = ((box[3] - pageBounds.y0 + 4f) / pageHeight).coerceIn(0f, 1f)
            outRuns.add(
                safeIdx,
                StyledTextRun(
                    text = "",
                    pageIndex = pageIndex,
                    isParagraphBreak = true
                )
            )
            outRuns.add(
                safeIdx,
                StyledTextRun(
                    text = "[Image]",
                    pageIndex = pageIndex,
                    imagePageIndex = pageIndex,
                    imageCropRect = listOf(leftFrac, topFrac, rightFrac, bottomFrac)
                )
            )
            outRuns.add(
                safeIdx,
                StyledTextRun(
                    text = "",
                    pageIndex = pageIndex,
                    isParagraphBreak = true
                )
            )
        }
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
