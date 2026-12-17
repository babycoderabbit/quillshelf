package com.quillshelf.reader.domain.model

data class DictionaryEntry(
    val id: Long = 0L,
    val word: String,
    val definition: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
