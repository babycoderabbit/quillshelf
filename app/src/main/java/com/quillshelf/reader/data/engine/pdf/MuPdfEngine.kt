package com.quillshelf.reader.data.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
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
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.DocumentChapter
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType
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

// Matches 4+ repeated leader symbols (dots, ellipsis, middle dot, underscore) or 3+ spaced dots.
// Leaves normal 3-dot prose ellipses ("Wait... then") untouched.
private val TOC_DOT_LEADER_REGEX = Regex(
    """(?:[.\u2026·•_]\s*){4,}|(?:\.\s+){2,}\."""
)

private val TOC_LEADING_DOTS_PAGE_TITLE_REGEX = Regex(
    """^\s*(?:[.\u2026·•_]\s*){3,}(\d{1,5}|[ivxlcdm]{1,6})\s+(.+?)\s*$""",
    RegexOption.IGNORE_CASE
)

private val TOC_MID_ENTRY_SPLIT_REGEX = Regex(
    """\s*(?:(?:[.\u2026·•_]\s*){4,}|(?:\.\s+){2,}\.)\s*(\d{1,5}|[ivxlcdm]{1,6})\b(?=\s+\S)""",
    RegexOption.IGNORE_CASE
)

private val TOC_TRAILING_ENTRY_REGEX = Regex(
    """\s*(?:(?:[.\u2026·•_]\s*){4,}|(?:\.\s+){2,}\.)\s*(\d{1,5}|[ivxlcdm]{1,6})\s*$""",
    RegexOption.IGNORE_CASE
)

private val LETTER_SPACED_SINGLE_WORD_REGEX = Regex(
    """(?<![A-Za-z])(?:[A-Z]\s){3,}[A-Z](?![A-Za-z])"""
)

private val LETTER_SPACED_SEGMENT_REGEX = Regex(
    """^[A-Z0-9&:/\-–—'](?:\s+[A-Z0-9&:/\-–—'])+$"""
)

private val TABLE_DELIMITER_ROW_REGEX = Regex("""^[\s|:\-]+$""")
private val MULTI_SPACE_SPLIT_REGEX = Regex("""\s{2,}""")
private val WHITESPACE_RUN_REGEX = Regex("""\s+""")
private val SPACE_BEFORE_PUNCT_REGEX = Regex("""\s+([:;,.!?])""")
private val DIGITS_REGEX = Regex("""\d+""")

private val CALLOUT_PREFIX_REGEX = Regex(
    """^\s*(?:[ℹ⚠💡📌▸★]\s*)?(Note|Tip|Warning|Caution|Important|Key Takeaway|Hint|Reminder|Did You Know\?|Checkpoint)\s*:\s*""",
    RegexOption.IGNORE_CASE
)

private val CALLOUT_SYMBOL_PREFIX_REGEX = Regex(
    """^\s*[ℹ⚠💡📌▸★]\s*(?:[A-Za-z][A-Za-z\s?]{1,24}:\s*)?"""
)

private val CALLOUT_SYMBOL_REGEX = Regex("""^\s*([ℹ⚠💡📌▸★])\s+""")

/**
 * Joins letter-spaced uppercase headings such as:
 * - "C O U R S E   M A T E R I A L" -> "COURSE MATERIAL"
 * - "P R E F A C E" -> "PREFACE"
 * - "C H A P T E R  1 :  I N T R O" -> "CHAPTER 1: INTRO"
 */
