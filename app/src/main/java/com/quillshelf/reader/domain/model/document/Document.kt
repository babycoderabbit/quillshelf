package com.quillshelf.reader.domain.model.document

import com.quillshelf.reader.domain.model.BookFormat

data class Document(
    val bookId: Long,
    val title: String,
    val author: String?,
    val format: BookFormat,
    val chapters: List<DocumentChapter>,
    val totalCharacterCount: Long,
    val hasChapterStructure: Boolean = true,
    val pdfPageCount: Int = 0
) {
    fun offsetToPercentage(offset: Long): Float {
        if (totalCharacterCount <= 0L) return 0f
        return (offset.coerceIn(0L, totalCharacterCount).toDouble() / totalCharacterCount.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }

    fun percentageToOffset(percentage: Float): Long {
        if (totalCharacterCount <= 0L) return 0L
        val clamped = percentage.coerceIn(0f, 1f)
        return (clamped.toDouble() * totalCharacterCount.toDouble()).toLong()
    }

    fun chapterAtOffset(offset: Long): DocumentChapter? {
        if (chapters.isEmpty()) return null
        val clamped = offset.coerceIn(0L, totalCharacterCount)
        return chapters.lastOrNull { it.startOffset <= clamped } ?: chapters.first()
    }
}
