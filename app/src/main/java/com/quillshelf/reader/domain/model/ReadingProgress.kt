package com.quillshelf.reader.domain.model

data class ReadingProgress(
    val bookId: Long,
    val textPosition: String,
    val characterOffset: Long,
    val percentageComplete: Float,
    val lastReadTimestamp: Long
)