internal fun joinLetterSpacedHeadings(text: String): String {
    if (text.length < 7) return text
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return text

    // Fast path: if split by 2+ spaces/tabs yields segments of single spaced uppercase chars,
    // preserve the word boundaries cleanly.
    val segments = trimmed.split(MULTI_SPACE_SPLIT_REGEX)
    if (segments.size >= 2 && segments.any { LETTER_SPACED_SEGMENT_REGEX.matches(it) }) {
        val singleLetterSegments = segments.count { seg ->
            seg.length == 1 && seg[0].isUpperCase()
        }
        val spacedSegments = segments.count { seg ->
            LETTER_SPACED_SEGMENT_REGEX.matches(seg)
        }
        if (spacedSegments >= 1 && (spacedSegments + singleLetterSegments) >= segments.size / 2) {
            return segments.joinToString(" ") { seg ->
                if (LETTER_SPACED_SEGMENT_REGEX.matches(seg)) {
                    seg.replace(WHITESPACE_RUN_REGEX, "")
                } else {
                    seg
                }
            }.replace(SPACE_BEFORE_PUNCT_REGEX, "$1").trim()
        }
    }

    // General path: collapse contiguous runs of >= 4 single uppercase letters separated by single spaces.
    return LETTER_SPACED_SINGLE_WORD_REGEX.replace(trimmed) { match ->
        match.value.replace(WHITESPACE_RUN_REGEX, "")
    }.replace(SPACE_BEFORE_PUNCT_REGEX, "$1")
}

internal fun isLetterSpacedHeadingCandidate(rawText: String, joinedText: String): Boolean {
    if (joinedText == rawText.trim()) return false
    if (joinedText.length < 3 || joinedText.length > 100) return false
    val letters = joinedText.filter { it.isLetter() }
    if (letters.length < 3) return false
    val upperRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length.toFloat()
    val last = joinedText.last()
    return upperRatio >= 0.8f && last !in setOf('.', '?', '!')
}

/**
 * Cleans Table of Contents dot-leader walls (e.g., "......... 2 Chapter 1" or
 * "Chapter 1 ........ 2 Chapter 2 ........ 15") into tidy structured lines.
 */
internal fun cleanTocDotLeaders(text: String): List<String> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return emptyList()
    if (!TOC_DOT_LEADER_REGEX.containsMatchIn(trimmed)) return listOf(trimmed)

    // Handle leading dot-leader wall followed by page number and title (e.g. "......... 2 Chapter 1")
    val leadingMatch = TOC_LEADING_DOTS_PAGE_TITLE_REGEX.matchEntire(trimmed)
    if (leadingMatch != null) {
        val pageNum = leadingMatch.groupValues[1]
        val title = leadingMatch.groupValues[2].trim()
        return if (title.isNotEmpty()) {
            listOf("p. $pageNum — $title")
        } else {
            listOf("p. $pageNum")
        }
    }

    var cleaned = trimmed
    cleaned = TOC_MID_ENTRY_SPLIT_REGEX.replace(cleaned) { m -> " — p. ${m.groupValues[1]}\n" }
    cleaned = TOC_TRAILING_ENTRY_REGEX.replace(cleaned) { m -> " — p. ${m.groupValues[1]}" }
    cleaned = TOC_DOT_LEADER_REGEX.replace(cleaned, " ")

    return cleaned.split('\n')
        .map { line -> line.replace(WHITESPACE_RUN_REGEX, " ").trim().trim('-', '–', '—', '.') }
        .filter { line -> line.isNotEmpty() && line.any { it.isLetterOrDigit() } }
}

/**
 * Detects multi-row delimited tables inside text (pipe, tab, or multi-space aligned).
 */
internal fun detectTextTableRows(text: String): List<List<String>>? {
    val rawLines = text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !TABLE_DELIMITER_ROW_REGEX.matches(it) }
    if (rawLines.size < 2) return null

    fun splitRow(line: String): List<String>? {
        val cells = when {
            line.contains('|') -> line.trim('|').split('|').map { it.trim() }
            line.contains('\t') -> line.split('\t').map { it.trim() }
            line.contains("  ") -> line.split(MULTI_SPACE_SPLIT_REGEX).map { it.trim() }
            else -> return null
        }.filter { it.isNotEmpty() || line.contains('|') || line.contains('\t') }
        return if (cells.size >= 2) cells else null
    }

    val parsed = rawLines.mapNotNull { splitRow(it) }
    if (parsed.size < 2 || parsed.size < rawLines.size - 1) return null

    val colCounts = parsed.map { it.size }
    val minCols = colCounts.minOrNull() ?: return null
    val maxCols = colCounts.maxOrNull() ?: return null
    if (minCols < 2 || maxCols - minCols > 1) return null

    val avgCellLen = parsed.flatten().map { it.length }.average()
    if (avgCellLen > 120.0) return null

    return parsed.map { row ->
        if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
    }
}

