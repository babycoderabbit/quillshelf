package com.quillshelf.reader.data.engine.text

import com.quillshelf.reader.data.engine.DocumentEngine
import com.quillshelf.reader.data.engine.DocumentInputSource
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.nio.charset.Charset
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TextDocumentEngine @Inject constructor(
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.MD, BookFormat.TXT)

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        val bytes = inputSource.readBytesBounded(book.filePath)
        val text = decodeTextWithBomAndFallback(bytes)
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

    internal fun decodeTextWithBom(bytes: ByteArray): String = decodeTextWithBomAndFallback(bytes)
}

internal fun decodeTextWithBomAndFallback(bytes: ByteArray): String {
    val decoded = when {
        bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xEF &&
            (bytes[1].toInt() and 0xFF) == 0xBB &&
            (bytes[2].toInt() and 0xFF) == 0xBF -> {
            String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        bytes.size >= 2 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xFE -> {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        bytes.size >= 2 &&
            (bytes[0].toInt() and 0xFF) == 0xFE &&
            (bytes[1].toInt() and 0xFF) == 0xFF -> {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        else -> {
            val utf8 = bytes.toString(Charsets.UTF_8)
            if (utf8.contains('\uFFFD')) {
                val fallbackCharset = runCatching {
                    Charset.forName("windows-1252")
                }.getOrElse { Charsets.ISO_8859_1 }
                String(bytes, fallbackCharset)
            } else {
                utf8
            }
        }
    }
    return decoded.removePrefix("\uFEFF")
}
