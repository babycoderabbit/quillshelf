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

    @Test
    fun `scanFileDirectory prioritizes document folders and skips media folders`() {
        val root = createTempDirectory("quillshelf_media_skip").toFile()
        try {
            // Should be discovered
            File(root, "Documents").mkdirs()
            File(root, "WhatsApp/Media/WhatsApp Documents").mkdirs()
            File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents").mkdirs()
            File(root, "Telegram/Telegram Documents").mkdirs()

            // Should be skipped
            File(root, "DCIM/Camera").mkdirs()
            File(root, "Pictures").mkdirs()
            File(root, "Movies").mkdirs()
            File(root, "Music").mkdirs()
            File(root, "WhatsApp/Media/WhatsApp Images").mkdirs()
            File(root, "WhatsApp/Media/WhatsApp Voice Notes").mkdirs()
            File(root, "Telegram/Telegram Video").mkdirs()

            File(root, "Documents/Guide.pdf").writeText("doc guide")
            File(root, "WhatsApp/Media/WhatsApp Documents/Handout.pdf").writeText("wa handout")
            File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents/Book.epub").writeText("wa11 book")
            File(root, "Telegram/Telegram Documents/Novel.epub").writeText("tg novel")

            File(root, "DCIM/Camera/scan.pdf").writeText("ignored")
            File(root, "Pictures/screenshot.pdf").writeText("ignored")
            File(root, "Movies/trailer.pdf").writeText("ignored")
            File(root, "Music/lyrics.txt").writeText("ignored")
            File(root, "WhatsApp/Media/WhatsApp Images/note.txt").writeText("ignored")
            File(root, "WhatsApp/Media/WhatsApp Voice Notes/meta.txt").writeText("ignored")
            File(root, "Telegram/Telegram Video/info.txt").writeText("ignored")

            val discovered = SafDocumentScannerImpl.scanFileDirectory(root)
            val names = discovered.map { it.displayName }.toSet()

            assertEquals(setOf("Guide.pdf", "Handout.pdf", "Book.epub", "Novel.epub"), names)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `isPathExcluded matches folder segments without hiding similar book titles`() {
        val exclusions = setOf("temp", "WhatsApp")

        assertTrue(SafDocumentScannerImpl.isPathExcluded("temp/draft.pdf", exclusions))
        assertTrue(SafDocumentScannerImpl.isPathExcluded("Download/temp/draft.pdf", exclusions))
        assertTrue(SafDocumentScannerImpl.isPathExcluded("WhatsApp/Media/WhatsApp Documents/a.pdf", exclusions))
        assertFalse(SafDocumentScannerImpl.isPathExcluded("Books/The Tempest.epub", exclusions))
        assertFalse(SafDocumentScannerImpl.isPathExcluded("Documents/Templates Guide.pdf", exclusions))
    }
}
