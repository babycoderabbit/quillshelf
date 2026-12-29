package com.quillshelf.reader.data.engine.epub

import android.content.Context
import android.net.Uri
import com.quillshelf.reader.data.engine.DocumentEngine
import com.quillshelf.reader.data.engine.DocumentInputSource
import com.quillshelf.reader.data.engine.common.HtmlToBlocksConverter
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.epub.EpubParser
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadiumEpubMobiEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inputSource: DocumentInputSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DocumentEngine {

    override val supportedFormats: Set<BookFormat> = setOf(BookFormat.EPUB, BookFormat.MOBI)

    private val httpClient by lazy { DefaultHttpClient() }

    private val assetRetriever by lazy {
        AssetRetriever(
            contentResolver = context.contentResolver,
            httpClient = httpClient
        )
    }

    private val publicationOpener by lazy {
        PublicationOpener(
            publicationParser = EpubParser()
        )
    }

    override suspend fun parse(book: Book): Document = withContext(ioDispatcher) {
        if (book.format == BookFormat.MOBI) {
            val bytes = inputSource.readBytes(book.filePath)
            return@withContext MobiBinaryParser.parse(
                bookId = book.id,
                fallbackTitle = book.title,
                fallbackAuthor = book.author,
                bytes = bytes
            )
        }

        val readiumDoc = runCatching { tryParseWithReadium(book) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        if (readiumDoc != null) {
            return@withContext readiumDoc
        }

        error("Failed to open ${book.format.name} document with Readium: ${book.filePath}")
    }

    private suspend fun tryParseWithReadium(book: Book): Document? {
        val asset = when {
            book.filePath.startsWith("/") -> {
                assetRetriever.retrieve(File(book.filePath)).getOrElse { return null }
            }
            book.filePath.startsWith("file:") -> {
                val filePath = Uri.parse(book.filePath).path ?: return null
                assetRetriever.retrieve(File(filePath)).getOrElse { return null }
            }
            else -> {
                val absoluteUrl = AbsoluteUrl(book.filePath) ?: return null
                assetRetriever.retrieve(absoluteUrl).getOrElse { return null }
            }
        }
        val publication = try {
            publicationOpener.open(
                asset = asset,
                allowUserInteraction = false
            ).getOrElse {
                runCatching { asset.close() }
                return null
            }
        } catch (e: CancellationException) {
            runCatching { asset.close() }
            throw e
        } catch (_: Throwable) {
            runCatching { asset.close() }
            return null
        }

        return try {
            extractDocumentFromPublication(publication, book)
        } finally {
            publication.close()
        }
    }

    private suspend fun extractDocumentFromPublication(
        publication: Publication,
        book: Book
    ): Document {
        val resolvedTitle = publication.metadata.title?.trim()?.ifEmpty { null } ?: book.title
        val resolvedAuthor = publication.metadata.authors
            .mapNotNull { it.name.trim().ifEmpty { null } }
            .joinToString(", ")
            .ifEmpty { null } ?: book.author

        val tocTitlesByHref = runCatching {
            flattenTocTitles(publication.tableOfContents)
        }.getOrDefault(emptyMap())
        val chapters = mutableListOf<DocumentChapter>()
        var currentOffset = 0L

        for ((index, link) in publication.readingOrder.withIndex()) {
            val resource = publication.get(link)
            val html = if (resource != null) {
                try {
                    resource.read().getOrNull()?.decodeToString().orEmpty()
                } finally {
                    resource.close()
                }
            } else {
                ""
            }

            if (html.isBlank()) continue
            val blocks = HtmlToBlocksConverter.convert(html, initialOffset = currentOffset)
            if (blocks.isEmpty()) continue

            val normalizedHref = normalizeHref(link.href.toString())
            val chapterTitle = tocTitlesByHref[normalizedHref]
                ?: link.title?.trim()?.ifEmpty { null }
                ?: "Chapter ${chapters.size + 1}"

            val startOffset = blocks.first().startOffset
            val lastBlock = blocks.last()
            val endOffset = lastBlock.startOffset + lastBlock.text.length

            chapters.add(
                DocumentChapter(
                    title = chapterTitle,
                    orderIndex = chapters.size,
                    startOffset = startOffset,
                    endOffset = endOffset,
                    blocks = blocks
                )
            )
            currentOffset = endOffset + 2L
        }

        if (chapters.isEmpty()) {
            chapters.add(
                DocumentChapter(
                    title = resolvedTitle,
                    orderIndex = 0,
                    startOffset = 0L,
                    endOffset = 0L,
                    blocks = emptyList()
                )
            )
        }

        val totalChars = chapters.last().endOffset
        return Document(
            bookId = book.id,
            title = resolvedTitle,
            author = resolvedAuthor,
            format = book.format,
            chapters = chapters,
            totalCharacterCount = totalChars,
            hasChapterStructure = true
        )
    }

    private fun flattenTocTitles(tocLinks: List<Link>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        fun walk(links: List<Link>) {
            for (link in links) {
                val title = link.title?.trim().orEmpty()
                val href = normalizeHref(link.href.toString())
                if (title.isNotEmpty() && href.isNotEmpty() && href !in map) {
                    map[href] = title
                }
                if (link.children.isNotEmpty()) {
                    walk(link.children)
                }
            }
        }
        walk(tocLinks)
        return map
    }

    private fun normalizeHref(href: String): String {
        val rawPath = href.substringBefore('#').substringBefore('?')
        val decoded = runCatching {
            java.net.URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8")
        }.getOrDefault(rawPath)
        val segments = mutableListOf<String>()
        for (part in decoded.replace('\\', '/').split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                else -> segments.add(part)
            }
        }
        return segments.joinToString("/")
    }
}
