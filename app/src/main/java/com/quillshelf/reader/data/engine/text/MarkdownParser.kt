package com.quillshelf.reader.data.engine.text

import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.DocumentChapter
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType

object MarkdownParser {

    private val BULLET_LIST_REGEX = Regex("^\\s*[-*+]\\s+(.+)$")
    private val ORDERED_LIST_REGEX = Regex("^\\s*\\d+\\.\\s+(.+)$")
    private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
    private val BLOCKQUOTE_REGEX = Regex("^>\\s?(.*)$")

    fun parse(
        bookId: Long,
        title: String,
        author: String?,
        markdown: String
    ): Document {
        val lines = markdown.replace("\r\n", "\n").split('\n')
        val parsedBlocks = mutableListOf<DocumentBlock>()
        var currentOffset = 0L

        val paragraphBuffer = StringBuilder()
        var inCodeBlock = false
        val codeBuffer = StringBuilder()

        fun addBlock(type: BlockType, text: String, spans: List<TextSpan> = emptyList()) {
            val trimmedStart = text.indexOfFirst { !it.isWhitespace() }
            if (trimmedStart == -1) return
            val trimmedEnd = text.indexOfLast { !it.isWhitespace() } + 1
            val trimmed = text.substring(trimmedStart, trimmedEnd)
            val adjustedSpans = spans.mapNotNull { span ->
                val s = (span.start - trimmedStart).coerceIn(0, trimmed.length)
                val e = (span.end - trimmedStart).coerceIn(0, trimmed.length)
                if (s < e) span.copy(start = s, end = e) else null
            }
            parsedBlocks.add(
                DocumentBlock(
                    type = type,
                    text = trimmed,
                    spans = adjustedSpans,
                    startOffset = currentOffset
                )
            )
            currentOffset += trimmed.length + 2L
        }

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                val (plain, spans) = parseInlineFormatting(paragraphBuffer.toString().trim())
                addBlock(BlockType.PARAGRAPH, plain, spans)
                paragraphBuffer.clear()
            }
        }

        for (rawLine in lines) {
            val trimmedLine = rawLine.trimEnd()

            if (trimmedLine.trimStart().startsWith("```")) {
                flushParagraph()
                if (inCodeBlock) {
                    addBlock(BlockType.CODE_BLOCK, codeBuffer.toString())
                    codeBuffer.clear()
                    inCodeBlock = false
                } else {
                    inCodeBlock = true
                }
                continue
            }

            if (inCodeBlock) {
                if (codeBuffer.isNotEmpty()) codeBuffer.append('\n')
                codeBuffer.append(rawLine)
                continue
            }

            if (trimmedLine.isBlank()) {
                flushParagraph()
                continue
            }

            val headingMatch = HEADING_REGEX.matchEntire(trimmedLine)
            if (headingMatch != null) {
                flushParagraph()
                val level = headingMatch.groupValues[1].length
                val headingText = headingMatch.groupValues[2].trim()
                val (plain, spans) = parseInlineFormatting(headingText)
                val blockType = when (level) {
                    1 -> BlockType.HEADING_1
                    2 -> BlockType.HEADING_2
                    else -> BlockType.HEADING_3
                }
                addBlock(blockType, plain, spans)
                continue
            }

            val blockquoteMatch = BLOCKQUOTE_REGEX.matchEntire(trimmedLine)
            if (blockquoteMatch != null) {
                flushParagraph()
                val (plain, spans) = parseInlineFormatting(blockquoteMatch.groupValues[1])
                addBlock(BlockType.BLOCKQUOTE, plain, spans)
                continue
            }

            val bulletMatch = BULLET_LIST_REGEX.matchEntire(trimmedLine)
            if (bulletMatch != null) {
                flushParagraph()
                val (plain, spans) = parseInlineFormatting("• ${bulletMatch.groupValues[1]}")
                addBlock(BlockType.LIST_ITEM, plain, spans)
                continue
            }

            val orderedMatch = ORDERED_LIST_REGEX.matchEntire(trimmedLine)
            if (orderedMatch != null) {
                flushParagraph()
                val (plain, spans) = parseInlineFormatting(trimmedLine.trim())
                addBlock(BlockType.LIST_ITEM, plain, spans)
                continue
            }

            if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append(' ')
            paragraphBuffer.append(trimmedLine.trim())
        }

        if (inCodeBlock && codeBuffer.isNotEmpty()) {
            addBlock(BlockType.CODE_BLOCK, codeBuffer.toString())
        }
        flushParagraph()

        val chapters = groupBlocksIntoChapters(parsedBlocks, fallbackTitle = title)
        val totalChars = parsedBlocks.lastOrNull()?.let { it.startOffset + it.text.length } ?: 0L

        return Document(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.MD,
            chapters = chapters,
            totalCharacterCount = totalChars,
            hasChapterStructure = chapters.size > 1 ||
                parsedBlocks.any { it.type == BlockType.HEADING_1 || it.type == BlockType.HEADING_2 }
        )
    }

    internal fun parseInlineFormatting(input: String): Pair<String, List<TextSpan>> {
        val out = StringBuilder()
        val spans = mutableListOf<TextSpan>()
        var i = 0
        while (i < input.length) {
            val prevIsWordChar = i > 0 && input[i - 1].isLetterOrDigit()
            when {
                input.startsWith("***", i) || input.startsWith("___", i) -> {
                    val delim = input.substring(i, i + 3)
                    val isUnderscore = delim[0] == '_'
                    val end = if (isUnderscore) {
                        if (prevIsWordChar) -1 else findClosingDelimiter(input, delim, i + 3, requireWordBoundary = true)
                    } else {
                        input.indexOf(delim, i + 3)
                    }
                    if (end > i + 3) {
                        val content = input.substring(i + 3, end)
                        val startIdx = out.length
                        out.append(content)
                        spans.add(TextSpan(startIdx, out.length, TextStyleType.BOLD_ITALIC))
                        i = end + 3
                        continue
                    }
                }
                input.startsWith("**", i) || input.startsWith("__", i) -> {
                    val delim = input.substring(i, i + 2)
                    val isUnderscore = delim[0] == '_'
                    val end = if (isUnderscore) {
                        if (prevIsWordChar) -1 else findClosingDelimiter(input, delim, i + 2, requireWordBoundary = true)
                    } else {
                        input.indexOf(delim, i + 2)
                    }
                    if (end > i + 2) {
                        val content = input.substring(i + 2, end)
                        val startIdx = out.length
                        out.append(content)
                        spans.add(TextSpan(startIdx, out.length, TextStyleType.BOLD))
                        i = end + 2
                        continue
                    }
                }
                input[i] == '*' || input[i] == '_' -> {
                    val delim = input[i]
                    val isUnderscore = delim == '_'
                    val canOpen = i + 1 < input.length &&
                        !input[i + 1].isWhitespace() &&
                        (!isUnderscore || !prevIsWordChar)
                    val end = if (canOpen) {
                        findClosingDelimiter(input, delim.toString(), i + 1, requireWordBoundary = isUnderscore)
                    } else {
                        -1
                    }
                    if (end > i + 1) {
                        val content = input.substring(i + 1, end)
                        val startIdx = out.length
                        out.append(content)
                        spans.add(TextSpan(startIdx, out.length, TextStyleType.ITALIC))
                        i = end + 1
                        continue
                    }
                }
                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val content = input.substring(i + 1, end)
                        val startIdx = out.length
                        out.append(content)
                        spans.add(TextSpan(startIdx, out.length, TextStyleType.CODE))
                        i = end + 1
                        continue
                    }
                }
            }
            out.append(input[i])
            i++
        }
        return out.toString() to spans
    }

    private fun findClosingDelimiter(
        input: String,
        delim: String,
        startIndex: Int,
        requireWordBoundary: Boolean
    ): Int {
        var idx = input.indexOf(delim, startIndex)
        while (idx >= 0) {
            val precededBySpace = idx > 0 && input[idx - 1].isWhitespace()
            val afterIdx = idx + delim.length
            val followedByWordChar = afterIdx < input.length && input[afterIdx].isLetterOrDigit()
            if (!precededBySpace && (!requireWordBoundary || !followedByWordChar)) {
                return idx
            }
            idx = input.indexOf(delim, idx + 1)
        }
        return -1
    }

    private fun groupBlocksIntoChapters(
        blocks: List<DocumentBlock>,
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
        var currentBlocks = mutableListOf<DocumentBlock>()

        for (block in blocks) {
            if (block.type == BlockType.HEADING_1 || block.type == BlockType.HEADING_2) {
                if (currentBlocks.isNotEmpty()) {
                    val last = currentBlocks.last()
                    chapters.add(
                        DocumentChapter(
                            title = currentTitle,
                            orderIndex = chapters.size,
                            startOffset = currentBlocks.first().startOffset,
                            endOffset = last.startOffset + last.text.length,
                            blocks = currentBlocks
                        )
                    )
                    currentBlocks = mutableListOf()
                }
                currentTitle = block.text
                currentBlocks.add(block)
            } else {
                currentBlocks.add(block)
            }
        }

        if (currentBlocks.isNotEmpty()) {
            val last = currentBlocks.last()
            chapters.add(
                DocumentChapter(
                    title = currentTitle,
                    orderIndex = chapters.size,
                    startOffset = currentBlocks.first().startOffset,
                    endOffset = last.startOffset + last.text.length,
                    blocks = currentBlocks
                )
            )
        }

        return chapters
    }
}
