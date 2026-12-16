package com.quillshelf.reader.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookFormatTest {

    @Test
    fun `fromFileName recognizes all supported extensions case-insensitively`() {
        assertEquals(BookFormat.PDF, BookFormat.fromFileName("manual.pdf"))
        assertEquals(BookFormat.EPUB, BookFormat.fromFileName("novel.EPUB"))
        assertEquals(BookFormat.MOBI, BookFormat.fromFileName("archive.Mobi"))
        assertEquals(BookFormat.MD, BookFormat.fromFileName("notes.md"))
        assertEquals(BookFormat.TXT, BookFormat.fromFileName("readme.txt"))
        assertEquals(BookFormat.DOCX, BookFormat.fromFileName("report.DOCX"))
    }

    @Test
    fun `fromFileName rejects unsupported or malformed filenames`() {
        assertNull(BookFormat.fromFileName("image.png"))
        assertNull(BookFormat.fromFileName("no_extension"))
        assertNull(BookFormat.fromFileName(".hidden"))
        assertNull(BookFormat.fromFileName("trailing."))
        assertFalse(BookFormat.isSupportedFileName("music.mp3"))
        assertTrue(BookFormat.isSupportedFileName("essay.md"))
    }

    @Test
    fun `extractTitleFromFileName normalizes underscores and strips extension`() {
        assertEquals(
            "Clean Architecture",
            BookFormat.extractTitleFromFileName("Clean_Architecture.epub")
        )
        assertEquals(
            "Dune",
            BookFormat.extractTitleFromFileName("Dune.pdf")
        )
    }
}
