package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType

data class ReflowBlockResult(
    val block: DocumentBlock,
    val maxFontSize: Float,
    val isHeadingStyle: Boolean,
    val headingLevel: Int?,
    val pageIndex: Int
)

object ReflowEngine {

    fun computeBodyFontSize(runs: List<StyledTextRun>): Float {
        val sizeWeights = mutableMapOf<Float, Int>()
        for (run in runs) {
            if (run.isParagraphBreak || run.text.isBlank() || run.fontSize <= 0f) continue
            val roundedSize = (kotlin.math.round(run.fontSize * 2f) / 2f)
            val weight = run.text.count { !it.isWhitespace() }
            if (weight > 0) {
                sizeWeights[roundedSize] = (sizeWeights[roundedSize] ?: 0) + weight
            }
        }
        return sizeWeights.maxByOrNull { it.value }?.key ?: 12f
    }

    fun reflow(
        runs: List<StyledTextRun>,
        preserveLineBreaks: Boolean = false
    ): List<ReflowBlockResult> {
        if (runs.isEmpty()) return emptyList()
        val bodyFontSize = computeBodyFontSize(runs)
        val results = mutableListOf<ReflowBlockResult>()

        val buffer = StringBuilder()
        val rawSpans = mutableListOf<TextSpan>()
        var maxFontSize = 0f
        var isHeadingStyle = false
        var headingLevel: Int? = null
        var blockPageIndex = 0
        var hasContent = false
        var currentOffset = 0L
        var sawSoftLineBreak = false

        fun flushParagraph() {
            if (!hasContent) return
            val rawText = buffer.toString()
            val trimmedStart = rawText.indexOfFirst { !it.isWhitespace() }
            if (trimmedStart == -1) {
                buffer.clear()
                rawSpans.clear()
                maxFontSize = 0f
                isHeadingStyle = false
                headingLevel = null
                hasContent = false
                return
            }
            val trimmedEnd = rawText.indexOfLast { !it.isWhitespace() } + 1
            val finalText = rawText.substring(trimmedStart, trimmedEnd)

            val adjustedSpans = rawSpans.mapNotNull { span ->
                val s = (span.start - trimmedStart).coerceIn(0, finalText.length)
                val e = (span.end - trimmedStart).coerceIn(0, finalText.length)
                if (s < e) TextSpan(s, e, span.style) else null
            }

            val blockType = resolveBlockType(
                text = finalText,
                maxFontSize = maxFontSize,
                bodyFontSize = bodyFontSize,
                isHeadingStyle = isHeadingStyle,
                headingLevel = headingLevel
            )

            results.add(
                ReflowBlockResult(
                    block = DocumentBlock(
                        type = blockType,
                        text = finalText,
                        spans = adjustedSpans,
                        startOffset = currentOffset,
                        pdfPageIndex = blockPageIndex
                    ),
                    maxFontSize = maxFontSize,
                    isHeadingStyle = isHeadingStyle,
                    headingLevel = headingLevel,
                    pageIndex = blockPageIndex
                )
            )
            currentOffset += finalText.length + 2L

            buffer.clear()
            rawSpans.clear()
            maxFontSize = 0f
            isHeadingStyle = false
            headingLevel = null
            hasContent = false
            sawSoftLineBreak = false
        }

        for (run in runs) {
            if (run.isSoftLineBreak) {
                sawSoftLineBreak = true
                continue
            }
            if (run.tableRows != null) {
                flushParagraph()
                results.add(
                    ReflowBlockResult(
                        block = DocumentBlock(
                            type = BlockType.TABLE,
                            text = run.text,
                            startOffset = currentOffset,
                            tableRows = run.tableRows,
                            pdfPageIndex = run.pageIndex
                        ),
                        maxFontSize = run.fontSize,
                        isHeadingStyle = false,
                        headingLevel = null,
                        pageIndex = run.pageIndex
                    )
                )
                currentOffset += run.text.length + 2L
                continue
            }
            if (run.imagePageIndex != null && run.imageCropRect != null) {
                flushParagraph()
                results.add(
                    ReflowBlockResult(
                        block = DocumentBlock(
                            type = BlockType.IMAGE,
                            text = "[Image]",
                            startOffset = currentOffset,
                            imagePageIndex = run.imagePageIndex,
                            imageCropRect = run.imageCropRect,
                            pdfPageIndex = run.pageIndex
                        ),
                        maxFontSize = 12f,
                        isHeadingStyle = false,
                        headingLevel = null,
                        pageIndex = run.pageIndex
                    )
                )
                currentOffset += "[Image]".length + 2L
                continue
            }
            if (run.isParagraphBreak) {
                flushParagraph()
                continue
            }
            if (run.text.isEmpty()) continue

            if (!hasContent) {
                blockPageIndex = run.pageIndex
                hasContent = true
            }
            if (run.fontSize > maxFontSize) {
                maxFontSize = run.fontSize
            }
            if (run.isHeadingStyle) {
                isHeadingStyle = true
                if (headingLevel == null || (run.headingLevel != null && run.headingLevel < headingLevel!!)) {
                    headingLevel = run.headingLevel
                }
            }

            // De-hyphenate ONLY at soft line-wrap boundaries and never strip real compound hyphens
            val normalizedText = if (preserveLineBreaks) {
                run.text.replace("\r\n", "\n").replace('\r', '\n')
            } else {
                run.text.replace('\r', ' ').replace('\n', ' ')
            }
            if (!preserveLineBreaks &&
                sawSoftLineBreak &&
                buffer.endsWith("-") &&
                normalizedText.isNotEmpty() &&
                normalizedText.first().isLowerCase() &&
                !endsWithCompoundPrefix(buffer)
            ) {
                val prevBeforeHyphen = if (buffer.length >= 2) buffer[buffer.length - 2] else ' '
                if (prevBeforeHyphen.isLetter()) {
                    buffer.deleteCharAt(buffer.length - 1)
                    // Shrink last span if it covered the deleted hyphen
                    if (rawSpans.isNotEmpty()) {
                        val last = rawSpans.last()
                        if (last.end > buffer.length) {
                            if (last.start >= buffer.length) {
                                rawSpans.removeAt(rawSpans.lastIndex)
                            } else {
                                rawSpans[rawSpans.lastIndex] = last.copy(end = buffer.length)
                            }
                        }
                    }
                }
            }
            sawSoftLineBreak = false

            val startIdx = buffer.length
            buffer.append(normalizedText)
            val endIdx = buffer.length

            val style = when {
                run.isBold && run.isItalic -> TextStyleType.BOLD_ITALIC
                run.isBold -> TextStyleType.BOLD
                run.isItalic -> TextStyleType.ITALIC
                else -> null
            }
            if (style != null && startIdx < endIdx && normalizedText.isNotBlank()) {
                val prev = rawSpans.lastOrNull()
                if (prev != null && prev.style == style && prev.end == startIdx) {
                    rawSpans[rawSpans.lastIndex] = prev.copy(end = endIdx)
                } else {
                    rawSpans.add(TextSpan(startIdx, endIdx, style))
                }
            }
        }

        flushParagraph()
        return results
    }

