package com.quillshelf.reader.data.saf

import com.quillshelf.reader.domain.model.BookFormat

data class DiscoveredDocument(
    val documentUri: String,
    val displayName: String,
    val format: BookFormat,
    val sizeBytes: Long,
    val lastModified: Long,
    val relativePath: String,
    val contentHash: String? = null
)