/**
 * Returns the end offset of a detected callout label prefix (e.g., "Note:", "Warning:", "Tip:")
 * or 0 if the text is not a callout box.
 */
internal fun detectCalloutPrefixLength(text: String): Int {
    val symLabelMatch = CALLOUT_SYMBOL_PREFIX_REGEX.find(text)
    if (symLabelMatch != null) return symLabelMatch.range.last + 1
    val labelMatch = CALLOUT_PREFIX_REGEX.find(text)
    if (labelMatch != null && text.length <= 500) return labelMatch.range.last + 1
    val symMatch = CALLOUT_SYMBOL_REGEX.find(text)
    if (symMatch != null) return symMatch.range.last + 1
    return 0
}

/**
 * Groups consecutive same-baseline ExtractedPdfBlocks on a page into structured TABLE blocks
 * when they form a consistent multi-row, multi-column grid.
 */
internal fun detectSpatialTables(pages: List<ExtractedPdfPage>): List<ExtractedPdfPage> {
    if (pages.isEmpty()) return pages

    fun blockText(block: ExtractedPdfBlock): String {
        return block.runs.joinToString("") { if (it.isParagraphBreak) " " else it.text }
            .replace(WHITESPACE_RUN_REGEX, " ")
            .trim()
    }

    return pages.map { page ->
        if (page.blocks.size < 4) return@map page
        // Sort/bucket blocks by quantized y0 (and x0 tie-breaker) so interleaved multi-column
        // or annotated blocks align cleanly into rows before table detection.
        val blocks = page.blocks.sortedWith(
            compareBy<ExtractedPdfBlock> { (it.bbox.y0 / 4f).toInt() }
                .thenBy { it.bbox.x0 }
        )

        val output = mutableListOf<ExtractedPdfBlock>()
        var tableDetected = false
        var i = 0
        while (i < blocks.size) {
            if (blocks[i].isImageOrVector) {
                output.add(blocks[i])
                i++
                continue
            }

            // Collect consecutive baseline-aligned rows starting at i.
            val rows = mutableListOf<List<ExtractedPdfBlock>>()
            var cursor = i
            while (cursor < blocks.size && !blocks[cursor].isImageOrVector) {
                val anchor = blocks[cursor]
                val rowHeight = (anchor.bbox.y1 - anchor.bbox.y0).coerceAtLeast(8f)
                val tolerance = maxOf(6f, rowHeight * 0.45f)
                val row = mutableListOf(anchor)
                var j = cursor + 1
                while (j < blocks.size && !blocks[j].isImageOrVector) {
                    val candidate = blocks[j]
                    if (abs(candidate.bbox.y0 - anchor.bbox.y0) <= tolerance) {
                        row.add(candidate)
                        j++
                    } else {
                        break
                    }
                }
                if (row.size >= 2) {
                    rows.add(row.sortedBy { it.bbox.x0 })
                    cursor = j
                } else {
                    break
                }
            }

            if (rows.size >= 2) {
                val textRows = rows.map { row -> row.map { blockText(it) } }
                val minCols = textRows.minOf { it.size }
                val maxCols = textRows.maxOf { it.size }
                val avgCellLen = textRows.flatten().map { it.length }.average()
                val nonEmptyCells = textRows.flatten().count { it.isNotEmpty() }

                if (minCols >= 2 && maxCols - minCols <= 1 && avgCellLen <= 120.0 && nonEmptyCells >= 4) {
                    val normalizedRows = textRows.map { row ->
                        if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
                    }
                    val flatText = normalizedRows.joinToString("\n") { it.joinToString(" | ") }
                    val allCells = rows.flatten()
                    val bounds = PdfBlockBounds(
                        x0 = allCells.minOf { it.bbox.x0 },
                        y0 = allCells.minOf { it.bbox.y0 },
                        x1 = allCells.maxOf { it.bbox.x1 },
                        y1 = allCells.maxOf { it.bbox.y1 }
                    )
                    output.add(
                        ExtractedPdfBlock(
                            bbox = bounds,
                            runs = listOf(
                                StyledTextRun(
                                    text = flatText,
                                    fontSize = allCells.first().runs.firstOrNull { !it.isParagraphBreak }?.fontSize ?: 11f,
                                    pageIndex = page.pageIndex,
                                    tableRows = normalizedRows
                                ),
                                StyledTextRun(
                                    text = "",
                                    pageIndex = page.pageIndex,
                                    isParagraphBreak = true
                                )
                            )
                        )
                    )
                    tableDetected = true
                    i = cursor
                    continue
                }
            }

            output.add(blocks[i])
            i++
        }

        if (tableDetected) page.copy(blocks = output) else page
    }
}

