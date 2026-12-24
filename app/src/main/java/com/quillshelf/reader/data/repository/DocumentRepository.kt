package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.document.Document

interface DocumentRepository {
    suspend fun loadDocument(bookId: Long): Document
    suspend fun updateReadingPosition(
        bookId: Long,
        characterOffset: Long,
        totalCharacterCount: Long,
        pdfPageIndex: Int? = null
    )
}
