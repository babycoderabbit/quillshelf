package com.quillshelf.reader

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.DocumentChapter
import com.quillshelf.reader.ui.library.BookWithProgress
import com.quillshelf.reader.ui.reader.ChapterProgressHelper
import com.quillshelf.reader.ui.reader.ChapterStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderProgressAndSelectionTest {

    private fun sampleBook(id: Long = 1L, haveRead: Boolean = false): Book = Book(
        id = id,
        title = "Sample Book $id",
        author = "Author",
        filePath = "/books/sample_$id.epub",
        format = BookFormat.EPUB,
        dateAdded = 1_700_000_000_000L,
        haveRead = haveRead
    )

    private fun sampleProgress(
        bookId: Long = 1L,
        characterOffset: Long = 0L,
        percentageComplete: Float = 0f
    ): ReadingProgress = ReadingProgress(
        bookId = bookId,
        textPosition = "pos:$characterOffset",
        characterOffset = characterOffset,
        percentageComplete = percentageComplete,
        lastReadTimestamp = 1_700_000_100_000L
    )

    @Test
    fun `BookWithProgress treats null progress and unread book as not started`() {
        val item = BookWithProgress(book = sampleBook(haveRead = false), progress = null)

        assertEquals(0f, item.progressFraction, 0.0001f)
        assertEquals(0, item.progressPercent)
        assertFalse(item.isCompleted)
        assertFalse(item.isInProgress)
        assertFalse(item.isStarted)
    }

    @Test
    fun `BookWithProgress treats haveRead book as completed even without progress`() {
        val item = BookWithProgress(book = sampleBook(haveRead = true), progress = null)

        assertEquals(1f, item.progressFraction, 0.0001f)
        assertEquals(100, item.progressPercent)
        assertTrue(item.isCompleted)
        assertFalse(item.isInProgress)
        assertTrue(item.isStarted)
    }

    @Test
    fun `BookWithProgress completed threshold boundary at 0_995f`() {
        val justBelow = BookWithProgress(
            book = sampleBook(haveRead = false),
            progress = sampleProgress(characterOffset = 994L, percentageComplete = 0.9949f)
        )
        val atThreshold = BookWithProgress(
            book = sampleBook(haveRead = false),
            progress = sampleProgress(characterOffset = 995L, percentageComplete = BookWithProgress.COMPLETED_PROGRESS_THRESHOLD)
        )
        val aboveOne = BookWithProgress(
            book = sampleBook(haveRead = false),
            progress = sampleProgress(characterOffset = 1200L, percentageComplete = 1.25f)
        )

        assertEquals(0.995f, BookWithProgress.COMPLETED_PROGRESS_THRESHOLD, 0.00001f)

        assertFalse(justBelow.isCompleted)
        assertTrue(justBelow.isInProgress)
        assertTrue(justBelow.isStarted)
        assertEquals(99, justBelow.progressPercent)

        assertTrue(atThreshold.isCompleted)
        assertFalse(atThreshold.isInProgress)
        assertTrue(atThreshold.isStarted)
        assertEquals(100, atThreshold.progressPercent)

        assertTrue(aboveOne.isCompleted)
        assertFalse(aboveOne.isInProgress)
        assertTrue(aboveOne.isStarted)
        assertEquals(1f, aboveOne.progressFraction, 0.0001f)
        assertEquals(100, aboveOne.progressPercent)
    }

    @Test
    fun `BookWithProgress inProgress and started boundaries`() {
        val zeroEverything = BookWithProgress(
            book = sampleBook(),
            progress = sampleProgress(characterOffset = 0L, percentageComplete = 0f)
        )
        val offsetOnly = BookWithProgress(
            book = sampleBook(),
            progress = sampleProgress(characterOffset = 1L, percentageComplete = 0f)
        )
        val percentageOnly = BookWithProgress(
            book = sampleBook(),
            progress = sampleProgress(characterOffset = 0L, percentageComplete = 0.001f)
        )
        val negativePercentage = BookWithProgress(
            book = sampleBook(),
            progress = sampleProgress(characterOffset = 0L, percentageComplete = -0.25f)
        )

        assertFalse(zeroEverything.isInProgress)
        assertFalse(zeroEverything.isStarted)

        assertTrue(offsetOnly.isInProgress)
        assertTrue(offsetOnly.isStarted)
        assertFalse(offsetOnly.isCompleted)

        assertTrue(percentageOnly.isInProgress)
        assertTrue(percentageOnly.isStarted)
        assertFalse(percentageOnly.isCompleted)

        assertEquals(0f, negativePercentage.progressFraction, 0.0001f)
        assertEquals(0, negativePercentage.progressPercent)
        assertFalse(negativePercentage.isInProgress)
        assertFalse(negativePercentage.isStarted)
        assertFalse(negativePercentage.isCompleted)
    }

    @Test
    fun `BookWithProgress rounds progressPercent accurately`() {
        val down = BookWithProgress(sampleBook(), sampleProgress(characterOffset = 10L, percentageComplete = 0.124f))
        val up = BookWithProgress(sampleBook(), sampleProgress(characterOffset = 10L, percentageComplete = 0.126f))
        val half = BookWithProgress(sampleBook(), sampleProgress(characterOffset = 10L, percentageComplete = 0.505f))

        assertEquals(12, down.progressPercent)
        assertEquals(13, up.progressPercent)
        assertEquals(51, half.progressPercent)
    }

    @Test
    fun `ChapterProgressHelper page progress fraction and rounding`() {
        assertEquals(1f, ChapterProgressHelper.computePageProgressFraction(0, 0), 0.0001f)
        assertEquals(100, ChapterProgressHelper.computePageProgressPercent(0, 1))

        assertEquals(0, ChapterProgressHelper.computePageProgressPercent(-3, 5))
        assertEquals(0, ChapterProgressHelper.computePageProgressPercent(0, 5))
        assertEquals(25, ChapterProgressHelper.computePageProgressPercent(1, 5))
        assertEquals(50, ChapterProgressHelper.computePageProgressPercent(2, 5))
        assertEquals(75, ChapterProgressHelper.computePageProgressPercent(3, 5))
        assertEquals(100, ChapterProgressHelper.computePageProgressPercent(4, 5))
        assertEquals(100, ChapterProgressHelper.computePageProgressPercent(99, 5))

        // 1/3 -> 33.33% rounds to 33, 2/3 -> 66.66% rounds to 67
        assertEquals(33, ChapterProgressHelper.computePageProgressPercent(1, 4))
        assertEquals(67, ChapterProgressHelper.computePageProgressPercent(2, 4))
    }

    @Test
    fun `ChapterProgressHelper computeChapterProgress handles rounding and boundaries`() {
        val chapters = listOf(
            DocumentChapter("One", 0, startOffset = 0L, endOffset = 300L, blocks = emptyList()),
            DocumentChapter("Two", 1, startOffset = 300L, endOffset = 600L, blocks = emptyList()),
            DocumentChapter("Empty", 2, startOffset = 600L, endOffset = 600L, blocks = emptyList())
        )

        val atStart = ChapterProgressHelper.computeChapterProgress(chapters, 0L)
        assertEquals(ChapterStatus.IN_PROGRESS, atStart[0].status)
        assertEquals(1, atStart[0].progressPercent)
        assertEquals(ChapterStatus.UNREAD, atStart[1].status)
        assertEquals(0, atStart[1].progressPercent)

        val atOneThird = ChapterProgressHelper.computeChapterProgress(chapters, 100L)
        assertEquals(ChapterStatus.IN_PROGRESS, atOneThird[0].status)
        assertEquals(33, atOneThird[0].progressPercent)

        val atTwoThirds = ChapterProgressHelper.computeChapterProgress(chapters, 200L)
        assertEquals(ChapterStatus.IN_PROGRESS, atTwoThirds[0].status)
        assertEquals(67, atTwoThirds[0].progressPercent)

        val nearEnd = ChapterProgressHelper.computeChapterProgress(chapters, 299L)
        assertEquals(ChapterStatus.IN_PROGRESS, nearEnd[0].status)
        assertEquals(99, nearEnd[0].progressPercent)

        val atBoundary = ChapterProgressHelper.computeChapterProgress(chapters, 300L)
        assertEquals(ChapterStatus.COMPLETED, atBoundary[0].status)
        assertEquals(100, atBoundary[0].progressPercent)
        assertEquals(ChapterStatus.IN_PROGRESS, atBoundary[1].status)
        assertEquals(1, atBoundary[1].progressPercent)

        val atEndOfAll = ChapterProgressHelper.computeChapterProgress(chapters, 600L)
        assertEquals(ChapterStatus.COMPLETED, atEndOfAll[0].status)
        assertEquals(ChapterStatus.COMPLETED, atEndOfAll[1].status)
        assertEquals(ChapterStatus.UNREAD, atEndOfAll[2].status)
    }

    @Test
    fun `ChapterProgressHelper computeChapterProgressForPdfPage handles rounding and completion`() {
        assertTrue(ChapterProgressHelper.computeChapterProgressForPdfPage(emptyList(), 0, 5).isEmpty())

        val chapters = listOf(
            DocumentChapter(
                title = "Intro",
                orderIndex = 0,
                startOffset = 0L,
                endOffset = 100L,
                blocks = listOf(
                    DocumentBlock(BlockType.PARAGRAPH, "A", pdfPageIndex = 0),
                    DocumentBlock(BlockType.PARAGRAPH, "B", pdfPageIndex = 2)
                )
            ),
            DocumentChapter(
                title = "Body",
                orderIndex = 1,
                startOffset = 100L,
                endOffset = 200L,
                blocks = listOf(
                    DocumentBlock(BlockType.PARAGRAPH, "C", pdfPageIndex = 3),
                    DocumentBlock(BlockType.PARAGRAPH, "D", pdfPageIndex = 5)
                )
            )
        )

        val onPageZero = ChapterProgressHelper.computeChapterProgressForPdfPage(chapters, currentPdfPage = 0, totalPdfPages = 6)
        assertEquals(ChapterStatus.IN_PROGRESS, onPageZero[0].status)
        assertEquals(33, onPageZero[0].progressPercent) // 1 of 3 pages -> 33%
        assertEquals(ChapterStatus.UNREAD, onPageZero[1].status)
        assertEquals(0, onPageZero[1].progressPercent)

        val onPageThree = ChapterProgressHelper.computeChapterProgressForPdfPage(chapters, currentPdfPage = 3, totalPdfPages = 6)
        assertEquals(ChapterStatus.COMPLETED, onPageThree[0].status)
        assertEquals(100, onPageThree[0].progressPercent)
        assertEquals(ChapterStatus.IN_PROGRESS, onPageThree[1].status)
        assertEquals(33, onPageThree[1].progressPercent)

        val onLastPage = ChapterProgressHelper.computeChapterProgressForPdfPage(chapters, currentPdfPage = 99, totalPdfPages = 6)
        assertEquals(ChapterStatus.COMPLETED, onLastPage[0].status)
        assertEquals(100, onLastPage[0].progressPercent)
        assertEquals(ChapterStatus.COMPLETED, onLastPage[1].status)
        assertEquals(100, onLastPage[1].progressPercent)
    }
}
