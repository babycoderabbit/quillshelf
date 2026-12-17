package com.quillshelf.reader.data.engine

import com.quillshelf.reader.data.engine.common.ChapterDetectionHeuristic
import com.quillshelf.reader.data.engine.common.HtmlToBlocksConverter
import com.quillshelf.reader.data.engine.common.ReflowEngine
import com.quillshelf.reader.data.engine.common.StyledTextRun
import com.quillshelf.reader.data.engine.docx.DocxDocumentEngine
import com.quillshelf.reader.data.engine.epub.MobiBinaryParser
import com.quillshelf.reader.data.engine.text.TextDocumentEngine
import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DocumentRepositoryImpl
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.Chapter
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AllFormatsAndErrorHandlingTest {

    private class InMemoryDocumentInputSource(
        private val files: Map<String, ByteArray>
    ) : DocumentInputSource {
        override fun openInputStream(uriString: String): InputStream? =
            files[uriString]?.let { ByteArrayInputStream(it) }

        override fun readBytes(uriString: String): ByteArray =
            files[uriString] ?: error("Missing file: $uriString")
    }

    private class InMemoryBookRepository(initial: List<Book>) : BookRepository {
        val state = MutableStateFlow(initial)
        override fun observeAllBooks(): Flow<List<Book>> = state
        override fun observeTrashedBooks(): Flow<List<Book>> = state.map { emptyList() }
        override fun observeBookById(bookId: Long): Flow<Book?> =
            state.map { list -> list.firstOrNull { it.id == bookId } }
        override fun observeBookCount(): Flow<Int> = state.map { it.size }
        override suspend fun getBookByFilePath(filePath: String): Book? =
            state.value.firstOrNull { it.filePath == filePath }
        override suspend fun updateBookError(bookId: Long, error: String?) {
            state.value = state.value.map { if (it.id == bookId) it.copy(lastError = error) else it }
        }
        override suspend fun setFavorite(bookId: Long, isFavorite: Boolean) {
            state.value = state.value.map { if (it.id == bookId) it.copy(isFavorite = isFavorite) else it }
        }
        override suspend fun setToRead(bookId: Long, toRead: Boolean) {
            state.value = state.value.map { if (it.id == bookId) it.copy(toRead = toRead) else it }
        }
        override suspend fun setHaveRead(bookId: Long, haveRead: Boolean) {
            state.value = state.value.map { if (it.id == bookId) it.copy(haveRead = haveRead) else it }
        }
        override suspend fun clearAllFavorites() {
            state.value = state.value.map { it.copy(isFavorite = false) }
        }
        override suspend fun clearAllToRead() {
            state.value = state.value.map { it.copy(toRead = false) }
        }
        override suspend fun clearAllHaveRead() {
            state.value = state.value.map { it.copy(haveRead = false) }
        }
        override suspend fun deleteBookById(bookId: Long) {
            state.value = state.value.filterNot { it.id == bookId }
        }
        override suspend fun updateBookMetadata(
            bookId: Long,
            titleOverride: String?,
            author: String?,
            series: String?
        ) {
            state.value = state.value.map {
                if (it.id == bookId) {
                    it.copy(titleOverride = titleOverride, author = author, series = series)
                } else {
                    it
                }
            }
        }
    }

    private class InMemoryChapterRepository : ChapterRepository {
        private val state = MutableStateFlow<List<Chapter>>(emptyList())
        private var nextId = 1L
        override fun observeChaptersForBook(bookId: Long): Flow<List<Chapter>> =
            state.map { list -> list.filter { it.bookId == bookId }.sortedBy { it.orderIndex } }
        override fun observeChapterCount(): Flow<Int> = state.map { it.size }
        override suspend fun getChapterByBookAndOrder(bookId: Long, orderIndex: Int): Chapter? =
            state.value.firstOrNull { it.bookId == bookId && it.orderIndex == orderIndex }
        override suspend fun replaceChaptersForBook(bookId: Long, chapters: List<Chapter>) {
            val remaining = state.value.filterNot { it.bookId == bookId }
            val inserted = chapters.map { it.copy(id = nextId++) }
            state.value = remaining + inserted
        }
    }

    private class InMemoryProgressRepository : ReadingProgressRepository {
        private val state = MutableStateFlow<Map<Long, ReadingProgress>>(emptyMap())
        override fun observeProgress(bookId: Long): Flow<ReadingProgress?> = state.map { it[bookId] }
        override fun observeRecentlyRead(limit: Int): Flow<List<ReadingProgress>> =
            state.map { it.values.sortedByDescending { p -> p.lastReadTimestamp }.take(limit) }
        override fun observeProgressCount(): Flow<Int> = state.map { it.size }
        override suspend fun saveProgress(progress: ReadingProgress) {
            state.value = state.value + (progress.bookId to progress)
        }
        override suspend fun deleteProgress(bookId: Long) {
            state.value = state.value - bookId
        }
    }

    private class InMemoryAnnotationRepository : AnnotationRepository {
        private val state = MutableStateFlow<List<Annotation>>(emptyList())
        private var nextId = 1L
        override fun observeAnnotationsForBook(bookId: Long): Flow<List<Annotation>> =
            state.map { list -> list.filter { it.bookId == bookId } }
        override fun observeAnnotationsForChapter(chapterId: Long): Flow<List<Annotation>> =
            state.map { list -> list.filter { it.chapterId == chapterId } }
        override fun observeAnnotationCount(): Flow<Int> = state.map { it.size }
        override suspend fun saveAnnotation(annotation: Annotation): Long {
            val id = if (annotation.id == 0L) nextId++ else annotation.id
            state.value = state.value.filterNot { it.id == id } + annotation.copy(id = id)
            return id
        }
        override suspend fun deleteAnnotation(annotationId: Long) {
            state.value = state.value.filterNot { it.id == annotationId }
        }
    }

    @Test
    fun `end-to-end loading, chapter persistence, reading position, annotations, and error handling across all 6 formats`() = runTest {
        val mdBytes = "# Chapter 1\nMarkdown **body** text.\n\n## Chapter 2\nSecond section.".toByteArray()
        val txtBytes = "First plain paragraph.\n\nSecond plain paragraph.".toByteArray()
        val docxBytes = buildSampleDocxBytes()
        val mobiBytes = buildSampleMobiBytes("<h1>Part 1</h1><p>Mobi body text.</p><mbp:pagebreak/><h1>Part 2</h1><p>Second mobi part.</p>")
        val corruptDocxBytes = "not-a-valid-zip".toByteArray()

        val inputSource = InMemoryDocumentInputSource(
            mapOf(
                "content://book.md" to mdBytes,
                "content://book.txt" to txtBytes,
                "content://book.docx" to docxBytes,
                "content://book.mobi" to mobiBytes,
                "content://book.pdf" to ByteArray(0),
                "content://book.epub" to ByteArray(0),
                "content://corrupt.docx" to corruptDocxBytes
            )
        )

        // Simulate PDF and EPUB engines backed by real reflow/HTML converters
        val simulatedPdfEngine = object : DocumentEngine {
            override val supportedFormats = setOf(BookFormat.PDF)
            override suspend fun parse(book: Book): Document {
                val runs = listOf(
                    StyledTextRun("Chapter 1: PDF", fontSize = 18f, isBold = true, pageIndex = 0),
                    StyledTextRun("", isParagraphBreak = true),
                    StyledTextRun("Reflowed PDF paragraph.", fontSize = 12f, pageIndex = 0),
                    StyledTextRun("", isParagraphBreak = true)
                )
                val blocks = ReflowEngine.reflow(runs)
                val chapters = ChapterDetectionHeuristic.detectChapters(blocks, 12f, book.title)
                return Document(book.id, book.title, book.author, BookFormat.PDF, chapters, blocks.last().block.startOffset + blocks.last().block.text.length, true)
            }
        }
        val simulatedEpubEngine = object : DocumentEngine {
            override val supportedFormats = setOf(BookFormat.EPUB)
            override suspend fun parse(book: Book): Document {
                val blocks = HtmlToBlocksConverter.convert("<h1>Epub One</h1><p>Epub content here.</p>")
                val chapter = DocumentChapter("Epub One", 0, 0L, blocks.last().startOffset + blocks.last().text.length, blocks)
                return Document(book.id, book.title, book.author, BookFormat.EPUB, listOf(chapter), chapter.endOffset, true)
            }
        }
        val mobiEngine = object : DocumentEngine {
            override val supportedFormats = setOf(BookFormat.MOBI)
            override suspend fun parse(book: Book): Document =
                MobiBinaryParser.parse(book.id, book.title, book.author, inputSource.readBytes(book.filePath))
        }

        val books = listOf(
            Book(1L, "MD Book", null, "content://book.md", BookFormat.MD, dateAdded = 1L),
            Book(2L, "TXT Book", null, "content://book.txt", BookFormat.TXT, dateAdded = 2L),
            Book(3L, "DOCX Book", null, "content://book.docx", BookFormat.DOCX, dateAdded = 3L),
            Book(4L, "MOBI Book", null, "content://book.mobi", BookFormat.MOBI, dateAdded = 4L),
            Book(5L, "PDF Book", null, "content://book.pdf", BookFormat.PDF, dateAdded = 5L),
            Book(6L, "EPUB Book", null, "content://book.epub", BookFormat.EPUB, dateAdded = 6L),
            Book(7L, "Corrupt DOCX", null, "content://corrupt.docx", BookFormat.DOCX, dateAdded = 7L)
        )

        val bookRepo = InMemoryBookRepository(books)
        val chapterRepo = InMemoryChapterRepository()
        val progressRepo = InMemoryProgressRepository()
        val annotationRepo = InMemoryAnnotationRepository()

        val registry = DocumentEngineRegistry(
            setOf(
                TextDocumentEngine(inputSource, Dispatchers.Unconfined),
                DocxDocumentEngine(inputSource, Dispatchers.Unconfined),
                mobiEngine,
                simulatedPdfEngine,
                simulatedEpubEngine
            )
        )
        val docRepo = DocumentRepositoryImpl(bookRepo, chapterRepo, progressRepo, registry)

        // 1. Load all 6 valid formats
        val mdDoc = docRepo.loadDocument(1L)
        assertEquals(2, mdDoc.chapters.size)
        assertEquals(2, chapterRepo.observeChaptersForBook(1L).firstOrNull()?.size)

        val txtDoc = docRepo.loadDocument(2L)
        assertFalse(txtDoc.hasChapterStructure)
        assertEquals(0, chapterRepo.observeChaptersForBook(2L).firstOrNull()?.size)

        val docxDoc = docRepo.loadDocument(3L)
        assertEquals(2, docxDoc.chapters.size)

        val mobiDoc = docRepo.loadDocument(4L)
        assertEquals(2, mobiDoc.chapters.size)

        val pdfDoc = docRepo.loadDocument(5L)
        assertEquals(1, pdfDoc.chapters.size)

        val epubDoc = docRepo.loadDocument(6L)
        assertEquals(1, epubDoc.chapters.size)

        // 2. Verify reading position persistence as offset/percentage
        docRepo.updateReadingPosition(1L, mdDoc.chapters[1].startOffset, mdDoc.totalCharacterCount)
        val savedProgress = progressRepo.observeProgress(1L).firstOrNull()
        assertNotNull(savedProgress)
        assertEquals(mdDoc.chapters[1].startOffset, savedProgress?.characterOffset)
        assertTrue((savedProgress?.percentageComplete ?: 0f) > 0f)

        // 3. Verify per-chapter Annotation creation
        val ch2 = chapterRepo.getChapterByBookAndOrder(1L, 1)
        assertNotNull(ch2)
        val annId = annotationRepo.saveAnnotation(
            Annotation(
                bookId = 1L,
                chapterId = ch2!!.id,
                highlightedText = "Second section",
                note = "Important note",
                position = "${ch2.startPosition}:${ch2.startPosition + 14}",
                color = AnnotationColor.YELLOW,
                timestamp = 1234L
            )
        )
        assertTrue(annId > 0L)
        val savedAnns = annotationRepo.observeAnnotationsForChapter(ch2.id).firstOrNull()
        assertEquals(1, savedAnns?.size)
        assertEquals("Important note", savedAnns?.first()?.note)

        // 4. Verify corrupt file records lastError cleanly without crashing
        val failure = runCatching { docRepo.loadDocument(7L) }.exceptionOrNull()
        assertNotNull(failure)
        val corruptBook = bookRepo.observeBookById(7L).firstOrNull()
        assertNotNull(corruptBook?.lastError)

        // Valid book still has null lastError
        assertNull(bookRepo.observeBookById(3L).firstOrNull()?.lastError)
    }

    private fun buildSampleDocxBytes(): ByteArray {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Chapter 1</w:t></w:r></w:p>
                <w:p><w:r><w:t>First paragraph.</w:t></w:r></w:p>
                <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Chapter 2</w:t></w:r></w:p>
                <w:p><w:r><w:t>Second paragraph.</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        return ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry("word/document.xml"))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            baos.toByteArray()
        }
    }

    private fun buildSampleMobiBytes(htmlContent: String): ByteArray {
        val textBytes = htmlContent.toByteArray(Charsets.UTF_8)
        val record0 = ByteArray(136)
        ByteBuffer.wrap(record0).order(ByteOrder.BIG_ENDIAN).apply {
            putShort(0, 1) // Compression: none
            putShort(8, 1) // 1 text record
            record0[16] = 'M'.code.toByte()
            record0[17] = 'O'.code.toByte()
            record0[18] = 'B'.code.toByte()
            record0[19] = 'I'.code.toByte()
            putInt(20, 116)
            putInt(28, 65001) // UTF-8
        }

        val rec0Offset = 78 + 2 * 8
        val rec1Offset = rec0Offset + record0.size
        val out = ByteArrayOutputStream()
        val header = ByteArray(78 + 16)
        ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN).apply {
            putShort(76, 2) // 2 records
            putInt(78, rec0Offset)
            putInt(86, rec1Offset)
        }
        out.write(header)
        out.write(record0)
        out.write(textBytes)
        return out.toByteArray()
    }
}
