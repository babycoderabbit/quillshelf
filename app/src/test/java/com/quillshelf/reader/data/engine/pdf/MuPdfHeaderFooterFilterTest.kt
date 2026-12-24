package com.quillshelf.reader.data.engine.pdf

import com.quillshelf.reader.data.engine.common.StyledTextRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuPdfHeaderFooterFilterTest {

    @Test
    fun `drops margin page numbers and repeating headers while keeping body numbers`() {
        fun makeBlock(text: String, y0: Float, y1: Float, pageIndex: Int): ExtractedPdfBlock =
            ExtractedPdfBlock(
                bbox = PdfBlockBounds(x0 = 50f, y0 = y0, x1 = 500f, y1 = y1),
                runs = listOf(StyledTextRun(text = text, fontSize = 12f, pageIndex = pageIndex))
            )

        val pages = listOf(
            ExtractedPdfPage(
                pageIndex = 0,
                pageY0 = 0f,
                pageHeight = 1000f,
                blocks = listOf(
                    makeBlock("Chapter Header Title", 20f, 50f, 0),
                    makeBlock("8", 300f, 340f, 0),
                    makeBlock("Real paragraph with number 8 inside.", 400f, 460f, 0),
                    makeBlock("8", 920f, 960f, 0)
                )
            ),
            ExtractedPdfPage(
                pageIndex = 1,
                pageY0 = 0f,
                pageHeight = 1000f,
                blocks = listOf(
                    makeBlock("Chapter Header Title", 20f, 50f, 1),
                    makeBlock("Second page body paragraph.", 300f, 360f, 1),
                    makeBlock("- 12 -", 920f, 960f, 1)
                )
            ),
            ExtractedPdfPage(
                pageIndex = 2,
                pageY0 = 0f,
                pageHeight = 1000f,
                blocks = listOf(
                    makeBlock("Chapter Header Title", 20f, 50f, 2),
                    makeBlock("Third page body paragraph.", 300f, 360f, 2),
                    makeBlock("Page 4 of 10", 920f, 960f, 2)
                )
            ),
            ExtractedPdfPage(
                pageIndex = 3,
                pageY0 = 0f,
                pageHeight = 1000f,
                blocks = listOf(
                    makeBlock("Chapter Header Title", 20f, 50f, 3),
                    makeBlock("Fourth page body paragraph.", 300f, 360f, 3),
                    makeBlock("iv", 920f, 960f, 3)
                )
            )
        )

        val filtered = filterPageNumbersAndRunningHeaders(pages)
        assertEquals(4, filtered.size)

        val allTexts = filtered.flatMap { p -> p.blocks.map { b -> b.runs.joinToString("") { it.text } } }
        assertFalse("Running header should be removed", allTexts.contains("Chapter Header Title"))
        assertFalse("Margin '- 12 -' should be removed", allTexts.contains("- 12 -"))
        assertFalse("Margin 'Page 4 of 10' should be removed", allTexts.contains("Page 4 of 10"))
        assertFalse("Margin 'iv' should be removed", allTexts.contains("iv"))
        assertTrue("Body '8' must be preserved", filtered[0].blocks.any { it.runs.first().text == "8" })
        assertTrue("Body paragraph must be preserved", allTexts.contains("Real paragraph with number 8 inside."))
        assertEquals("Only 2 body blocks should remain on page 0", 2, filtered[0].blocks.size)
    }
}
