package com.quillshelf.reader.data.engine.docx

import com.quillshelf.reader.data.engine.DocumentEngine
import com.quillshelf.reader.data.engine.DocumentInputSource
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocxDocumentEngine @Inject constructor(
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.DOCX)

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        val stream = inputSource.openInputStream(book.filePath)
            ?: error("Unable to open DOCX stream for ${book.filePath}")
        stream.use {
            DocxXmlParser.parse(
                bookId = book.id,
                title = book.title,
                author = book.author,
                inputStream = it
            )
        }
    }
}
