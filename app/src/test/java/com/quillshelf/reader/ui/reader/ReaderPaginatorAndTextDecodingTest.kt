package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.data.engine.text.decodeTextWithBomAndFallback
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPaginatorAndTextDecodingTest {

    private fun makeBlockItem(id: Int, text: String, startOffset: Long): ReaderBlockItem {
        return ReaderBlockItem(
            id = id,
            chapterIndex = 0,
            block = DocumentBlock(
                type = BlockType.PARAGRAPH,
                text = text,
                startOffset = startOffset
            )
        )
    }

    @Test
    fun `paginate weights char budget by font family`() {
        val blocks = (0 until 12).map { i ->
            val t = "Sample sentence number $i repeating to fill a paragraph reasonably. ".repeat(4).trim()
            makeBlockItem(id = i, text = t, startOffset = i * 300L)
        }
        val serifPages = ReaderPaginator.paginate(
            blocks = blocks,
            fontSizeSp = 17f,
            pageMarginDp = 20,
            isLandscape = false,
            viewportWidthDp = 400f,
            viewportHeightDp = 760f,
            fontFamily = ReaderFontFamily.SERIF
        )
        val monoPages = ReaderPaginator.paginate(
            blocks = blocks,
            fontSizeSp = 17f,
            pageMarginDp = 20,
            isLandscape = false,
            viewportWidthDp = 400f,
            viewportHeightDp = 760f,
            fontFamily = ReaderFontFamily.MONOSPACE
        )
        assertTrue(
            "MONOSPACE (${monoPages.size}) should use at least as many pages as SERIF (${serifPages.size})",
            monoPages.size >= serifPages.size
        )
    }

    @Test
    fun `paginate splits oversized blocks exceeding charBudget and remaps spans`() {
        val longSentence = "This is a long paragraph sentence that keeps going. "
        val longText = longSentence.repeat(60)
        val item = ReaderBlockItem(
            id = 42,
            chapterIndex = 0,
            block = DocumentBlock(
                type = BlockType.PARAGRAPH,
                text = longText,
                startOffset = 100L,
                spans = listOf(
                    TextSpan(start = 10, end = 25, style = TextStyleType.BOLD),
                    TextSpan(start = longText.length - 30, end = longText.length - 5, style = TextStyleType.ITALIC)
                )
            )
        )
        val pages = ReaderPaginator.paginate(
            blocks = listOf(item),
            fontSizeSp = 18f,
            pageMarginDp = 24,
            isLandscape = false,
            viewportWidthDp = 360f,
            viewportHeightDp = 640f
        )
        assertTrue("Expected oversized block to split across multiple pages", pages.size > 1)
        assertEquals(100L, pages.first().startOffset)
        assertTrue(pages.last().startOffset > pages.first().startOffset)
        assertTrue(pages.first().blocks.first().block.spans.any { it.style == TextStyleType.BOLD })
        assertTrue(pages.last().blocks.last().block.spans.any { it.style == TextStyleType.ITALIC })
    }

    @Test
    fun `pageIndexForOffset binary searches accurately`() {
        val pages = listOf(
            ReaderPage(0, emptyList(), 0L, 100L),
            ReaderPage(1, emptyList(), 101L, 250L),
            ReaderPage(2, emptyList(), 251L, 500L),
            ReaderPage(3, emptyList(), 501L, 900L)
        )
        assertEquals(0, ReaderPaginator.pageIndexForOffset(pages, -5L))
        assertEquals(0, ReaderPaginator.pageIndexForOffset(pages, 0L))
        assertEquals(0, ReaderPaginator.pageIndexForOffset(pages, 100L))
        assertEquals(1, ReaderPaginator.pageIndexForOffset(pages, 101L))
        assertEquals(2, ReaderPaginator.pageIndexForOffset(pages, 300L))
        assertEquals(3, ReaderPaginator.pageIndexForOffset(pages, 501L))
        assertEquals(3, ReaderPaginator.pageIndexForOffset(pages, 9999L))
        assertEquals(0, ReaderPaginator.pageIndexForOffset(emptyList(), 50L))
    }

    @Test
    fun `decodeTextWithBomAndFallback decodes Windows-1252 when UTF-8 produces replacement chars`() {
        // "café — smart" in Windows-1252 (0xE9 = é, 0x97 = em-dash)
        val win1252Bytes = byteArrayOf(
            'c'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte(),
            ' '.code.toByte(), 0x97.toByte(), ' '.code.toByte(),
            'o'.code.toByte(), 'k'.code.toByte()
        )
        val decoded = decodeTextWithBomAndFallback(win1252Bytes)
        assertFalse("Should not contain UTF-8 replacement char", decoded.contains('\uFFFD'))
        assertTrue("Expected é decoded cleanly", decoded.contains('é'))
        assertTrue("Expected em-dash decoded cleanly", decoded.contains('—'))
    }

    @Test
    fun `resolvePdfZoomRenderWidthTier buckets to base and 2048 cap`() {
        assertEquals(1080, resolvePdfZoomRenderWidthTier(1080, 1.0f))
        assertEquals(1080, resolvePdfZoomRenderWidthTier(1080, 1.5f))
        assertEquals(2048, resolvePdfZoomRenderWidthTier(1080, 1.8f))
        assertEquals(2048, resolvePdfZoomRenderWidthTier(1080, 3.2f))
        assertEquals(2048, resolvePdfZoomRenderWidthTier(2500, 1.0f))
        assertEquals(320, resolvePdfZoomRenderWidthTier(100, 1.0f))
    }
}
