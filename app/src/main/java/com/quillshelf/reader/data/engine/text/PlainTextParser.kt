package com.quillshelf.reader.data.engine.text

import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.BlockType
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentBlock
import com.quillshelf.reader.domain.model.document.DocumentChapter

object PlainTextParser {

    private val BLANK_LINE_SPLIT = Regex("(?:\\r?\\n){2,}")

    fun parse(
        bookId: Long,
        title: String,
        author: String?,
        text: String
    ): Document {
        val rawParagraphs = text.split(BLANK_LINE_SPLIT)
        val blocks = mutableListOf<DocumentBlock>()
        var currentOffset = 0L

        for (raw in rawParagraphs) {
            val normalized = raw
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
            if (normalized.isEmpty()) continue

            blocks.add(
                DocumentBlock(
                    type = BlockType.PARAGRAPH,
                    text = normalized,
                    spans = emptyList(),
                    startOffset = currentOffset
                )
            )
            currentOffset += normalized.length + 2L
        }

        val totalChars = blocks.lastOrNull()?.let { it.startOffset + it.text.length } ?: 0L
        val singleFlowChapter = DocumentChapter(
            title = title,
            orderIndex = 0,
            startOffset = 0L,
            endOffset = totalChars,
            blocks = blocks
        )

        return Document(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.TXT,
            chapters = listOf(singleFlowChapter),
            totalCharacterCount = totalChars,
            hasChapterStructure = false
        )
    }
}
