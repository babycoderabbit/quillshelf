package com.quillshelf.reader.domain.model

data class Chapter(
    val id: Long = 0L,
    val bookId: Long,
    val chapterTitle: String,
    val startPosition: Long,
    val orderIndex: Int
)
