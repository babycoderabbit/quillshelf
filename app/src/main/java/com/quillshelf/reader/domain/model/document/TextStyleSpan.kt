package com.quillshelf.reader.domain.model.document

enum class TextStyleType {
    BOLD,
    ITALIC,
    BOLD_ITALIC,
    HEADING_1,
    HEADING_2,
    HEADING_3,
    CODE,
    LIST_ITEM,
    BLOCKQUOTE
}

data class TextSpan(
    val start: Int,
    val end: Int,
    val style: TextStyleType
)
