package com.quillshelf.reader.domain.model.document

data class DocumentChapter(
    val title: String,
    val orderIndex: Int,
    val startOffset: Long,
    val endOffset: Long,
    val blocks: List<DocumentBlock>
) {
    val plainText: String
        get() = blocks.joinToString(separator = "\n\n") { it.text }
}
