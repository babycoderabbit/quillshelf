package com.quillshelf.reader.data.engine.text

import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownAndPlainTextParserTest {

    @Test
    fun `markdown parser extracts headers, inline formatting, lists, and chapters`() {
        val md = """
            # Introduction
            This is **bold** and *italic* text.
            
            - First bullet
            - Second bullet
            
            ## Deep Dive
            > Quoted line
        """.trimIndent()

        val doc = MarkdownParser.parse(
            bookId = 1L,
            title = "Notes",
            author = null,
            markdown = md
        )

        assertEquals(BookFormat.MD, doc.format)
        assertTrue(doc.hasChapterStructure)
        assertEquals(2, doc.chapters.size)
        assertEquals("Introduction", doc.chapters[0].title)
        assertEquals("Deep Dive", doc.chapters[1].title)

        val introPara = doc.chapters[0].blocks[1]
        assertEquals(BlockType.PARAGRAPH, introPara.type)
        assertEquals("This is bold and italic text.", introPara.text)
        assertEquals(TextStyleType.BOLD, introPara.spans[0].style)
        assertEquals(TextStyleType.ITALIC, introPara.spans[1].style)

        val bullet = doc.chapters[0].blocks[2]
        assertEquals(BlockType.LIST_ITEM, bullet.type)
        assertTrue(bullet.text.startsWith("• "))
    }

    @Test
    fun `plain text parser produces continuous flowing text with no chapter structure`() {
        val txt = """
            First paragraph line one
            line two.

            Second paragraph here.
        """.trimIndent()

        val doc = PlainTextParser.parse(
            bookId = 2L,
            title = "Readme",
            author = null,
            text = txt
        )

        assertEquals(BookFormat.TXT, doc.format)
        assertFalse(doc.hasChapterStructure)
        assertEquals(1, doc.chapters.size)
        assertEquals(2, doc.chapters.first().blocks.size)
        assertEquals("First paragraph line one line two.", doc.chapters.first().blocks[0].text)
        assertEquals("Second paragraph here.", doc.chapters.first().blocks[1].text)
    }
}
