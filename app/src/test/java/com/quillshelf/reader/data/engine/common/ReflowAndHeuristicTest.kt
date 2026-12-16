package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.TextStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflowAndHeuristicTest {

    @Test
    fun `reflow de-hyphenates line-wrapped words and preserves bold italic spans`() {
        val runs = listOf(
            StyledTextRun(text = "The quick ", fontSize = 12f),
            StyledTextRun(text = "super-", fontSize = 12f, isBold = true),
            StyledTextRun(text = "natural ", fontSize = 12f, isBold = true),
            StyledTextRun(text = "fox", fontSize = 12f, isItalic = true),
            StyledTextRun(text = "", isParagraphBreak = true)
        )

        val blocks = ReflowEngine.reflow(runs)
        assertEquals(1, blocks.size)
        val block = blocks.first().block
        assertEquals("The quick supernatural fox", block.text)
        assertEquals(2, block.spans.size)
        assertEquals(TextStyleType.BOLD, block.spans[0].style)
        assertEquals("supernatural ", block.text.substring(block.spans[0].start, block.spans[0].end))
        assertEquals(TextStyleType.ITALIC, block.spans[1].style)
        assertEquals("fox", block.text.substring(block.spans[1].start, block.spans[1].end))
    }

    @Test
    fun `heuristic detects chapters from font size jump and Chapter N pattern`() {
        val runs = listOf(
            StyledTextRun(text = "Preface", fontSize = 18f, isBold = true),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Some introductory text that sets the scene.", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Chapter 1: The Beginning", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Body paragraph one of chapter one.", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Part II: Journey", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Body paragraph of part two.", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true)
        )

        val blocks = ReflowEngine.reflow(runs)
        val bodySize = ReflowEngine.computeBodyFontSize(runs)
        assertEquals(12f, bodySize, 0.01f)
        assertEquals(BlockType.HEADING_1, blocks[0].block.type)

        val chapters = ChapterDetectionHeuristic.detectChapters(
            blocks = blocks,
            bodyFontSize = bodySize,
            fallbackTitle = "Book"
        )
        assertEquals(3, chapters.size)
        assertEquals("Preface", chapters[0].title)
        assertEquals("Chapter 1: The Beginning", chapters[1].title)
        assertEquals("Part II: Journey", chapters[2].title)
        assertTrue(chapters[1].startOffset > chapters[0].startOffset)
        assertTrue(chapters[2].startOffset > chapters[1].startOffset)
    }

    @Test
    fun `heuristic falls back to single chapter when no headings exist`() {
        val runs = listOf(
            StyledTextRun(text = "Just a normal paragraph.", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true),
            StyledTextRun(text = "Another normal paragraph.", fontSize = 12f),
            StyledTextRun(text = "", isParagraphBreak = true)
        )

        val blocks = ReflowEngine.reflow(runs)
        val chapters = ChapterDetectionHeuristic.detectChapters(
            blocks = blocks,
            bodyFontSize = 12f,
            fallbackTitle = "Fallback Book"
        )
        assertEquals(1, chapters.size)
        assertEquals("Fallback Book", chapters.first().title)
        assertEquals(2, chapters.first().blocks.size)
    }
}
