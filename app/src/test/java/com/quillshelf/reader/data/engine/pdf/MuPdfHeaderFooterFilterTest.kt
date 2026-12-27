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

    @Test
    fun `does not strip repeating headers on 3-page PDFs and tracks top and bottom bands separately`() {
        fun makeBlock(text: String, y0: Float, y1: Float, pageIndex: Int): ExtractedPdfBlock =
            ExtractedPdfBlock(
                bbox = PdfBlockBounds(x0 = 50f, y0 = y0, x1 = 500f, y1 = y1),
                runs = listOf(StyledTextRun(text = text, fontSize = 12f, pageIndex = pageIndex))
            )

        // 3-page PDF: repeated short header must NOT be stripped because pages.size < 4
        val threePages = (0..2).map { idx ->
            ExtractedPdfPage(
                pageIndex = idx,
                pageY0 = 0f,
                pageHeight = 1000f,
                blocks = listOf(
                    makeBlock("Short Table Title", 20f, 50f, idx),
                    makeBlock("Body text on page $idx", 400f, 460f, idx)
                )
            )
        }
        val filteredThree = filterPageNumbersAndRunningHeaders(threePages)
        assertTrue(
            "3-page PDF should preserve repeated header",
            filteredThree.all { page -> page.blocks.any { it.runs.first().text == "Short Table Title" } }
        )

        // 4-page PDF: same label on 1 top + 1 bottom (total 2/4 across bands, but only 1/4 per band)
        val fourPagesSplitBands = listOf(
            ExtractedPdfPage(0, 0f, 1000f, listOf(makeBlock("Shared Label", 20f, 50f, 0), makeBlock("Body 0", 400f, 460f, 0))),
            ExtractedPdfPage(1, 0f, 1000f, listOf(makeBlock("Shared Label", 920f, 960f, 1), makeBlock("Body 1", 400f, 460f, 1))),
            ExtractedPdfPage(2, 0f, 1000f, listOf(makeBlock("Body 2", 400f, 460f, 2))),
            ExtractedPdfPage(3, 0f, 1000f, listOf(makeBlock("Body 3", 400f, 460f, 3)))
        )
        val filteredSplit = filterPageNumbersAndRunningHeaders(fourPagesSplitBands)
        assertTrue(
            "Top/bottom bands tracked separately should keep 1/4 occurrence in each band",
            filteredSplit[0].blocks.any { it.runs.first().text == "Shared Label" } &&
                filteredSplit[1].blocks.any { it.runs.first().text == "Shared Label" }
        )
    }
}
