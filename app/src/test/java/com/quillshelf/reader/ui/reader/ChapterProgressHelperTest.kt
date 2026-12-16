package com.quillshelf.reader.ui.reader

import com.quillshelf.reader.domain.model.document.DocumentChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterProgressHelperTest {

    private val chapters = listOf(
        DocumentChapter("Chapter 1", 0, 0L, 1000L, emptyList()),
        DocumentChapter("Chapter 2", 1, 1000L, 2000L, emptyList()),
        DocumentChapter("Chapter 3", 2, 2000L, 3000L, emptyList())
    )

    @Test
    fun `computes completed, in-progress, and unread chapter statuses`() {
        val result = ChapterProgressHelper.computeChapterProgress(
            chapters = chapters,
            currentOffset = 1500L
        )

        assertEquals(ChapterStatus.COMPLETED, result[0].status)
        assertEquals(100, result[0].progressPercent)

        assertEquals(ChapterStatus.IN_PROGRESS, result[1].status)
        assertEquals(50, result[1].progressPercent)

        assertEquals(ChapterStatus.UNREAD, result[2].status)
        assertEquals(0, result[2].progressPercent)
    }
}
