package com.quillshelf.reader.domain.model

data class Book(
    val id: Long = 0L,
    val title: String,
    val author: String? = null,
    val filePath: String,
    val format: BookFormat,
    val coverImagePath: String? = null,
    val dateAdded: Long,
    val fileSizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val lastError: String? = null
)
