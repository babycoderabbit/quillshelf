package com.quillshelf.reader.data.engine.pdf

import com.quillshelf.reader.data.engine.common.ReflowBlockResult
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuPdfReflowCleanupTest {

    private fun makeReflowBlock(
        text: String,
        type: BlockType = BlockType.PARAGRAPH,
        fontSize: Float = 12f,
        pageIndex: Int = 0
    ): ReflowBlockResult = ReflowBlockResult(
        block = DocumentBlock(
            type = type,
            text = text,
            startOffset = 0L,
            pdfPageIndex = pageIndex
        ),
        maxFontSize = fontSize,
        isHeadingStyle = type == BlockType.HEADING_1 || type == BlockType.HEADING_2 || type == BlockType.HEADING_3,
        headingLevel = when (type) {
            BlockType.HEADING_1 -> 1
            BlockType.HEADING_2 -> 2
            BlockType.HEADING_3 -> 3
            else -> null
        },
        pageIndex = pageIndex
    )

    @Test
    fun `joins letter-spaced uppercase headings without mid-word breaks`() {
        assertEquals("COURSE MATERIAL", joinLetterSpacedHeadings("C O U R S E   M A T E R I A L"))
        assertEquals("PREFACE", joinLetterSpacedHeadings("P R E F A C E"))
        assertEquals("CHAPTER 1: INTRO", joinLetterSpacedHeadings("C H A P T E R  1 :  I N T R O"))
        assertEquals("Normal sentence with A and I.", joinLetterSpacedHeadings("Normal sentence with A and I."))

        val processed = postProcessPdfReflowBlocks(
            listOf(makeReflowBlock("C O U R S E   M A T E R I A L"))
        )
        assertEquals(1, processed.size)
        assertEquals(BlockType.HEADING_2, processed[0].block.type)
        assertEquals("COURSE MATERIAL", processed[0].block.text)
        assertTrue(processed[0].isHeadingStyle)
    }

    @Test
    fun `cleans TOC dot-leader walls into tidy structured lines`() {
        assertEquals(
            listOf("Chapter 1: Introduction — p. 2"),
            cleanTocDotLeaders("Chapter 1: Introduction ................................. 2")
        )
        assertEquals(
            listOf("Chapter 1 — p. 2", "Chapter 2 — p. 15"),
            cleanTocDotLeaders("Chapter 1 ........ 2 Chapter 2 ........ 15")
        )
        assertEquals(
            listOf("p. 2 — Chapter 1"),
            cleanTocDotLeaders("......... 2 Chapter 1")
        )
        assertTrue(cleanTocDotLeaders("........................").isEmpty())
        assertEquals(
            listOf("Wait... then he left."),
            cleanTocDotLeaders("Wait... then he left.")
        )

        val processed = postProcessPdfReflowBlocks(
            listOf(makeReflowBlock("Chapter 1 ........ 2 Chapter 2 ........ 15"))
        )
        assertEquals(2, processed.size)
        assertEquals(BlockType.LIST_ITEM, processed[0].block.type)
        assertEquals("Chapter 1 — p. 2", processed[0].block.text)
        assertEquals("Chapter 2 — p. 15", processed[1].block.text)
    }

    @Test
    fun `preserves spatial multi-column PDF tables`() {
        fun cell(text: String, x0: Float, y0: Float, x1: Float, y1: Float): ExtractedPdfBlock =
            ExtractedPdfBlock(
                bbox = PdfBlockBounds(x0 = x0, y0 = y0, x1 = x1, y1 = y1),
                runs = listOf(StyledTextRun(text = text, fontSize = 11f, pageIndex = 0))
            )

        val page = ExtractedPdfPage(
            pageIndex = 0,
            pageY0 = 0f,
            pageHeight = 800f,
            blocks = listOf(
                cell("Title before table", 40f, 80f, 300f, 100f),
                cell("Metric", 40f, 140f, 160f, 158f),
                cell("Value", 200f, 140f, 320f, 158f),
                cell("Latency", 40f, 170f, 160f, 188f),
                cell("12 ms", 200f, 170f, 320f, 188f),
                cell("Throughput", 40f, 200f, 160f, 218f),
                cell("450 req/s", 200f, 200f, 320f, 218f),
                cell("Trailing paragraph.", 40f, 260f, 300f, 280f)
            )
        )

        val result = detectSpatialTables(listOf(page))
        assertEquals(1, result.size)
        assertEquals(3, result[0].blocks.size)

        val tableRun = result[0].blocks[1].runs.first()
        assertNotNull(tableRun.tableRows)
        assertEquals(
            listOf(
                listOf("Metric", "Value"),
                listOf("Latency", "12 ms"),
                listOf("Throughput", "450 req/s")
            ),
            tableRun.tableRows
        )
    }

    @Test
    fun `preserves delimited text tables and callout boxes`() {
        val rawTable = """
            | Name | Score |
            | --- | --- |
            | Alice | 95 |
            | Bob | 88 |
        """.trimIndent()

        val rows = detectTextTableRows(rawTable)
        assertNotNull(rows)
        assertEquals(3, rows!!.size)
        assertNull(detectTextTableRows("Just a regular single paragraph with no table."))

        val processed = postProcessPdfReflowBlocks(
            listOf(
                makeReflowBlock(rawTable),
                makeReflowBlock("Note: Remember to save your progress frequently."),
                makeReflowBlock("Warning: This action cannot be undone.")
            )
        )
        assertEquals(3, processed.size)
        assertEquals(BlockType.TABLE, processed[0].block.type)
        assertEquals(3, processed[0].block.tableRows.size)

        assertEquals(BlockType.BLOCKQUOTE, processed[1].block.type)
        assertTrue(processed[1].block.spans.any { it.style == TextStyleType.BOLD && it.start == 0 })

        assertEquals(BlockType.BLOCKQUOTE, processed[2].block.type)
        assertTrue(processed[2].block.spans.any { it.style == TextStyleType.BOLD && it.start == 0 })

        // Verify monotonic startOffset
        assertTrue(processed[1].block.startOffset > processed[0].block.startOffset)
        assertTrue(processed[2].block.startOffset > processed[1].block.startOffset)
    }

    @Test
    fun `callout heuristic avoids over-converting normal prose starting with Example or Summary`() {
        val processed = postProcessPdfReflowBlocks(
            listOf(
                makeReflowBlock("Example: Consider a simple linear equation representing velocity over time."),
                makeReflowBlock("Summary: The chapter concludes with an overview of thermodynamic cycles."),
                makeReflowBlock("💡 Example: A concise symbolic callout remains a blockquote.")
            )
        )
        assertEquals(BlockType.PARAGRAPH, processed[0].block.type)
        assertEquals(BlockType.PARAGRAPH, processed[1].block.type)
        assertEquals(BlockType.BLOCKQUOTE, processed[2].block.type)
    }

    @Test
    fun `detectSpatialTables sorts interleaved blocks by quantized y0 before grouping`() {
        fun cell(text: String, x0: Float, y0: Float, x1: Float, y1: Float): ExtractedPdfBlock =
            ExtractedPdfBlock(
                bbox = PdfBlockBounds(x0 = x0, y0 = y0, x1 = x1, y1 = y1),
                runs = listOf(StyledTextRun(text = text, fontSize = 11f, pageIndex = 0))
            )

        // Interleaved row emission order
        val page = ExtractedPdfPage(
            pageIndex = 0,
            pageY0 = 0f,
            pageHeight = 800f,
            blocks = listOf(
                cell("Metric", 40f, 140f, 160f, 158f),
                cell("Latency", 40f, 170f, 160f, 188f),
                cell("Value", 200f, 141f, 320f, 159f),
                cell("12 ms", 200f, 171f, 320f, 189f)
            )
        )

        val result = detectSpatialTables(listOf(page))
        assertEquals(1, result[0].blocks.size)
        val tableRun = result[0].blocks[0].runs.first()
        assertEquals(
            listOf(
                listOf("Metric", "Value"),
                listOf("Latency", "12 ms")
            ),
            tableRun.tableRows
        )
    }
}
