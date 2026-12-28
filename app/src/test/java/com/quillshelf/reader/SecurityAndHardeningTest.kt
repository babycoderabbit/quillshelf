package com.quillshelf.reader

import com.quillshelf.reader.data.engine.docx.DocxHtmlRenderer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.SAXException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SecurityAndHardeningTest {

    private fun buildDocxZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun minimalDocumentXml(bodyXml: String): ByteArray = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <w:body>
            __BODY__
          </w:body>
        </w:document>
    """.trimIndent().replace("__BODY__", bodyXml).toByteArray(Charsets.UTF_8)

    @Test
    fun `renderToHtml blocks Zip-Slip traversal and double-dot media entries`() {
        val parentDir = Files.createTempDirectory("quillshelf_zipslip_parent").toFile()
        val mediaDir = File(parentDir, "cache").apply { mkdirs() }
        val payload = byteArrayOf(1, 2, 3, 4)

        val zipBytes = buildDocxZip(
            mapOf(
                "word/document.xml" to minimalDocumentXml("<w:p><w:r><w:t>Safe doc</w:t></w:r></w:p>"),
                "word/media/../../escape.png" to payload,
                "word/media/..\\..\\win_escape.png" to payload,
                "word/media/..hidden.png" to payload
            )
        )

        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(zipBytes), mediaDir)
            assertTrue(html.contains("Safe doc"))
            assertFalse("Must not escape via POSIX ../", File(parentDir, "escape.png").exists())
            assertFalse("Must not escape via backslash ..\\", File(parentDir, "win_escape.png").exists())
            assertFalse(
                "Must not extract filenames containing ..",
                mediaDir.walkTopDown().any { it.isFile && it.name.contains("hidden") }
            )
            val canonicalRoot = mediaDir.canonicalPath
            assertTrue(
                "All extracted files must remain inside mediaDir",
                parentDir.walkTopDown().filter { it.isFile }.all { it.canonicalPath.startsWith(canonicalRoot) }
            )
        } finally {
            parentDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml rejects XXE DOCTYPE entity declaration`() {
        val xxeXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [
              <!ENTITY xxe SYSTEM "file:///etc/passwd">
            ]>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>&xxe;</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val zipBytes = buildDocxZip(mapOf("word/document.xml" to xxeXml))
        val mediaDir = Files.createTempDirectory("quillshelf_xxe_test").toFile()
        try {
            var thrown: Throwable? = null
            try {
                DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(zipBytes), mediaDir)
            } catch (t: Throwable) {
                thrown = t
            }
            assertTrue(
                "Expected SAXException rejecting DOCTYPE/XXE, got $thrown",
                thrown is SAXException
            )
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `renderToHtml rejects oversized ZIP entry exceeding MAX_ZIP_ENTRY_BYTES`() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            val chunk = ByteArray(1024 * 1024) { 'x'.code.toByte() }
            val mbOverLimit = (DocxHtmlRenderer.MAX_ZIP_ENTRY_BYTES / (1024L * 1024L)).toInt() + 1
            repeat(mbOverLimit) {
                zip.write(chunk)
            }
            zip.closeEntry()
        }

        val mediaDir = Files.createTempDirectory("quillshelf_oversized_test").toFile()
        try {
            DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(baos.toByteArray()), mediaDir)
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml escapes HTML special characters and rejects unsafe hyperlink schemes`() {
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rUnsafe" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="javascript:alert(1)" TargetMode="External"/>
              <Relationship Id="rSafe" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="https://example.com/?a=1&amp;b=2" TargetMode="External"/>
            </Relationships>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val bodyXml = """
            <w:p>
              <w:r>
                <w:t>&lt;script&gt;alert('xss')&lt;/script&gt; &amp; "quoted"</w:t>
              </w:r>
            </w:p>
            <w:p>
              <w:hyperlink r:id="rUnsafe"><w:r><w:t>BadLink</w:t></w:r></w:hyperlink>
              <w:hyperlink r:id="rSafe"><w:r><w:t>GoodLink</w:t></w:r></w:hyperlink>
            </w:p>
        """.trimIndent()

        val zipBytes = buildDocxZip(
            mapOf(
                "word/document.xml" to minimalDocumentXml(bodyXml),
                "word/_rels/document.xml.rels" to relsXml
            )
        )

        val mediaDir = Files.createTempDirectory("quillshelf_escape_test").toFile()
        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(zipBytes), mediaDir)
            assertFalse("Injected script tag must not appear unescaped", html.contains("<script>alert('xss')</script>"))
            assertTrue(
                "Expected escaped script text",
                html.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt; &amp; &quot;quoted&quot;")
            )
            assertFalse("javascript: href must be dropped", html.contains("javascript:alert(1)"))
            assertTrue("Unlinked text should still be preserved", html.contains("BadLink"))
            assertTrue(
                "Safe https href should be preserved and attribute-escaped",
                html.contains("href=\"https://example.com/?a=1&amp;b=2\"")
            )
        } finally {
            mediaDir.deleteRecursively()
        }
    }

    @Test
    fun `renderToHtml renders table grid borders, colspan, and rowspan`() {
        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="table" w:styleId="TableGrid">
                <w:name w:val="Table Grid"/>
              </w:style>
            </w:styles>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val bodyXml = """
            <w:tbl>
              <w:tblPr>
                <w:tblStyle w:val="TableGrid"/>
              </w:tblPr>
              <w:tr>
                <w:tc>
                  <w:tcPr><w:gridSpan w:val="2"/></w:tcPr>
                  <w:p><w:r><w:t>Banner</w:t></w:r></w:p>
                </w:tc>
              </w:tr>
              <w:tr>
                <w:tc>
                  <w:tcPr><w:vMerge w:val="restart"/></w:tcPr>
                  <w:p><w:r><w:t>RowAnchor</w:t></w:r></w:p>
                </w:tc>
                <w:tc>
                  <w:p><w:r><w:t>CellTopRight</w:t></w:r></w:p>
                </w:tc>
              </w:tr>
              <w:tr>
                <w:tc>
                  <w:tcPr><w:vMerge/></w:tcPr>
                  <w:p><w:r><w:t>Skipped</w:t></w:r></w:p>
                </w:tc>
                <w:tc>
                  <w:p><w:r><w:t>CellBottomRight</w:t></w:r></w:p>
                </w:tc>
              </w:tr>
            </w:tbl>
        """.trimIndent()

        val zipBytes = buildDocxZip(
            mapOf(
                "word/document.xml" to minimalDocumentXml(bodyXml),
                "word/styles.xml" to stylesXml
            )
        )

        val mediaDir = Files.createTempDirectory("quillshelf_table_grid_test").toFile()
        try {
            val html = DocxHtmlRenderer.renderToHtml(ByteArrayInputStream(zipBytes), mediaDir)
            assertTrue("Expected default grid border", html.contains("1px solid #888"))
            assertTrue("Expected colspan=2 for gridSpan", html.contains("colspan=\"2\""))
            assertTrue("Expected rowspan=2 for vMerge", html.contains("rowspan=\"2\""))
            assertTrue(html.contains("Banner"))
            assertTrue(html.contains("RowAnchor"))
            assertTrue(html.contains("CellTopRight"))
            assertTrue(html.contains("CellBottomRight"))
            assertFalse("Continued vMerge cell should be skipped", html.contains("Skipped"))
        } finally {
            mediaDir.deleteRecursively()
        }
    }
}
