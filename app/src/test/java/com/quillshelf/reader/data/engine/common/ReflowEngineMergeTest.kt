package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflowEngineMergeTest {

    private fun para(
        text: String,
        fontSize: Float = 12f,
        spans: List<TextSpan> = emptyList(),
        offset: Long = 0L
    ) = ReflowBlockResult(
        block = DocumentBlock(
            type = BlockType.PARAGRAPH,
            text = text,
            spans = spans,
            startOffset = offset
        ),
        maxFontSize = fontSize,
        isHeadingStyle = false,
        headingLevel = null,
        pageIndex = 0
    )

    private fun heading(text: String) = ReflowBlockResult(
        block = DocumentBlock(
            type = BlockType.HEADING_1,
            text = text,
            spans = emptyList(),
            startOffset = 0L
        ),
        maxFontSize = 20f,
        isHeadingStyle = true,
        headingLevel = 1,
        pageIndex = 0
    )

    @Test
    fun `merges mid-sentence pdf lines into one paragraph`() {
        val blocks = listOf(
            para("Reality is not always what it"),
            para("seems to be at first glance."),
            para("Another complete paragraph starts here.")
        )

        val merged = ReflowEngine.mergeBrokenPdfParagraphs(blocks)

        assertEquals(2, merged.size)
        assertEquals("Reality is not always what it seems to be at first glance.", merged[0].block.text)
        assertEquals("Another complete paragraph starts here.", merged[1].block.text)
        assertEquals(0L, merged[0].block.startOffset)
        assertEquals(merged[0].block.text.length + 2L, merged[1].block.startOffset)
    }

    @Test
    fun `dehyphenates soft-wrapped word across pdf blocks`() {
        val blocks = listOf(
            para("This is an extraor-", spans = listOf(TextSpan(11, 19, TextStyleType.ITALIC))),
            para("dinary discovery.", spans = listOf(TextSpan(0, 6, TextStyleType.ITALIC)))
        )

        val merged = ReflowEngine.mergeBrokenPdfParagraphs(blocks)

        assertEquals(1, merged.size)
        assertEquals("This is an extraordinary discovery.", merged[0].block.text)
        assertTrue(merged[0].block.spans.any { it.start == 11 && it.end == 18 })
        assertTrue(merged[0].block.spans.any { it.start == 18 && it.end == 24 })
    }

    @Test
    fun `never merges headings or bullet list items`() {
        val blocks = listOf(
            heading("Chapter 1"),
            para("• First bullet item"),
            para("• Second bullet item")
        )

        val merged = ReflowEngine.mergeBrokenPdfParagraphs(blocks)

        assertEquals(3, merged.size)
        assertEquals(BlockType.HEADING_1, merged[0].block.type)
    }
}
