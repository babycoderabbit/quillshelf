package com.quillshelf.reader.data.engine.common

import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.TextSpan
import com.quillshelf.reader.domain.model.document.TextStyleType

object HtmlToBlocksConverter {

    private val SCRIPT_STYLE_REGEX = Regex(
        "<(script|style|head|title)[^>]*>.*?</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val COMMENT_REGEX = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val TAG_OR_TEXT_REGEX = Regex("(<[^>]+>)|([^<]+)")

    fun convert(html: String, initialOffset: Long = 0L): List<DocumentBlock> {
        val cleaned = html
            .replace(COMMENT_REGEX, "")
            .replace(SCRIPT_STYLE_REGEX, "")

        val blocks = mutableListOf<DocumentBlock>()
        val buffer = StringBuilder()
        val spans = mutableListOf<TextSpan>()
        var currentBlockType = BlockType.PARAGRAPH
        var boldDepth = 0
        var italicDepth = 0
        var codeDepth = 0
        var currentOffset = initialOffset

        fun flushBlock() {
            val raw = buffer.toString()
            val trimmedStart = raw.indexOfFirst { !it.isWhitespace() }
            if (trimmedStart == -1) {
                buffer.clear()
                spans.clear()
                return
            }
            val trimmedEnd = raw.indexOfLast { !it.isWhitespace() } + 1
            val finalText = raw.substring(trimmedStart, trimmedEnd)
            val adjustedSpans = spans.mapNotNull { span ->
                val s = (span.start - trimmedStart).coerceIn(0, finalText.length)
                val e = (span.end - trimmedStart).coerceIn(0, finalText.length)
                if (s < e) TextSpan(s, e, span.style) else null
            }

            blocks.add(
                DocumentBlock(
                    type = currentBlockType,
                    text = finalText,
                    spans = adjustedSpans,
                    startOffset = currentOffset
                )
            )
            currentOffset += finalText.length + 2L
            buffer.clear()
            spans.clear()
        }

        for (match in TAG_OR_TEXT_REGEX.findAll(cleaned)) {
            val tag = match.groups[1]?.value
            val text = match.groups[2]?.value

            if (tag != null) {
                val isClosing = tag.startsWith("</")
                val tagName = tag
                    .removePrefix("</")
                    .removePrefix("<")
                    .trimEnd('>', '/')
                    .trim()
                    .split(Regex("\\s+"), limit = 2)[0]
                    .lowercase()

                when (tagName) {
                    "p", "div", "section", "article" -> {
                        flushBlock()
                        if (!isClosing) currentBlockType = BlockType.PARAGRAPH
                    }
                    "h1" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.HEADING_1
                    }
                    "h2" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.HEADING_2
                    }
                    "h3", "h4", "h5", "h6" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.HEADING_3
                    }
                    "li" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.LIST_ITEM
                    }
                    "blockquote" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.BLOCKQUOTE
                    }
                    "pre" -> {
                        flushBlock()
                        currentBlockType = if (isClosing) BlockType.PARAGRAPH else BlockType.CODE_BLOCK
                    }
                    "br", "hr" -> {
                        if (buffer.isNotEmpty() && !buffer.endsWith("\n")) {
                            buffer.append('\n')
                        }
                    }
                    "b", "strong" -> {
                        if (isClosing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth++
                    }
                    "i", "em", "cite" -> {
                        if (isClosing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth++
                    }
                    "code", "tt" -> {
                        if (isClosing) codeDepth = (codeDepth - 1).coerceAtLeast(0) else codeDepth++
                    }
                }
            } else if (text != null) {
                val decoded = decodeEntities(text)
                val normalized = if (currentBlockType == BlockType.CODE_BLOCK) {
                    decoded
                } else {
                    decoded.replace(Regex("\\s+"), " ")
                }
                if (normalized.isEmpty()) continue
                if (buffer.isEmpty() && normalized.isBlank()) continue

                val start = buffer.length
                buffer.append(normalized)
                val end = buffer.length

                val style = when {
                    codeDepth > 0 -> TextStyleType.CODE
                    boldDepth > 0 && italicDepth > 0 -> TextStyleType.BOLD_ITALIC
                    boldDepth > 0 -> TextStyleType.BOLD
                    italicDepth > 0 -> TextStyleType.ITALIC
                    else -> null
                }
                if (style != null && start < end && normalized.isNotBlank()) {
                    val prev = spans.lastOrNull()
                    if (prev != null && prev.style == style && prev.end == start) {
                        spans[spans.lastIndex] = prev.copy(end = end)
                    } else {
                        spans.add(TextSpan(start, end, style))
                    }
                }
            }
        }

        flushBlock()
        return blocks
    }

    private fun decodeEntities(input: String): String {
        return input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
    }
}
