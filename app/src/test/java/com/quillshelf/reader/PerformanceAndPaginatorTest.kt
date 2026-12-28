package com.quillshelf.reader

import com.quillshelf.reader.data.engine.text.decodeTextWithBomAndFallback
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType
import com.quillshelf.reader.ui.reader.ReaderBlockItem
import com.quillshelf.reader.ui.reader.ReaderPaginator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceAndPaginatorTest {

    private fun makeParagraphItem(
        id: Int,
        text: String,
        startOffset: Long,
        spans: List<TextSpan> = emptyList()
    ): ReaderBlockItem = ReaderBlockItem(
        id = id,
        chapterIndex = id / 100,
        block = DocumentBlock(
            type = BlockType.PARAGRAPH,
            text = text,
            spans = spans,
            startOffset = startOffset
        )
    )

    @Test
    fun `paginate handles 3000-block synthetic book with monotonic offsets and accurate binary search`() {
        val blockCount = 3000
        var offset = 0L
        val blocks = ArrayList<ReaderBlockItem>(blockCount)
        for (i in 0 until blockCount) {
            val text = "Block $i contains deterministic prose for pagination verification. ".repeat((i % 3) + 1).trim()
            blocks.add(makeParagraphItem(id = i, text = text, startOffset = offset))
            offset += text.length + 2L
        }

        val pages = ReaderPaginator.paginate(
            blocks = blocks,
            fontSizeSp = 17f,
            pageMarginDp = 20,
            isLandscape = false,
            viewportWidthDp = 412f,
            viewportHeightDp = 820f,
            fontFamily = ReaderFontFamily.SERIF
        )

        assertTrue("Expected multiple pages for 3,000 blocks", pages.size > 10)
        assertTrue(
            "Total paginated block entries should be at least input block count",
            pages.sumOf { it.blocks.size } >= blockCount
        )

        for (i in pages.indices) {
            val page = pages[i]
            assertEquals("Page index should be sequential", i, page.pageIndex)
            assertTrue("Each page must be non-empty", page.blocks.isNotEmpty())
            assertTrue(
                "Page $i startOffset (${page.startOffset}) must be <= endOffset (${page.endOffset})",
                page.startOffset <= page.endOffset
            )
            if (i > 0) {
                assertTrue(
                    "Page startOffset must be monotonic: prev=${pages[i - 1].startOffset}, curr=${page.startOffset}",
                    page.startOffset >= pages[i - 1].startOffset
                )
            }
        }

        // Verify binary-search pageIndexForOffset across every page
        assertEquals(0, ReaderPaginator.pageIndexForOffset(pages, -100L))
        assertEquals(0, ReaderPaginator.pageIndexForOffset(pages, 0L))
        for (page in pages) {
            assertEquals(
                "pageIndexForOffset mismatch at startOffset=${page.startOffset}",
                page.pageIndex,
                ReaderPaginator.pageIndexForOffset(pages, page.startOffset)
            )
            val midpoint = page.startOffset + (page.endOffset - page.startOffset) / 2L
            assertEquals(
                "pageIndexForOffset mismatch at midpoint=$midpoint",
                page.pageIndex,
                ReaderPaginator.pageIndexForOffset(pages, midpoint)
            )
        }
        assertEquals(pages.lastIndex, ReaderPaginator.pageIndexForOffset(pages, Long.MAX_VALUE))
        assertEquals(0, ReaderPaginator.pageIndexForOffset(emptyList(), 42L))
    }

    @Test
    fun `paginate splits oversized paragraph block while preserving non-splittable blocks`() {
        val sentence = "Oversized paragraph content designed to exceed a single page budget. "
        val longText = sentence.repeat(80)
        val oversizedParagraph = makeParagraphItem(
            id = 1,
            text = longText,
            startOffset = 50L,
            spans = listOf(
                TextSpan(start = 5, end = 20, style = TextStyleType.BOLD),
                TextSpan(start = longText.length - 25, end = longText.length - 5, style = TextStyleType.ITALIC)
            )
        )
        val longImage = ReaderBlockItem(
            id = 2,
            chapterIndex = 0,
            block = DocumentBlock(
                type = BlockType.IMAGE,
                text = "i".repeat(5000),
                startOffset = 50L + longText.length + 10L
            )
        )
        val longTable = ReaderBlockItem(
            id = 3,
            chapterIndex = 0,
            block = DocumentBlock(
                type = BlockType.TABLE,
                text = "t".repeat(5000),
                startOffset = 50L + longText.length + 5020L,
                tableRows = List(4) { listOf("A", "B") }
            )
        )

        val pages = ReaderPaginator.paginate(
            blocks = listOf(oversizedParagraph, longImage, longTable),
            fontSizeSp = 18f,
            pageMarginDp = 24,
            isLandscape = false,
            viewportWidthDp = 360f,
            viewportHeightDp = 640f
        )

        val paragraphChunks = pages.flatMap { it.blocks }.filter { it.id == 1 }
        val imageChunks = pages.flatMap { it.blocks }.filter { it.id == 2 }
        val tableChunks = pages.flatMap { it.blocks }.filter { it.id == 3 }

        assertTrue("Expected oversized paragraph to split into multiple chunks", paragraphChunks.size > 1)
        assertEquals("IMAGE block must not be split", 1, imageChunks.size)
        assertEquals("TABLE block must not be split", 1, tableChunks.size)

        for (i in 1 until paragraphChunks.size) {
            assertTrue(
                "Split chunk offsets must be strictly increasing",
                paragraphChunks[i].block.startOffset > paragraphChunks[i - 1].block.startOffset
            )
        }
        assertTrue(paragraphChunks.first().block.spans.any { it.style == TextStyleType.BOLD })
        assertTrue(paragraphChunks.last().block.spans.any { it.style == TextStyleType.ITALIC })
    }

    @Test
    fun `decodeTextWithBomAndFallback decodes UTF-8 variants and empty input`() {
        assertEquals("", decodeTextWithBomAndFallback(ByteArray(0)))

        val plainUtf8 = "Hello, naïve world — π ≈ 3.14".toByteArray(Charsets.UTF_8)
        assertEquals("Hello, naïve world — π ≈ 3.14", decodeTextWithBomAndFallback(plainUtf8))

        val utf8WithBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "BOM stripped".toByteArray(Charsets.UTF_8)
        val decodedBom = decodeTextWithBomAndFallback(utf8WithBom)
        assertEquals("BOM stripped", decodedBom)
        assertFalse(decodedBom.startsWith('\uFEFF'))

        val utf16LeWithBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "UTF16LE".toByteArray(Charsets.UTF_16LE)
        assertEquals("UTF16LE", decodeTextWithBomAndFallback(utf16LeWithBom))

        val utf16BeWithBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) +
            "UTF16BE".toByteArray(Charsets.UTF_16BE)
        assertEquals("UTF16BE", decodeTextWithBomAndFallback(utf16BeWithBom))
    }

    @Test
    fun `decodeTextWithBomAndFallback falls back to Windows-1252 on invalid UTF-8 bytes`() {
        // "café — €" in Windows-1252: 0xE9 = é, 0x97 = —, 0x80 = €
        val win1252Bytes = byteArrayOf(
            'c'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte(),
            ' '.code.toByte(), 0x97.toByte(), ' '.code.toByte(), 0x80.toByte()
        )
        val decoded = decodeTextWithBomAndFallback(win1252Bytes)
        assertFalse("Fallback must not leave replacement char", decoded.contains('\uFFFD'))
        assertEquals("café — €", decoded)
    }
}
