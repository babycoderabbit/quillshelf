package com.quillshelf.reader.data.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsSentenceTokenizerTest {

    @Test
    fun `splits basic sentences accurately with exact offsets`() {
        val text = "Hello world. How are you? I am great!"
        val sentences = TtsSentenceTokenizer.tokenize(text, blockIndex = 2)

        assertEquals(3, sentences.size)
        assertEquals("Hello world.", sentences[0].text)
        assertEquals("How are you?", sentences[1].text)
        assertEquals("I am great!", sentences[2].text)

        sentences.forEachIndexed { idx, sentence ->
            assertEquals(idx, sentence.index)
            assertEquals(2, sentence.blockIndex)
            assertEquals(
                sentence.text,
                text.substring(sentence.startCharInBlock, sentence.endCharInBlock)
            )
        }
    }

    @Test
    fun `does not split on common honorifics and abbreviations`() {
        val text = "Mr. Smith met Mrs. Jones and Dr. Brown with Ms. Lee. " +
            "Prof. Adams, Sr. and Jr. attended e.g. lectures, i.e. seminars, etc. in the U.S. today."
        val sentences = TtsSentenceTokenizer.tokenize(text)

        assertEquals(2, sentences.size)
        assertEquals("Mr. Smith met Mrs. Jones and Dr. Brown with Ms. Lee.", sentences[0].text)
        assertEquals(
            "Prof. Adams, Sr. and Jr. attended e.g. lectures, i.e. seminars, etc. in the U.S. today.",
            sentences[1].text
        )
    }

    @Test
    fun `skips raw http and www urls without breaking sentence`() {
        val text = "Visit https://example.com/path/to/doc.html for details. Also check www.example.org today."
        val sentences = TtsSentenceTokenizer.tokenize(text)

        assertEquals(2, sentences.size)
        assertEquals("Visit for details.", sentences[0].text)
        assertEquals("Also check today.", sentences[1].text)
        assertTrue(text.substring(sentences[0].startCharInBlock, sentences[0].endCharInBlock).startsWith("Visit"))
        assertTrue(text.substring(sentences[1].startCharInBlock, sentences[1].endCharInBlock).endsWith("today."))
    }

    @Test
    fun `handles standalone url only block as empty`() {
        val text = "https://example.com/only-link"
        val sentences = TtsSentenceTokenizer.tokenize(text)

        assertTrue(sentences.isEmpty())
    }

    @Test
    fun `handles decimals and ellipses without false splits`() {
        val text = "Pi is approximately 3.14159 in math. Wait... did you hear that? Yes!"
        val sentences = TtsSentenceTokenizer.tokenize(text)

        assertEquals(3, sentences.size)
        assertEquals("Pi is approximately 3.14159 in math.", sentences[0].text)
        assertEquals("Wait... did you hear that?", sentences[1].text)
        assertEquals("Yes!", sentences[2].text)
    }

    @Test
    fun `keeps closing quotes attached to sentence`() {
        val text = "\"Stay curious,\" she said. \"I will!\""
        val sentences = TtsSentenceTokenizer.tokenize(text)

        assertEquals(2, sentences.size)
        assertEquals("\"Stay curious,\" she said.", sentences[0].text)
        assertEquals("\"I will!\"", sentences[1].text)
    }

    @Test
    fun `tokenizeBlocks tracks continuous indices and pdf pages`() {
        val blocks = listOf(
            "Page one starts here. Second sentence.",
            "   ",
            "Page two begins."
        )
        val sentences = TtsSentenceTokenizer.tokenizeBlocks(
            blocks = blocks,
            pdfPageIndices = listOf(0, 0, 1)
        )

        assertEquals(3, sentences.size)
        assertEquals(0, sentences[0].index)
        assertEquals(0, sentences[0].blockIndex)
        assertEquals(0, sentences[0].pdfPageIndex)

        assertEquals(1, sentences[1].index)
        assertEquals(0, sentences[1].blockIndex)
        assertEquals(0, sentences[1].pdfPageIndex)

        assertEquals(2, sentences[2].index)
        assertEquals(2, sentences[2].blockIndex)
        assertEquals(1, sentences[2].pdfPageIndex)
    }

    @Test
    fun `returns empty for blank or punctuation only input`() {
        assertTrue(TtsSentenceTokenizer.tokenize("").isEmpty())
        assertTrue(TtsSentenceTokenizer.tokenize("   \n\t  ").isEmpty())
        assertTrue(TtsSentenceTokenizer.tokenize("... --- !!!").isEmpty())
    }
}
