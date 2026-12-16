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

    fun reflow(runs: List<StyledTextRun>): List<ReflowBlockResult> {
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
                        startOffset = currentOffset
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
        }

        for (run in runs) {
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

            // De-hyphenate soft line wraps where previous run ended with a word hyphen
            val normalizedText = run.text.replace('\r', ' ').replace('\n', ' ')
            if (buffer.endsWith("-") && normalizedText.isNotEmpty() && normalizedText.first().isLetter()) {
                val prevBeforeHyphen = if (buffer.length >= 2) buffer[buffer.length - 2] else ' '
                if (prevBeforeHyphen.isLetterOrDigit()) {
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
            } else if (
                buffer.isNotEmpty() &&
                !buffer.last().isWhitespace() &&
                !normalizedText.first().isWhitespace()
            ) {
                // Keep exact run concatenation when characters are contiguous
            }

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
