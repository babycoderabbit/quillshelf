package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.DocumentChapter

object ChapterDetectionHeuristic {

    private val NUMBERED_CHAPTER_PATTERN = Regex(
        pattern = "^(?:chapter|part|book|section|appendix)\\s+(?:\\d+(?:\\.\\d+)*|[ivxlcdm]+|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\\b(?:\\s*[:.\\-—–]\\s*.*)?$",
        option = RegexOption.IGNORE_CASE
    )
    private val STANDALONE_SECTION_PATTERN = Regex(
        pattern = "^(?:prologue|epilogue|introduction|preface|foreword|afterword|conclusion|acknowledgements|acknowledgments)(?:\\s*[:.\\-—–]\\s*.*)?$",
        option = RegexOption.IGNORE_CASE
    )

    fun isChapterHeading(
        blockResult: ReflowBlockResult,
        bodyFontSize: Float
    ): Boolean {
        val text = blockResult.block.text.trim()
        if (text.isEmpty() || text.length > 120) return false

        if (blockResult.isHeadingStyle && (blockResult.headingLevel == 1 || blockResult.headingLevel == 2)) {
            return true
        }
        if (bodyFontSize > 0f && blockResult.maxFontSize >= bodyFontSize * 1.25f) {
            return true
        }
        if (text.contains('\n') || text.endsWith(",") || text.endsWith(";")) {
            return false
        }
        if (text.length > 80 && text.count { it == ' ' } > 12) {
            return false
        }
        return NUMBERED_CHAPTER_PATTERN.matches(text) || STANDALONE_SECTION_PATTERN.matches(text)
    }

    fun detectChapters(
        blocks: List<ReflowBlockResult>,
        bodyFontSize: Float,
        fallbackTitle: String
    ): List<DocumentChapter> {
        if (blocks.isEmpty()) {
            return listOf(
                DocumentChapter(
                    title = fallbackTitle,
                    orderIndex = 0,
                    startOffset = 0L,
                    endOffset = 0L,
                    blocks = emptyList()
                )
            )
        }

        val chapters = mutableListOf<DocumentChapter>()
        var currentTitle = fallbackTitle
        var currentBlocks = mutableListOf<ReflowBlockResult>()
        var hasStartedAnyChapter = false

        for (blockResult in blocks) {
            if (isChapterHeading(blockResult, bodyFontSize)) {
                if (currentBlocks.isNotEmpty()) {
                    chapters.add(
                        buildChapter(
                            title = currentTitle,
                            orderIndex = chapters.size,
                            blocks = currentBlocks
                        )
                    )
                    currentBlocks = mutableListOf()
                }
                currentTitle = blockResult.block.text.trim()
                hasStartedAnyChapter = true
                currentBlocks.add(blockResult)
            } else {
                if (!hasStartedAnyChapter && currentBlocks.isEmpty()) {
                    currentTitle = fallbackTitle
                }
                currentBlocks.add(blockResult)
            }
        }

        if (currentBlocks.isNotEmpty()) {
            chapters.add(
                buildChapter(
                    title = currentTitle,
                    orderIndex = chapters.size,
                    blocks = currentBlocks
                )
            )
        }

        return chapters
    }

    private fun buildChapter(
        title: String,
        orderIndex: Int,
        blocks: List<ReflowBlockResult>
    ): DocumentChapter {
        val first = blocks.first().block
        val last = blocks.last().block
        return DocumentChapter(
            title = title,
            orderIndex = orderIndex,
            startOffset = first.startOffset,
            endOffset = last.startOffset + last.text.length,
            blocks = blocks.map { it.block }
        )
    }
}
