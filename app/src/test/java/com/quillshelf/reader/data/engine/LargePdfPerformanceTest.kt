package com.quillshelf.reader.data.engine

import com.quillshelf.reader.data.engine.common.ChapterDetectionHeuristic
import com.quillshelf.reader.data.engine.common.ReflowEngine
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.ui.reader.ChapterProgressHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

class LargePdfPerformanceTest {

    @Test
    fun `reflow and chapter heuristic process a 520-page PDF within acceptable time`() {
        val pageCount = 520
        val runs = ArrayList<StyledTextRun>(pageCount * 16)

        for (page in 0 until pageCount) {
            if (page % 26 == 0) {
                val chapterNum = (page / 26) + 1
                runs.add(
                    StyledTextRun(
                        text = "Chapter $chapterNum: Section Title",
                        fontSize = 18f,
                        isBold = true,
                        pageIndex = page
                    )
                )
                runs.add(StyledTextRun(text = "", pageIndex = page, isParagraphBreak = true))
            }
            for (line in 0 until 14) {
                runs.add(
                    StyledTextRun(
                        text = "Page $page line $line sample reflowed body text with steady typography.",
                        fontSize = 12f,
                        pageIndex = page
                    )
                )
                if (line % 4 == 3 || line == 13) {
                    runs.add(StyledTextRun(text = "", pageIndex = page, isParagraphBreak = true))
                }
            }
        }

        lateinit var document: Document
        val elapsedMs = measureTimeMillis {
            val reflowed = ReflowEngine.reflow(runs)
            val bodySize = ReflowEngine.computeBodyFontSize(runs)
            val chapters = ChapterDetectionHeuristic.detectChapters(
                blocks = reflowed,
                bodyFontSize = bodySize,
                fallbackTitle = "Large 520-Page PDF"
            )
            val totalChars = reflowed.last().let { it.block.startOffset + it.block.text.length }
            document = Document(
                bookId = 99L,
                title = "Large 520-Page PDF",
                author = "Benchmark",
                format = BookFormat.PDF,
                chapters = chapters,
                totalCharacterCount = totalChars,
                hasChapterStructure = true
            )
            val midOffset = document.percentageToOffset(0.5f)
            document.chapterAtOffset(midOffset)
            ChapterProgressHelper.computeChapterProgress(document.chapters, midOffset)
        }

        assertEquals(20, document.chapters.size)
        assertTrue(document.totalCharacterCount > 100_000L)
        assertTrue("520-page reflow took ${elapsedMs}ms (expected < 3000ms)", elapsedMs < 3_000L)
    }
}
