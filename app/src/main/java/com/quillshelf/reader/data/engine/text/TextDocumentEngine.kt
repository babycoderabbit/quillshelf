package com.quillshelf.reader.data.engine.text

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
class TextDocumentEngine @Inject constructor(
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.MD, BookFormat.TXT)

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        val text = inputSource.readBytes(book.filePath).toString(Charsets.UTF_8)
        when (book.format) {
            BookFormat.MD -> MarkdownParser.parse(
                bookId = book.id,
                title = book.title,
                author = book.author,
                markdown = text
            )
            BookFormat.TXT -> PlainTextParser.parse(
                bookId = book.id,
                title = book.title,
                author = book.author,
                text = text
            )
            else -> error("Unsupported format for TextDocumentEngine: ${book.format}")
        }
    }
}
