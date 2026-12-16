package com.quillshelf.reader.domain.model.document

enum class BlockType {
    PARAGRAPH,
    HEADING_1,
    HEADING_2,
    HEADING_3,
    LIST_ITEM,
    CODE_BLOCK,
    BLOCKQUOTE
}

data class DocumentBlock(
    val type: BlockType,
    val text: String,
    val spans: List<TextSpan> = emptyList(),
    val startOffset: Long = 0L
)
