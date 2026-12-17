package com.quillshelf.reader.data.saf

import com.quillshelf.reader.domain.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class FullDeviceScannerTest {

    @Test
    fun `scanFileDirectory emits plain absolute paths and SHA-256 content hashes`() {
        val root = createTempDirectory("quillshelf_device_scan").toFile()
        try {
            File(root, "Books/SciFi").mkdirs()
            File(root, "Downloads").mkdirs()
            File(root, ".hidden").mkdirs()
            File(root, "Android/data/com.example").mkdirs()

            File(root, "Books/SciFi/Dune.epub").writeText("epub")
            File(root, "Books/SciFi/Manual.pdf").writeText("pdf")
            File(root, "Downloads/Notes.md").writeText("md")
            File(root, "Downloads/Guide.docx").writeText("docx")
            File(root, "Downloads/ReadMe.txt").writeText("txt")
            File(root, "Downloads/Legacy.mobi").writeText("mobi")
            File(root, "Downloads/photo.jpg").writeText("ignored")
            File(root, ".hidden/Secret.epub").writeText("ignored")
            File(root, "Android/data/com.example/Cached.pdf").writeText("ignored")

            val discovered = SafDocumentScannerImpl.scanFileDirectory(root)
            assertEquals(6, discovered.size)

            val formats = discovered.map { it.format }.toSet()
            assertEquals(BookFormat.entries.toSet(), formats)
            assertTrue(discovered.all { !it.documentUri.startsWith("file:") })
            assertTrue(discovered.all { File(it.documentUri).exists() })
            assertTrue(discovered.all { !it.contentHash.isNullOrBlank() && it.contentHash!!.length == 64 })
            assertNotNull(discovered.first().contentHash)
            assertFalse(discovered.any { it.relativePath.contains(".hidden") })
        } finally {
            root.deleteRecursively()
        }
    }
}