/**
 * Post-processes reflowed PDF blocks to:
 * 1) Join letter-spaced uppercase headings and promote heading candidates.
 * 2) Clean TOC dot-leader walls into tidy structured lines.
 * 3) Preserve delimited multi-row tables as BlockType.TABLE.
 * 4) Preserve callout boxes as BlockType.BLOCKQUOTE with bold label prefixes.
 */
internal fun postProcessPdfReflowBlocks(blocks: List<ReflowBlockResult>): List<ReflowBlockResult> {
    if (blocks.isEmpty()) return blocks
    val result = mutableListOf<ReflowBlockResult>()

    for (item in blocks) {
        val block = item.block
        if (block.type == BlockType.TABLE || block.type == BlockType.IMAGE) {
            result.add(item)
            continue
        }

        val rawText = block.text
        // 1. Delimited multi-row table preservation
        val tableRows = detectTextTableRows(rawText)
        if (tableRows != null) {
            val flatText = tableRows.joinToString("\n") { it.joinToString(" | ") }
            result.add(
                item.copy(
                    block = block.copy(
                        type = BlockType.TABLE,
                        text = flatText,
                        spans = emptyList(),
                        tableRows = tableRows
                    ),
                    isHeadingStyle = false,
                    headingLevel = null
                )
            )
            continue
        }

        // 2. TOC dot-leader wall cleanup
        if (TOC_DOT_LEADER_REGEX.containsMatchIn(rawText)) {
            val cleanedEntries = cleanTocDotLeaders(rawText)
            for (entry in cleanedEntries) {
                val joinedEntry = joinLetterSpacedHeadings(entry)
                result.add(
                    item.copy(
                        block = block.copy(
                            type = BlockType.LIST_ITEM,
                            text = joinedEntry,
                            spans = emptyList()
                        ),
                        isHeadingStyle = false,
                        headingLevel = null
                    )
                )
            }
            continue
        }

        // 3. Letter-spaced uppercase heading joining
        val joinedText = joinLetterSpacedHeadings(rawText)
        val promoteToHeading = block.type == BlockType.PARAGRAPH &&
            isLetterSpacedHeadingCandidate(rawText, joinedText)

        // 4. Callout box detection
        val calloutPrefixLen = if (!promoteToHeading && block.type == BlockType.PARAGRAPH) {
            detectCalloutPrefixLength(joinedText)
        } else {
            0
        }

        when {
            promoteToHeading -> {
                result.add(
                    item.copy(
                        block = block.copy(
                            type = BlockType.HEADING_2,
                            text = joinedText,
                            spans = listOf(TextSpan(0, joinedText.length, TextStyleType.BOLD))
                        ),
                        isHeadingStyle = true,
                        headingLevel = 2
                    )
                )
            }
            calloutPrefixLen > 0 -> {
                val labelEnd = calloutPrefixLen.coerceAtMost(joinedText.length)
                val updatedSpans = buildList {
                    if (labelEnd > 0) {
                        add(TextSpan(0, labelEnd, TextStyleType.BOLD))
                    }
                    if (joinedText == rawText) {
                        addAll(block.spans.filter { it.start >= labelEnd })
                    }
                }
                result.add(
                    item.copy(
                        block = block.copy(
                            type = BlockType.BLOCKQUOTE,
                            text = joinedText,
                            spans = updatedSpans
                        )
                    )
                )
            }
            joinedText != rawText -> {
                result.add(
                    item.copy(
                        block = block.copy(
                            text = joinedText,
                            spans = emptyList()
                        )
                    )
                )
            }
            else -> result.add(item)
        }
    }

    // Recompute monotonic startOffset across all resulting blocks.
    var offset = 0L
    return result.map { item ->
        val updated = item.block.copy(startOffset = offset)
        offset += updated.text.length + 2L
        item.copy(block = updated)
    }
}

