package com.quillshelf.reader.ui.reader

import kotlin.math.roundToInt

data class ReaderPage(
    val pageIndex: Int,
    val blocks: List<ReaderBlockItem>,
    val startOffset: Long,
    val endOffset: Long
)

/**
 * Deterministic reflow paginator that groups ReaderBlockItems into pages
 * scaled by font size, page margins, and screen orientation so both
 * horizontal and vertical page flipping share the exact same pagination.
 */
object ReaderPaginator {

    fun paginate(
        blocks: List<ReaderBlockItem>,
        fontSizeSp: Float,
        pageMarginDp: Int,
        isLandscape: Boolean,
        viewportWidthDp: Float = 0f,
        viewportHeightDp: Float = 0f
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
        val charBudget = if (viewportWidthDp > 100f && viewportHeightDp > 100f) {
            val usableWidth = (viewportWidthDp.coerceAtMost(720f) - safeMarginDp * 2f).coerceAtLeast(140f)
            val verticalPadding = if (isLandscape) 88f else 112f
            val usableHeight = (viewportHeightDp - verticalPadding).coerceAtLeast(180f)
            val avgCharWidth = safeFontSp * 0.52f
            val lineHeight = safeFontSp * 1.60f
            val charsPerLine = (usableWidth / avgCharWidth).coerceAtLeast(18f)
            val linesPerPage = (usableHeight / lineHeight).coerceAtLeast(6f)
            (charsPerLine * linesPerPage * 0.88f)
                .roundToInt()
                .coerceIn(280, 4000)
        } else {
            val scaleFactor = (17f / safeFontSp)
            val marginFactor = (20f / safeMarginDp).coerceIn(0.65f, 1.25f)
            val orientationFactor = if (isLandscape) 0.72f else 1.0f
            (1550f * scaleFactor * marginFactor * orientationFactor)
                .roundToInt()
                .coerceIn(320, 3200)
        }

        val pages = mutableListOf<ReaderPage>()
        var currentBlocks = mutableListOf<ReaderBlockItem>()
        var currentChars = 0

        for (item in blocks) {
            val blockChars = when (item.block.type) {
                com.quillshelf.reader.domain.model.document.BlockType.IMAGE -> 480
                com.quillshelf.reader.domain.model.document.BlockType.TABLE ->
                    (item.block.tableRows.size * 100).coerceIn(200, 950)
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

    fun pageIndexForOffset(pages: List<ReaderPage>, offset: Long): Int {
        if (pages.isEmpty()) return 0
        val idx = pages.indexOfLast { it.startOffset <= offset }
        return if (idx >= 0) idx else 0
    }

    fun pageIndexForBlockIndex(pages: List<ReaderPage>, blockIndex: Int): Int {
        if (pages.isEmpty()) return 0
        val idx = pages.indexOfFirst { page ->
            page.blocks.any { it.id == blockIndex }
        }
        return if (idx >= 0) idx else 0
    }
}
