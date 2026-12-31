package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.BlockType
import kotlin.math.roundToInt

data class ReaderPage(
    val pageIndex: Int,
    val blocks: List<ReaderBlockItem>,
    val startOffset: Long,
    val endOffset: Long
)

/**
 * Deterministic reflow paginator that groups ReaderBlockItems into pages
 * scaled by font size, font family, page margins, and screen orientation so both
 * horizontal and vertical page flipping share the exact same pagination.
 */
object ReaderPaginator {

    fun paginate(
        blocks: List<ReaderBlockItem>,
        fontSizeSp: Float,
        pageMarginDp: Int,
        isLandscape: Boolean,
        viewportWidthDp: Float = 0f,
        viewportHeightDp: Float = 0f,
        fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF
    ): List<ReaderPage> {
        if (blocks.isEmpty()) {
            return listOf(
                ReaderPage(
                    pageIndex = 0,
                    blocks = emptyList(),
                    startOffset = 0L,
                    endOffset = 0L
                )
            )
        }

        val safeFontSp = fontSizeSp.coerceIn(12f, 28f)
        val safeMarginDp = pageMarginDp.coerceIn(8, 48).toFloat()
        val fontWidthFactor = when (fontFamily) {
            ReaderFontFamily.SERIF -> 0.52f
            ReaderFontFamily.SANS_SERIF -> 0.54f
            ReaderFontFamily.MONOSPACE -> 0.62f
        }
        val charBudget = if (viewportWidthDp > 100f && viewportHeightDp > 100f) {
            val usableWidth = (viewportWidthDp.coerceAtMost(720f) - safeMarginDp * 2f).coerceAtLeast(140f)
            val verticalPadding = if (isLandscape) 88f else 112f
            val usableHeight = (viewportHeightDp - verticalPadding).coerceAtLeast(180f)
            val avgCharWidth = safeFontSp * fontWidthFactor
            val lineHeight = safeFontSp * 1.60f
            val charsPerLine = (usableWidth / avgCharWidth).coerceAtLeast(18f)
            val linesPerPage = (usableHeight / lineHeight).coerceAtLeast(6f)
            (charsPerLine * linesPerPage * 0.88f)
                .roundToInt()
                .coerceIn(280, 4000)
        } else {
            val scaleFactor = (17f / safeFontSp)
            val familyScale = 0.52f / fontWidthFactor
            val marginFactor = (20f / safeMarginDp).coerceIn(0.65f, 1.25f)
            val orientationFactor = if (isLandscape) 0.72f else 1.0f
            (1550f * scaleFactor * familyScale * marginFactor * orientationFactor)
                .roundToInt()
                .coerceIn(320, 3200)
        }

        val expandedBlocks = mutableListOf<ReaderBlockItem>()
        for (item in blocks) {
            val block = item.block
            if (block.type != BlockType.IMAGE &&
                block.type != BlockType.TABLE &&
                block.text.length > charBudget
            ) {
                expandedBlocks.addAll(splitOversizedBlock(item, charBudget))
            } else {
                expandedBlocks.add(item)
            }
        }

        val pages = mutableListOf<ReaderPage>()
        var currentBlocks = mutableListOf<ReaderBlockItem>()
        var currentChars = 0

        for (item in expandedBlocks) {
            val blockChars = when (item.block.type) {
                BlockType.IMAGE -> 480
                BlockType.TABLE -> (item.block.tableRows.size * 100).coerceIn(200, 950)
                else -> item.block.text.length.coerceAtLeast(80)
            }
            if (currentBlocks.isNotEmpty() && currentChars + blockChars > charBudget) {
                val lastBlock = currentBlocks.last().block
                pages.add(
                    ReaderPage(
                        pageIndex = pages.size,
                        blocks = currentBlocks,
                        startOffset = currentBlocks.first().block.startOffset,
                        endOffset = lastBlock.startOffset + lastBlock.text.length
                    )
                )
                currentBlocks = mutableListOf()
                currentChars = 0
            }
            currentBlocks.add(item)
            currentChars += blockChars
        }

        if (currentBlocks.isNotEmpty()) {
            val lastBlock = currentBlocks.last().block
            pages.add(
                ReaderPage(
                    pageIndex = pages.size,
                    blocks = currentBlocks,
                    startOffset = currentBlocks.first().block.startOffset,
                    endOffset = lastBlock.startOffset + lastBlock.text.length
                )
            )
        }

        return pages
    }

    private fun splitOversizedBlock(item: ReaderBlockItem, maxChunkChars: Int): List<ReaderBlockItem> {
        val block = item.block
        val text = block.text
        if (text.length <= maxChunkChars || maxChunkChars <= 0) return listOf(item)

        val chunks = mutableListOf<ReaderBlockItem>()
        var cursor = 0
        while (cursor < text.length) {
            var end = (cursor + maxChunkChars).coerceAtMost(text.length)
            if (end < text.length) {
                val sentenceBreak = maxOf(
                    text.lastIndexOf(". ", end),
                    text.lastIndexOf("! ", end),
                    text.lastIndexOf("? ", end),
                    text.lastIndexOf('\n', end)
                )
                if (sentenceBreak > cursor + maxChunkChars / 2) {
                    end = sentenceBreak + 1
                } else {
                    val wordBreak = text.lastIndexOf(' ', end)
                    if (wordBreak > cursor + maxChunkChars / 3) {
                        end = wordBreak + 1
                    }
                }
            }
            if (end <= cursor) {
                end = (cursor + maxChunkChars).coerceAtMost(text.length)
            }

            val rawSlice = text.substring(cursor, end)
            val chunkSpans = block.spans.mapNotNull { span ->
                val s = maxOf(span.start, cursor) - cursor
                val e = minOf(span.end, end) - cursor
                if (e > s) span.copy(start = s, end = e) else null
            }
            chunks.add(
                item.copy(
                    block = block.copy(
                        text = rawSlice.trimEnd(),
                        startOffset = block.startOffset + cursor,
                        spans = chunkSpans
                    )
                )
            )
            cursor = end
        }
        return chunks
    }

    fun pageIndexForOffset(pages: List<ReaderPage>, offset: Long): Int {
        if (pages.isEmpty()) return 0
        var low = 0
        var high = pages.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (pages[mid].startOffset <= offset) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /**
     * Unique layout-registry key for a (possibly split) block chunk so chunks
     * derived from the same oversized [ReaderBlockItem] never collide.
     */
    fun chunkRegistryKey(item: ReaderBlockItem): Long =
        (item.id.toLong() shl 32) xor (item.block.startOffset and 0xFFFF_FFFFL)

    fun pageIndexForBlockIndex(pages: List<ReaderPage>, blockIndex: Int): Int {
        if (pages.isEmpty()) return 0
        val idx = pages.indexOfFirst { page ->
            page.blocks.any { it.id == blockIndex }
        }
        return if (idx >= 0) idx else 0
    }
}
