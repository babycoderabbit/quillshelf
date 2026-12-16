package com.quillshelf.reader.data.engine

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document

interface DocumentEngine {
    val supportedFormats: Set<BookFormat>
    suspend fun parse(book: Book): Document
}