    /**
     * Merges consecutive PDF paragraph blocks that were split across visual lines or page breaks
     * mid-sentence, preserving real paragraph breaks, headings, and list items.
     */
    fun mergeBrokenPdfParagraphs(blocks: List<ReflowBlockResult>): List<ReflowBlockResult> {
        if (blocks.size <= 1) return blocks

        val merged = mutableListOf<ReflowBlockResult>()
        var current = blocks.first()

        for (i in 1 until blocks.size) {
            val next = blocks[i]
            if (shouldMergePdfParagraphs(current, next)) {
                current = mergeTwoBlocks(current, next)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)

        // Recompute monotonic startOffset across all blocks
        var offset = 0L
        return merged.map { item ->
            val updatedBlock = item.block.copy(startOffset = offset)
            offset += updatedBlock.text.length + 2L
            item.copy(block = updatedBlock)
        }
    }

    private fun shouldMergePdfParagraphs(
        current: ReflowBlockResult,
        next: ReflowBlockResult
    ): Boolean {
        if (current.block.type != BlockType.PARAGRAPH || next.block.type != BlockType.PARAGRAPH) {
            return false
        }
        val currText = current.block.text
        val nextText = next.block.text
        if (currText.isEmpty() || nextText.isEmpty()) return false
        if (startsWithListMarker(currText) || startsWithListMarker(nextText)) return false

        val fontDiff = if (current.maxFontSize > 0f && next.maxFontSize > 0f) {
            kotlin.math.abs(current.maxFontSize - next.maxFontSize)
        } else {
            0f
        }
        if (fontDiff > 1.5f) return false

        val nextFirst = nextText.firstOrNull()
        val endsWithTerminal = endsWithTerminalPunctuation(currText)
        return !endsWithTerminal || (nextFirst != null && nextFirst.isLowerCase())
    }

    private fun mergeTwoBlocks(
        current: ReflowBlockResult,
        next: ReflowBlockResult
    ): ReflowBlockResult {
        val currText = current.block.text
        val nextText = next.block.text
        val nextFirst = nextText.firstOrNull()
        val dehyphenate = currText.endsWith("-") &&
            currText.length >= 2 &&
            currText[currText.length - 2].isLetter() &&
            nextFirst != null &&
            nextFirst.isLowerCase() &&
            !endsWithCompoundPrefix(currText)

        val baseText = if (dehyphenate) currText.dropLast(1) else currText
        val separator = if (dehyphenate) "" else " "
        val combinedText = baseText + separator + nextText
        val shift = baseText.length + separator.length

        val baseSpans = if (dehyphenate) {
            current.block.spans.mapNotNull { span ->
                val e = span.end.coerceAtMost(baseText.length)
                if (span.start < e) span.copy(end = e) else null
            }
        } else {
            current.block.spans
        }

        val shiftedNextSpans = next.block.spans.map { span ->
            span.copy(start = span.start + shift, end = span.end + shift)
        }

        return current.copy(
            block = current.block.copy(
                text = combinedText,
                spans = baseSpans + shiftedNextSpans,
                pdfPageIndex = current.block.pdfPageIndex ?: current.pageIndex
            ),
            maxFontSize = maxOf(current.maxFontSize, next.maxFontSize)
        )
    }

    private fun endsWithCompoundPrefix(text: CharSequence): Boolean {
        if (!text.endsWith("-")) return false
        var end = text.length - 1
        while (end > 0 && !text[end - 1].isWhitespace() && text[end - 1] != '(' && text[end - 1] != '"') {
            end--
        }
        val prefix = text.subSequence(end, text.length - 1).toString().lowercase()
        return prefix in COMPOUND_PREFIXES
    }

    private val COMPOUND_PREFIXES = setOf(
        "self", "well", "co", "non", "pre", "re", "multi", "semi", "anti", "sub",
        "post", "half", "high", "low", "full", "long", "short", "cross", "over",
        "under", "all", "up", "out", "mid", "ex", "pro", "one", "two", "three",
        "four", "five", "de", "un", "inter", "intra", "extra", "super", "hyper",
        "micro", "macro", "meta", "auto", "bi", "tri", "mini", "neo", "pseudo"
    )

    private fun startsWithListMarker(text: String): Boolean {
        return text.startsWith("•") ||
            text.startsWith("- ") ||
            text.startsWith("* ") ||
            text.startsWith("— ") ||
            NUMBERED_LIST_REGEX.containsMatchIn(text)
    }

    private fun endsWithTerminalPunctuation(text: String): Boolean {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return false
        val last = trimmed.last()
        if (last in TERMINAL_CHARS) return true
        if (trimmed.length >= 2 && last in CLOSING_QUOTES_OR_PARENS) {
            return trimmed[trimmed.length - 2] in TERMINAL_CHARS
        }
        return false
    }

    private val NUMBERED_LIST_REGEX = Regex("^\\d+[.)]\\s+")
    private val TERMINAL_CHARS = setOf('.', '!', '?', ':', '…')
    private val CLOSING_QUOTES_OR_PARENS = setOf('"', '”', '’', '\'', ')', ']')

    private fun resolveBlockType(
        text: String,
        maxFontSize: Float,
        bodyFontSize: Float,
        isHeadingStyle: Boolean,
        headingLevel: Int?
    ): BlockType {
        if (isHeadingStyle) {
            return when (headingLevel) {
                1 -> BlockType.HEADING_1
                2 -> BlockType.HEADING_2
                else -> BlockType.HEADING_3
            }
        }
        if (text.length <= 140 && bodyFontSize > 0f) {
            val ratio = maxFontSize / bodyFontSize
            if (ratio >= 1.5f) return BlockType.HEADING_1
            if (ratio >= 1.25f) return BlockType.HEADING_2
        }
        return BlockType.PARAGRAPH
    }
}
