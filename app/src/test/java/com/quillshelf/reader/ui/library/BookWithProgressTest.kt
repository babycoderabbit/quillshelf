package com.quillshelf.reader.ui.library

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class BookWithProgressTest {

    private fun sampleBook(haveRead: Boolean) = Book(
        id = 1L,
        title = "Sample Book",
        author = "Author",
        filePath = "/storage/emulated/0/Books/sample.epub",
        format = BookFormat.EPUB,
        dateAdded = 1_000L,
        haveRead = haveRead
    )

    @Test
    fun `book marked Have Read always reports 100 percent regardless of stored progress`() {
        val partialProgress = ReadingProgress(
            bookId = 1L,
            textPosition = "offset:42",
            characterOffset = 42L,
            percentageComplete = 0.27f,
            lastReadTimestamp = 2_000L
        )
        val item = BookWithProgress(book = sampleBook(haveRead = true), progress = partialProgress)

        assertEquals(1f, item.progressFraction, 0.0001f)
        assertEquals(100, item.progressPercent)
    }

    @Test
    fun `book not marked Have Read reflects actual stored progress percentage`() {
        val partialProgress = ReadingProgress(
            bookId = 1L,
            textPosition = "offset:42",
            characterOffset = 42L,
            percentageComplete = 0.646f,
            lastReadTimestamp = 2_000L
        )
        val item = BookWithProgress(book = sampleBook(haveRead = false), progress = partialProgress)

        assertEquals(0.646f, item.progressFraction, 0.0001f)
        assertEquals(65, item.progressPercent)
    }
}
