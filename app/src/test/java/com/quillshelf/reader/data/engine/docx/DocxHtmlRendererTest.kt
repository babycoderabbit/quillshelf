package com.quillshelf.reader.data.engine.docx

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxHtmlRendererTest {

    @Test
    fun `renderToHtml preserves colors, highlight, table shading, page break, and embedded image`() {
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                        xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
              <w:body>
                <w:p>
                  <w:r>
                    <w:rPr>
                      <w:b/>
                      <w:color w:val="C85A32"/>
                      <w:highlight w:val="yellow"/>
                    </w:rPr>
                    <w:t>Hello Color</w:t>
                  </w:r>
                </w:p>
                <w:p>
                  <w:r><w:br w:type="page"/></w:r>
                </w:p>
                <w:tbl>
                  <w:tr>
                    <w:tc>
                      <w:tcPr>
                        <w:shd w:fill="E6EEFF"/>
                      </w:tcPr>
                      <w:p><w:r><w:t>Shaded Cell</w:t></w:r></w:p>
                    </w:tc>
                  </w:tr>
                </w:tbl>
                <w:p>
                  <w:r>
                    <w:drawing>
                      <wp:inline>
                        <a:graphic>
                          <a:graphicData>
                            <a:blip r:embed="rIdImg1"/>
                          </a:graphicData>
                        </a:graphic>
                      </wp:inline>
                    </w:drawing>
                  </w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val relsXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img1.png"/>
            </Relationships>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(relsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/media/img1.png"))
            zip.write(pngBytes)
            zip.closeEntry()
        }

        val mediaDir = Files.createTempDirectory("quillshelf_docx_test").toFile()
        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
            assertTrue("Expected color #C85A32 in HTML", html.contains("#C85A32", ignoreCase = true))
            assertTrue("Expected yellow highlight #FFFF00 in HTML", html.contains("#FFFF00", ignoreCase = true))
            assertTrue("Expected table cell shading #E6EEFF in HTML", html.contains("#E6EEFF", ignoreCase = true))
            assertTrue("Expected content text", html.contains("Hello Color"))
            assertTrue("Expected shaded cell text", html.contains("Shaded Cell"))
            assertTrue("Expected extracted image file", File(mediaDir, "img1.png").exists() || mediaDir.walkTopDown().any { it.isFile && it.name.endsWith(".png") })
            assertTrue("Expected <img tag", html.contains("<img", ignoreCase = true))
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml applies TableGrid default borders and inherits tblBorders via basedOn`() {
        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="table" w:styleId="BaseTable">
                <w:name w:val="Base Table"/>
                <w:tblPr>
                  <w:tblBorders>
                    <w:top w:val="single" w:sz="8" w:color="334455"/>
                    <w:bottom w:val="none"/>
                  </w:tblBorders>
                </w:tblPr>
                <w:tblStylePr w:type="firstRow">
                  <w:tcPr>
                    <w:shd w:fill="DDEEFF"/>
                  </w:tcPr>
                </w:tblStylePr>
              </w:style>
              <w:style w:type="table" w:styleId="TableGrid">
                <w:name w:val="Table Grid"/>
                <w:basedOn w:val="BaseTable"/>
              </w:style>
            </w:styles>
        """.trimIndent()

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:tbl>
                  <w:tblPr>
                    <w:tblStyle w:val="TableGrid"/>
                  </w:tblPr>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Header A</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Header B</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Cell 1</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Cell 2</w:t></w:r></w:p></w:tc>
                  </w:tr>
                </w:tbl>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/styles.xml"))
            zip.write(stylesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val mediaDir = Files.createTempDirectory("quillshelf_docx_tbl_test").toFile()
        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
            assertTrue("Expected inherited top border #334455", html.contains("#334455", ignoreCase = true))
            assertTrue("Expected default grid border 1px solid #888", html.contains("1px solid #888"))
            assertTrue("Expected explicit bottom none to suppress default border", html.contains("border-bottom:none"))
            assertTrue("Expected inherited firstRow header shading #DDEEFF", html.contains("#DDEEFF", ignoreCase = true))
            assertTrue("Expected left-aligned table cell CSS default", html.contains("td, th { text-align: left; vertical-align: top; }"))
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml uses full-bleed viewport layout and guards 1-page progress and selection bridge`() {
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Single page doc</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val mediaDir = Files.createTempDirectory("quillshelf_docx_layout_test").toFile()
        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
            assertFalse("Expected no gray boxed outer background #E8EBF0", html.contains("#E8EBF0", ignoreCase = true))
            assertFalse("Expected no card box-shadow", html.contains("box-shadow:"))
            assertFalse("Expected no card border-radius", html.contains("border-radius: 4px"))
            assertTrue("Expected full-width page-sheet", html.contains("width: 100%;"))
            assertTrue("Expected 1-page scroll guard (maxScroll <= 1)", html.contains("maxScroll <= 1 || !userScrolled"))
            assertTrue("Expected JS selection bridge", html.contains("onSelectionChanged"))
            assertTrue("Expected JS selection clear helper", html.contains("__quillshelfClearSelection"))
            assertTrue("Expected visualViewport handling in selection bridge", html.contains("window.visualViewport"))
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml purges stale media files on cache rewrite and enforces vMerge across gridSpan`() {
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:tbl>
                  <w:tr>
                    <w:tc>
                      <w:tcPr><w:gridSpan w:val="2"/><w:vMerge w:val="restart"/></w:tcPr>
                      <w:p><w:r><w:t>SpanTop</w:t></w:r></w:p>
                    </w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc>
                      <w:tcPr><w:gridSpan w:val="2"/></w:tcPr>
                      <w:p><w:r><w:t>Interrupt</w:t></w:r></w:p>
                    </w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc>
                      <w:tcPr><w:vMerge/></w:tcPr>
                      <w:p><w:r><w:t>LeftCol</w:t></w:r></w:p>
                    </w:tc>
                    <w:tc>
                      <w:tcPr><w:vMerge/></w:tcPr>
                      <w:p><w:r><w:t>RightCol</w:t></w:r></w:p>
                    </w:tc>
                  </w:tr>
                </w:tbl>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val mediaDir = Files.createTempDirectory("quillshelf_docx_stale_test").toFile()
        try {
            val staleFile = File(mediaDir, "media_stale_old.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
            assertFalse("Stale media file must be purged on rewrite", staleFile.exists())
            assertTrue("Expected Interrupt row", html.contains("Interrupt"))
            assertTrue("RightCol must not be swallowed by cleared spanning vMerge", html.contains("RightCol"))
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `renderToHtml rejects oversized ZIP entry exceeding 10 MB limit`() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            val chunk = ByteArray(1024 * 1024) { 'a'.code.toByte() }
            repeat(11) {
                zip.write(chunk)
            }
            zip.closeEntry()
        }
        val mediaDir = Files.createTempDirectory("quillshelf_docx_bomb_test").toFile()
        try {
            DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
        } finally {
            mediaDir.deleteRecursively()
        }
    }
}
