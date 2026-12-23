package com.quillshelf.reader.data.engine.pdf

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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class MuPdfEngine @Inject constructor(
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.PDF)

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        val bytes = inputSource.readBytes(book.filePath)
        val pdfDoc = FitzDocument.openDocument(bytes, MIME_PDF)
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

            val reflowedBlocks = ReflowEngine.mergeBrokenPdfParagraphs(ReflowEngine.reflow(runs))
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
        }
    }

    suspend fun renderPageBitmap(
        uriString: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(ioDispatcher) {
        if (targetWidthPx <= 0) return@withContext null
        val bytes = inputSource.readBytes(uriString)
        val pdfDoc = FitzDocument.openDocument(bytes, MIME_PDF)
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
                    if (!lastText.endsWith("-") && !lastText.endsWith(" ")) {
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

            override fun onVector(bbox: Rect?, info: StructuredTextWalker.VectorInfo?, argb: Int) = Unit
        })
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

    private companion object {
        const val MIME_PDF = "application/pdf"
    }
}
