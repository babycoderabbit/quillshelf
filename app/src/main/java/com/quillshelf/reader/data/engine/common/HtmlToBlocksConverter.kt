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
        val blockTypeStack = ArrayDeque<BlockType>()
        var currentBlockType = BlockType.PARAGRAPH
        var boldDepth = 0
        var italicDepth = 0
        var codeDepth = 0
        var currentOffset = initialOffset

        fun effectiveBlockType(): BlockType {
            return when (currentBlockType) {
                BlockType.HEADING_1,
                BlockType.HEADING_2,
                BlockType.HEADING_3,
                BlockType.CODE_BLOCK -> currentBlockType
                else -> blockTypeStack.lastOrNull() ?: currentBlockType
            }
        }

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
                    type = effectiveBlockType(),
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
                val isSelfClosing = !isClosing && tag.dropLast(1).trimEnd().endsWith("/")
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
                        if (!isClosing && !isSelfClosing && blockTypeStack.isEmpty()) {
                            currentBlockType = BlockType.PARAGRAPH
                        } else if (!isClosing && !isSelfClosing) {
                            currentBlockType = blockTypeStack.last()
                        }
                    }
                    "h1" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            currentBlockType = if (isClosing) (blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH) else BlockType.HEADING_1
                        }
                    }
                    "h2" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            currentBlockType = if (isClosing) (blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH) else BlockType.HEADING_2
                        }
                    }
                    "h3", "h4", "h5", "h6" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            currentBlockType = if (isClosing) (blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH) else BlockType.HEADING_3
                        }
                    }
                    "li" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            if (isClosing) {
                                if (blockTypeStack.lastOrNull() == BlockType.LIST_ITEM) {
                                    blockTypeStack.removeLast()
                                }
                                currentBlockType = blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH
                            } else {
                                blockTypeStack.addLast(BlockType.LIST_ITEM)
                                currentBlockType = BlockType.LIST_ITEM
                            }
                        }
                    }
                    "blockquote" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            if (isClosing) {
                                if (blockTypeStack.lastOrNull() == BlockType.BLOCKQUOTE) {
                                    blockTypeStack.removeLast()
                                }
                                currentBlockType = blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH
                            } else {
                                blockTypeStack.addLast(BlockType.BLOCKQUOTE)
                                currentBlockType = BlockType.BLOCKQUOTE
                            }
                        }
                    }
                    "pre" -> {
                        flushBlock()
                        if (!isSelfClosing) {
                            if (isClosing) {
                                if (blockTypeStack.lastOrNull() == BlockType.CODE_BLOCK) {
                                    blockTypeStack.removeLast()
                                }
                                currentBlockType = blockTypeStack.lastOrNull() ?: BlockType.PARAGRAPH
                            } else {
                                blockTypeStack.addLast(BlockType.CODE_BLOCK)
                                currentBlockType = BlockType.CODE_BLOCK
                            }
                        }
                    }
                    "tr" -> {
                        if (isClosing) {
                            if (buffer.endsWith(" | ")) {
                                buffer.delete(buffer.length - 3, buffer.length)
                            }
                            flushBlock()
                        }
                    }
                    "td", "th" -> {
                        if (isClosing && buffer.isNotEmpty() && !buffer.endsWith(" | ") && !buffer.endsWith("\n")) {
                            buffer.append(" | ")
                        }
                    }
                    "br", "hr" -> {
                        if (buffer.isNotEmpty() && !buffer.endsWith("\n")) {
                            buffer.append('\n')
                        }
                    }
                    "b", "strong" -> {
                        if (!isSelfClosing) {
                            if (isClosing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth++
                        }
                    }
                    "i", "em", "cite" -> {
                        if (!isSelfClosing) {
                            if (isClosing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth++
                        }
                    }
                    "code", "tt" -> {
                        if (!isSelfClosing) {
                            if (isClosing) codeDepth = (codeDepth - 1).coerceAtLeast(0) else codeDepth++
                        }
                    }
                }
            } else if (text != null) {
                val decoded = decodeEntities(text)
                val normalized = if (effectiveBlockType() == BlockType.CODE_BLOCK) {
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

    private val NUMERIC_ENTITY_REGEX = Regex("&#(?:[xX]([0-9a-fA-F]+)|(\\d+));")

    private fun decodeEntities(input: String): String {
        val namedDecoded = input
            .replace("&nbsp;", " ")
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
            .replace("&copy;", "©")
            .replace("&reg;", "®")
            .replace("&trade;", "™")
            .replace("&times;", "×")
            .replace("&divide;", "÷")
            .replace("&frac12;", "½")
            .replace("&frac14;", "¼")
            .replace("&frac34;", "¾")
        val numericDecoded = if (namedDecoded.contains("&#")) {
            NUMERIC_ENTITY_REGEX.replace(namedDecoded) { match ->
                val hex = match.groups[1]?.value
                val dec = match.groups[2]?.value
                val codePoint = when {
                    hex != null -> hex.toIntOrNull(16)
                    dec != null -> dec.toIntOrNull(10)
                    else -> null
                }
                when {
                    codePoint == null -> match.value
                    codePoint == 0x00A0 -> " "
                    Character.isValidCodePoint(codePoint) -> String(Character.toChars(codePoint))
                    else -> match.value
                }
            }
        } else {
            namedDecoded
        }
        return numericDecoded.replace("&amp;", "&")
    }
}
