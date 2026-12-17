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
    val lastError: String? = null,
    val isFavorite: Boolean = false,
    val toRead: Boolean = false,
    val haveRead: Boolean = false,
    val series: String? = null,
    val titleOverride: String? = null,
    val contentHash: String? = null
) {
    val displayTitle: String
        get() = titleOverride?.takeIf { it.isNotBlank() } ?: title
}