internal fun filterPageNumbersAndRunningHeaders(
    pages: List<ExtractedPdfPage>
): List<ExtractedPdfPage> {
    if (pages.isEmpty()) return pages

    fun isInTopBand(block: ExtractedPdfBlock, page: ExtractedPdfPage): Boolean {
        val h = page.pageHeight.coerceAtLeast(1f)
        return block.bbox.y1 <= page.pageY0 + h * 0.10f
    }

    fun isInBottomBand(block: ExtractedPdfBlock, page: ExtractedPdfPage): Boolean {
        val h = page.pageHeight.coerceAtLeast(1f)
        return block.bbox.y0 >= page.pageY0 + h * 0.89f
    }

    fun blockPlainText(block: ExtractedPdfBlock): String {
        return block.runs.joinToString("") { if (it.isParagraphBreak) " " else it.text }.trim()
    }

    fun normalizeMarginText(text: String): String {
        return text.replace(DIGITS_REGEX, "#")
            .replace(WHITESPACE_RUN_REGEX, " ")
            .trim()
            .lowercase()
    }

    val repeatingTopNormalized = mutableSetOf<String>()
    val repeatingBottomNormalized = mutableSetOf<String>()
    if (pages.size >= 4) {
        val topCountsByKey = mutableMapOf<String, MutableSet<Int>>()
        val bottomCountsByKey = mutableMapOf<String, MutableSet<Int>>()
        for (page in pages) {
            for (block in page.blocks) {
                if (block.isImageOrVector) continue
                val inTop = isInTopBand(block, page)
                val inBottom = isInBottomBand(block, page)
                if (!inTop && !inBottom) continue
                val text = blockPlainText(block)
                if (text.isEmpty() || text.length > 120) continue
                val key = normalizeMarginText(text)
                if (key.isEmpty()) continue
                if (inTop) {
                    topCountsByKey.getOrPut(key) { mutableSetOf() }.add(page.pageIndex)
                }
                if (inBottom) {
                    bottomCountsByKey.getOrPut(key) { mutableSetOf() }.add(page.pageIndex)
                }
            }
        }
        val minPages = ceil(pages.size * 0.5f).toInt().coerceAtLeast(2)
        for ((key, pageSet) in topCountsByKey) {
            if (pageSet.size >= minPages && pageSet.size.toFloat() / pages.size.toFloat() >= 0.5f) {
                repeatingTopNormalized.add(key)
            }
        }
        for ((key, pageSet) in bottomCountsByKey) {
            if (pageSet.size >= minPages && pageSet.size.toFloat() / pages.size.toFloat() >= 0.5f) {
                repeatingBottomNormalized.add(key)
            }
        }
    }

    return pages.map { page ->
        val kept = page.blocks.filter { block ->
            if (block.isImageOrVector) return@filter true
            val inTop = isInTopBand(block, page)
            val inBottom = isInBottomBand(block, page)
            if (!inTop && !inBottom) return@filter true
            val text = blockPlainText(block)
            if (text.isEmpty()) return@filter true
            if (STANDALONE_PAGE_NUMBER_REGEX.matches(text)) return@filter false
            if (STANDALONE_ROMAN_REGEX.matches(text)) return@filter false
            if (pages.size >= 4 && text.length <= 120) {
                val key = normalizeMarginText(text)
                if (inTop && key in repeatingTopNormalized) return@filter false
                if (inBottom && key in repeatingBottomNormalized) return@filter false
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
            if (pdfDoc.needsPassword()) {
                throw IllegalStateException("This PDF is password-protected.")
            }
            val metaTitle = pdfDoc.getMetaData(FitzDocument.META_INFO_TITLE)?.trim().orEmpty()
            val metaAuthor = pdfDoc.getMetaData(FitzDocument.META_INFO_AUTHOR)?.trim()?.ifEmpty { null }
            val resolvedTitle = metaTitle.ifEmpty { book.title }
            val resolvedAuthor = metaAuthor ?: book.author

            val pageCount = pdfDoc.countPages()
            val extractedPages = ArrayList<ExtractedPdfPage>(pageCount)

            for (pageIndex in 0 until pageCount) {
                if (pageIndex % 25 == 0) {
                    currentCoroutineContext().ensureActive()
                }
                val page = pdfDoc.loadPage(pageIndex)
                try {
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
                    }
                } finally {
                    page.destroy()
                }
            }

            val filteredPages = filterPageNumbersAndRunningHeaders(extractedPages)
            val tableAwarePages = detectSpatialTables(filteredPages)
            val runs = tableAwarePages.flatMap { page ->
                page.blocks.flatMap { it.runs }
            }

            // Ensure every block keeps its non-null pdfPageIndex
            val reflowedBlocks = postProcessPdfReflowBlocks(
                ReflowEngine.mergeBrokenPdfParagraphs(ReflowEngine.reflow(runs))
            ).map { result ->
                if (result.block.pdfPageIndex != null) {
                    result
                } else {
                    result.copy(block = result.block.copy(pdfPageIndex = result.pageIndex))
                }
            }
            val bodyFontSize = ReflowEngine.computeBodyFontSize(runs)

            val outline = runCatching { pdfDoc.loadOutline() }
                .onFailure { e -> Log.w("MuPdfEngine", "Failed to load PDF outline", e) }
                .getOrNull()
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
            }.getOrElse { e ->
                Log.w("MuPdfEngine", "Outline/chapter detection failed, falling back to single chapter", e)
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
            private var prevCharRightX: Float = Float.NaN
            private var prevCharUpper: Boolean = false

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
                prevCharRightX = Float.NaN
                prevCharUpper = false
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

                // Preserve wider inter-word gaps inside letter-spaced uppercase headings so
                // joinLetterSpacedHeadings keeps word boundaries intact.
                val charIsUpper = Character.isUpperCase(c)
                if (quad != null && !prevCharRightX.isNaN() && prevCharUpper && charIsUpper) {
                    val gap = quad.ll_x - prevCharRightX
                    if (gap > effectiveSize * 0.55f && !runBuilder.endsWith("  ")) {
                        runBuilder.append(if (runBuilder.endsWith(" ")) " " else "  ")
                    }
                }
                if (quad != null) {
                    prevCharRightX = maxOf(quad.ur_x, quad.lr_x)
                }
                prevCharUpper = charIsUpper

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

        // Emit clustered vector illustrations in reading order (sorted by bbox y0, then x0)
        val validVectors = vectorClusters
            .map { it.second }
            .filter { box ->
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
            .sortedWith(compareBy({ it[1] }, { it[0] }))

        if (validVectors.isNotEmpty()) {
            for (box in validVectors) {
                val leftFrac = ((box[0] - pageBounds.x0 - 4f) / pageWidth).coerceIn(0f, 1f)
                val topFrac = ((box[1] - pageBounds.y0 - 4f) / pageHeight).coerceIn(0f, 1f)
                val rightFrac = ((box[2] - pageBounds.x0 + 4f) / pageWidth).coerceIn(0f, 1f)
                val bottomFrac = ((box[3] - pageBounds.y0 + 4f) / pageHeight).coerceIn(0f, 1f)
                blocks.add(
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
                    }.onFailure { e ->
                        Log.w("MuPdfEngine", "Failed to resolve outline link for '$title'", e)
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
