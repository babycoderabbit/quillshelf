package com.quillshelf.reader.domain.model

data class TrashRecord(
    val bookId: Long,
    val originalFilePath: String,
    val trashedTimestamp: Long
)
