package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlToBlocksConverterTest {

    @Test
    fun `converts headings, paragraphs, bold, italic, and lists`() {
        val html = """
            <html>
              <head><title>Ignored</title></head>
              <body>
                <h1>Chapter One</h1>
                <p>Hello <b>bold</b> and <i>italic</i> world.</p>
                <ul>
                  <li>First item</li>
                  <li>Second item</li>
                </ul>
                <blockquote>A wise quote.</blockquote>
              </body>
            </html>
        """.trimIndent()

        val blocks = HtmlToBlocksConverter.convert(html)
        assertEquals(5, blocks.size)
        assertEquals(BlockType.HEADING_1, blocks[0].type)
        assertEquals("Chapter One", blocks[0].text)

        assertEquals(BlockType.PARAGRAPH, blocks[1].type)
        assertEquals("Hello bold and italic world.", blocks[1].text)
        assertEquals(TextStyleType.BOLD, blocks[1].spans[0].style)
        assertEquals("bold", blocks[1].text.substring(blocks[1].spans[0].start, blocks[1].spans[0].end))
        assertEquals(TextStyleType.ITALIC, blocks[1].spans[1].style)
        assertEquals("italic", blocks[1].text.substring(blocks[1].spans[1].start, blocks[1].spans[1].end))

        assertEquals(BlockType.LIST_ITEM, blocks[2].type)
        assertEquals("First item", blocks[2].text)
        assertEquals(BlockType.LIST_ITEM, blocks[3].type)
        assertEquals("Second item", blocks[3].text)
        assertEquals(BlockType.BLOCKQUOTE, blocks[4].type)
        assertEquals("A wise quote.", blocks[4].text)
    }
}
