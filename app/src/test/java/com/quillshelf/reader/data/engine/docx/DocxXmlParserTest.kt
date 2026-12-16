package com.quillshelf.reader.data.engine.docx

import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxXmlParserTest {

    @Test
    fun `parses docx zip xml with headings, bold, italic, and chapter detection`() {
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:rPr><w:sz w:val="36"/></w:rPr><w:t>Chapter 1: Dawn</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:rPr><w:sz w:val="24"/></w:rPr><w:t>Hello </w:t></w:r>
                  <w:r><w:rPr><w:b/><w:sz w:val="24"/></w:rPr><w:t>bold</w:t></w:r>
                  <w:r><w:rPr><w:sz w:val="24"/></w:rPr><w:t> and </w:t></w:r>
                  <w:r><w:rPr><w:i/><w:sz w:val="24"/></w:rPr><w:t>italic</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:rPr><w:sz w:val="36"/></w:rPr><w:t>Chapter 2: Noon</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:rPr><w:sz w:val="24"/></w:rPr><w:t>Second chapter body.</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry("word/document.xml"))
                zip.write(documentXml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            baos.toByteArray()
        }

        val doc = DocxXmlParser.parse(
            bookId = 10L,
            title = "Sample Docx",
            author = "Tester",
            inputStream = ByteArrayInputStream(zipBytes)
        )

        assertEquals(BookFormat.DOCX, doc.format)
        assertEquals(2, doc.chapters.size)
        assertEquals("Chapter 1: Dawn", doc.chapters[0].title)
        assertEquals("Chapter 2: Noon", doc.chapters[1].title)

        val firstHeading = doc.chapters[0].blocks[0]
        assertEquals(BlockType.HEADING_1, firstHeading.type)

        val bodyBlock = doc.chapters[0].blocks[1]
        assertEquals("Hello bold and italic", bodyBlock.text)
        assertEquals(TextStyleType.BOLD, bodyBlock.spans[0].style)
        assertEquals("bold", bodyBlock.text.substring(bodyBlock.spans[0].start, bodyBlock.spans[0].end))
        assertEquals(TextStyleType.ITALIC, bodyBlock.spans[1].style)
        assertEquals("italic", bodyBlock.text.substring(bodyBlock.spans[1].start, bodyBlock.spans[1].end))
    }
}
