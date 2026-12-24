package com.quillshelf.reader.data.local.database

import com.quillshelf.reader.data.saf.ContentHashCalculator
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempFile

class SchemaAndMigrationHelpersTest {

    @Test
    fun `normalizeFileUriToAbsolutePath converts file URIs and preserves content URIs`() {
        assertEquals(
            "/storage/emulated/0/Books/My Book.epub",
            Migrations.normalizeFileUriToAbsolutePath("file:/storage/emulated/0/Books/My%20Book.epub")
        )
        assertEquals(
            "/storage/emulated/0/Books/Plain.pdf",
            Migrations.normalizeFileUriToAbsolutePath("/storage/emulated/0/Books/Plain.pdf")
        )
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3ABooks/document/primary%3ABooks%2Fa.epub",
            Migrations.normalizeFileUriToAbsolutePath(
                "content://com.android.externalstorage.documents/tree/primary%3ABooks/document/primary%3ABooks%2Fa.epub"
            )
        )
    }

    @Test
    fun `book supports independent toRead and haveRead booleans and titleOverride`() {
        val book = Book(
            id = 1L,
            title = "Original_Title",
            author = "Author Name",
            filePath = "/storage/emulated/0/Books/Original_Title.epub",
            format = BookFormat.EPUB,
            dateAdded = 100L,
            isFavorite = true,
            toRead = true,
            haveRead = true,
            series = "Chronicles",
            titleOverride = "Custom Title"
        )

        assertTrue(book.isFavorite)
        assertTrue(book.toRead)
        assertTrue(book.haveRead)
        assertEquals("Custom Title", book.displayTitle)
        assertEquals("Original_Title", book.copy(titleOverride = "   ").displayTitle)
    }

    @Test
    fun `ContentHashCalculator produces deterministic SHA-256 hex digest`() {
        val f1: File = createTempFile("hash1", ".txt").toFile()
        val f2: File = createTempFile("hash2", ".txt").toFile()
        val f3: File = createTempFile("hash3", ".txt").toFile()
        try {
            f1.writeText("same content")
            f2.writeText("same content")
            f3.writeText("different content")

            val h1 = ContentHashCalculator.computeSha256(f1)
            val h2 = ContentHashCalculator.computeSha256(f2)
            val h3 = ContentHashCalculator.computeSha256(f3)

            assertEquals(h1, h2)
            assertNotEquals(h1, h3)
            assertEquals(64, h1?.length)
        } finally {
            f1.delete()
            f2.delete()
            f3.delete()
        }
    }

    @Test
    fun `ContentHashCalculator fast partial hash handles large files deterministically`() {
        val f1: File = createTempFile("large1", ".pdf").toFile()
        val f2: File = createTempFile("large2", ".pdf").toFile()
        val f3: File = createTempFile("large3", ".pdf").toFile()
        try {
            val base = ByteArray(400 * 1024) { (it % 251).toByte() }
            val modifiedEnd = base.copyOf().also { it[it.lastIndex] = (it[it.lastIndex] + 1).toByte() }

            f1.writeBytes(base)
            f2.writeBytes(base)
            f3.writeBytes(modifiedEnd)

            val h1 = ContentHashCalculator.computeSha256(f1)
            val h2 = ContentHashCalculator.computeSha256(f2)
            val h3 = ContentHashCalculator.computeSha256(f3)

            assertEquals(h1, h2)
            assertNotEquals(h1, h3)
            assertEquals(64, h1?.length)
        } finally {
            f1.delete()
            f2.delete()
            f3.delete()
        }
    }
}
