package com.quillshelf.reader.domain.model

data class Annotation(
    val id: Long = 0L,
    val bookId: Long,
    val chapterId: Long? = null,
    val highlightedText: String,
    val note: String? = null,
    val position: String,
    val color: AnnotationColor = AnnotationColor.YELLOW,
    val timestamp: Long
)
