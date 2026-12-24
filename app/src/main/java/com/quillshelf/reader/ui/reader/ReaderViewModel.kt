package com.quillshelf.reader.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.BookReaderSettingsRepository
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DictionaryRepository
import com.quillshelf.reader.data.repository.DocumentRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.di.ApplicationScope
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.BookReaderSettings
import com.quillshelf.reader.domain.model.DictionaryEntry
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderColorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderOrientation
import com.quillshelf.reader.domain.model.ReaderTextDirection
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import javax.inject.Inject

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val bookRepository: BookRepository,
    private val bookReaderSettingsRepository: BookReaderSettingsRepository,
    private val trashRepository: TrashRepository,
    private val chapterRepository: ChapterRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val annotationRepository: AnnotationRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val openDocumentsManager: OpenDocumentsManager,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle.get<Long>("bookId"))

    private val _uiState = MutableStateFlow(ReaderUiState(bookSettings = BookReaderSettings(bookId = bookId)))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    val dictionaryWords: StateFlow<List<DictionaryEntry>> = dictionaryRepository.observeAllWords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private var savePositionJob: Job? = null
    private var sessionStartMillis: Long = System.currentTimeMillis()
    private var isSessionActive: Boolean = true
    private var bookAnnotations: List<Annotation> = emptyList()

    init {
        loadBook()
        observeBook()
        observeSettings()
        observeBookSettings()
        observeAnnotations()
    }

    fun suppressNextLeaveHint() {
        openDocumentsManager.suppressNextLeaveHint()
    }

    fun retryLoad() {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val doc = documentRepository.loadDocument(bookId)
                val savedProgress = readingProgressRepository.observeProgress(bookId).firstOrNull()
                val initialOffset = savedProgress?.characterOffset ?: 0L
                val savedPdfPage = savedProgress?.textPosition
                    ?.takeIf { it.startsWith("pdf_page:") }
                    ?.removePrefix("pdf_page:")
                    ?.toIntOrNull()
                val isScannedPdf = doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF &&
                    doc.pdfPageCount > 0 &&
                    doc.totalCharacterCount < 100L
                if (savedProgress == null && !isScannedPdf) {
                    documentRepository.updateReadingPosition(
                        bookId = bookId,
                        characterOffset = initialOffset,
                        totalCharacterCount = doc.totalCharacterCount
                    )
                }
                Triple(doc, initialOffset, (savedProgress?.percentageComplete ?: 0f) to savedPdfPage)
            }.onSuccess { (doc, savedOffset, pctAndPage) ->
                val (savedPct, savedPdfPage) = pctAndPage
                val flattened = mutableListOf<ReaderBlockItem>()
                val chapterStarts = mutableMapOf<Int, Int>()
                var idCounter = 0

                for (chapter in doc.chapters) {
                    chapterStarts[chapter.orderIndex] = flattened.size
                    for (block in chapter.blocks) {
                        flattened.add(
                            ReaderBlockItem(
                                id = idCounter++,
                                chapterIndex = chapter.orderIndex,
                                block = block
                            )
                        )
                    }
                }

                val isScannedPdf = doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF &&
                    doc.pdfPageCount > 0 &&
                    doc.totalCharacterCount < 100L
                val initialPdfPage = when {
                    savedPdfPage != null && doc.pdfPageCount > 0 ->
                        savedPdfPage.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
                    isScannedPdf ->
                        savedOffset.toInt().coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
                    doc.pdfPageCount > 0 && doc.totalCharacterCount > 0L -> {
                        val matchedBlock = flattened.lastOrNull { it.block.startOffset <= savedOffset }
                        matchedBlock?.block?.pdfPageIndex?.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
                            ?: (doc.offsetToPercentage(savedOffset) * (doc.pdfPageCount - 1)).roundToInt()
                                .coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
                    }
                    else -> 0
                }
                val initialBlockIndex = if (savedPdfPage != null && !isScannedPdf) {
                    flattened.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= initialPdfPage }
                        .takeIf { it >= 0 }
                        ?: flattened.indexOfLast { it.block.startOffset <= savedOffset }.coerceAtLeast(0)
                } else {
                    flattened.indexOfLast { it.block.startOffset <= savedOffset }.coerceAtLeast(0)
                }
                val pct = if (isScannedPdf) {
                    (savedPct * 100f).toInt().coerceIn(0, 100)
                } else {
                    (doc.offsetToPercentage(savedOffset) * 100f).toInt().coerceIn(0, 100)
                }
                val chapterTitle = doc.chapterAtOffset(savedOffset)?.title ?: doc.title

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        document = doc,
                        flattenedBlocks = flattened,
                        chapterStartBlockIndices = chapterStarts,
                        initialScrollBlockIndex = initialBlockIndex,
                        currentOffset = savedOffset,
                        progressPercent = pct,
                        currentPageIndex = initialPdfPage,
                        totalPages = if (isScannedPdf) doc.pdfPageCount else state.totalPages,
                        currentChapterTitle = chapterTitle,
                        chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                            doc.chapters,
                            savedOffset
                        ),
                        isBookmarked = isPositionBookmarked(savedOffset)
                    )
                }
                registerOpenDocument(doc = doc, progressPercent = pct)
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = throwable.message ?: "Unable to open book"
                    )
                }
            }
        }
    }

    private fun observeBook() {
        viewModelScope.launch {
            bookRepository.observeBookById(bookId).collect { book ->
                _uiState.update { it.copy(book = book) }
                val state = _uiState.value
                val doc = state.document
                if (book != null && doc != null) {
                    registerOpenDocument(doc = doc, progressPercent = state.progressPercent)
                }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            readerPreferencesDataStore.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    private fun observeBookSettings() {
        viewModelScope.launch {
            bookReaderSettingsRepository.observeSettings(bookId).collect { bookSettings ->
                _uiState.update { it.copy(bookSettings = bookSettings) }
            }
        }
    }

    private fun observeAnnotations() {
        viewModelScope.launch {
            annotationRepository.observeAnnotationsForBook(bookId).collect { list ->
                bookAnnotations = list
                _uiState.update { state ->
                    state.copy(
                        annotations = list,
                        isBookmarked = isPositionBookmarked(state.currentOffset)
                    )
                }
            }
        }
    }

    fun onVisibleBlockChanged(firstVisibleIndex: Int) {
        val state = _uiState.value
        val doc = state.document ?: return
        val item = state.flattenedBlocks.getOrNull(firstVisibleIndex) ?: return
        val newOffset = item.block.startOffset
        if (newOffset == state.currentOffset) return

        updateOffsetState(doc, newOffset)

        savePositionJob?.cancel()
        savePositionJob = viewModelScope.launch {
            delay(350L)
            documentRepository.updateReadingPosition(
                bookId = bookId,
                characterOffset = newOffset,
                totalCharacterCount = doc.totalCharacterCount
            )
        }
    }

    fun jumpToChapter(chapter: DocumentChapter): Int? {
        val state = _uiState.value
        val doc = state.document ?: return null
        val targetBlockIndex = state.chapterStartBlockIndices[chapter.orderIndex] ?: return null
        if (state.currentPageIndex >= 0 && state.currentOffset != chapter.startOffset) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = state.currentPageIndex,
                    jumpReturnOffset = state.currentOffset
                )
            }
        }
        updateOffsetState(doc, chapter.startOffset)
        _uiState.update { it.copy(isTocVisible = false) }

        applicationScope.launch {
            documentRepository.updateReadingPosition(
                bookId = bookId,
                characterOffset = chapter.startOffset,
                totalCharacterCount = doc.totalCharacterCount
            )
        }
        return targetBlockIndex
    }

    fun recordJumpFrom(fromPage: Int, toPage: Int) {
        if (kotlin.math.abs(toPage - fromPage) < 2) return
        val state = _uiState.value
        _uiState.update {
            it.copy(
                jumpReturnPage = fromPage,
                jumpReturnOffset = state.currentOffset
            )
        }
    }

    fun dismissJumpReturn() {
        _uiState.update { it.copy(jumpReturnPage = null, jumpReturnOffset = null) }
    }

    fun consumeJumpReturnPage(): Int? {
        val page = _uiState.value.jumpReturnPage ?: return null
        _uiState.update { it.copy(jumpReturnPage = null, jumpReturnOffset = null) }
        return page
    }

    private fun updateOffsetState(doc: Document, offset: Long) {
        val pct = (doc.offsetToPercentage(offset) * 100f).toInt().coerceIn(0, 100)
        val chapterTitle = doc.chapterAtOffset(offset)?.title ?: doc.title
        _uiState.update { state ->
            state.copy(
                currentOffset = offset,
                progressPercent = pct,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                    doc.chapters,
                    offset
                ),
                isBookmarked = isPositionBookmarked(offset)
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)
    }

    private fun registerOpenDocument(doc: Document, progressPercent: Int) {
        val book = _uiState.value.book
        openDocumentsManager.registerOpen(
            bookId = bookId,
            title = book?.displayTitle ?: doc.title,
            formatName = book?.format?.name ?: doc.format.name,
            progressPercent = progressPercent
        )
    }

    fun openDocumentSwitcher() {
        openDocumentsManager.openSwitcher()
    }

    fun setReaderActive(active: Boolean) {
        openDocumentsManager.setReaderActive(active)
    }

    fun addWord(word: String, definition: String? = null) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            dictionaryRepository.addWord(trimmed, definition)
        }
    }

    fun toggleChrome() {
        _uiState.update { state ->
            state.copy(
                isChromeVisible = !state.isChromeVisible,
                activePopover = ReaderPopover.NONE
            )
        }
    }

    fun openToc() {
        _uiState.update { it.copy(isTocVisible = true, activePopover = ReaderPopover.NONE) }
    }

    fun dismissToc() {
        _uiState.update { it.copy(isTocVisible = false) }
    }

    fun togglePopover(popover: ReaderPopover) {
        _uiState.update { state ->
            val next = if (state.activePopover == popover) ReaderPopover.NONE else popover
            state.copy(activePopover = next, isChromeVisible = true)
        }
    }

    fun onPageChanged(pageIndex: Int, totalPages: Int, pageStartOffset: Long, isLastPage: Boolean) {
        val state = _uiState.value
        val doc = state.document ?: return
        val effectiveOffset = if (isLastPage && doc.totalCharacterCount > 0L) {
            doc.totalCharacterCount
        } else {
            pageStartOffset
        }
        if (kotlin.math.abs(pageIndex - state.currentPageIndex) >= 3 && state.jumpReturnPage == null) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = state.currentPageIndex,
                    jumpReturnOffset = state.currentOffset
                )
            }
        }
        updateOffsetState(doc, effectiveOffset)
        val matchedPdfPage = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            state.flattenedBlocks.lastOrNull { it.block.startOffset <= effectiveOffset }?.block?.pdfPageIndex
                ?.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
        } else {
            null
        }
        _uiState.update {
            it.copy(
                currentPageIndex = matchedPdfPage ?: pageIndex,
                totalPages = totalPages.coerceAtLeast(1)
            )
        }

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(80L)
            documentRepository.updateReadingPosition(
                bookId = bookId,
                characterOffset = effectiveOffset,
                totalCharacterCount = doc.totalCharacterCount,
                pdfPageIndex = matchedPdfPage
            )
            if (isLastPage || _uiState.value.progressPercent >= 100) {
                bookRepository.setHaveRead(bookId, true)
            }
        }
    }

    fun onPdfPageChanged(pageIndex: Int, totalPages: Int) {
        val doc = _uiState.value.document ?: return
        val safeTotal = totalPages.coerceAtLeast(1)
        val clampedPage = pageIndex.coerceIn(0, safeTotal - 1)
        val prevPage = _uiState.value.currentPageIndex
        if (kotlin.math.abs(clampedPage - prevPage) >= 3 && _uiState.value.jumpReturnPage == null) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = prevPage,
                    jumpReturnOffset = _uiState.value.currentOffset
                )
            }
        }
        val exactFraction = if (safeTotal <= 1) {
            1f
        } else {
            (clampedPage.toFloat() / (safeTotal - 1).toFloat()).coerceIn(0f, 1f)
        }
        val pct = (exactFraction * 100f).roundToInt().coerceIn(0, 100)
        val isScannedPdf = doc.totalCharacterCount < 100L
        val exactBlockOffset = if (!isScannedPdf) {
            _uiState.value.flattenedBlocks
                .firstOrNull { (it.block.pdfPageIndex ?: -1) >= clampedPage }
                ?.block?.startOffset
        } else {
            null
        }
        val persistOffset = if (isScannedPdf) {
            clampedPage.toLong()
        } else {
            exactBlockOffset ?: doc.percentageToOffset(exactFraction)
        }
        val persistTotal = if (isScannedPdf) {
            (safeTotal - 1).coerceAtLeast(1).toLong()
        } else {
            doc.totalCharacterCount
        }
        val chapterTitle = doc.chapterAtOffset(persistOffset)?.title ?: doc.title

        _uiState.update {
            it.copy(
                currentPageIndex = clampedPage,
                totalPages = safeTotal,
                progressPercent = pct,
                currentOffset = persistOffset,
                currentChapterTitle = chapterTitle,
                isBookmarked = isPositionBookmarked(persistOffset)
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(80L)
            documentRepository.updateReadingPosition(
                bookId = bookId,
                characterOffset = persistOffset,
                totalCharacterCount = persistTotal,
                pdfPageIndex = clampedPage
            )
            if (pct >= 100) {
                bookRepository.setHaveRead(bookId, true)
            }
        }
    }

    fun setReflowEnabled(enabled: Boolean) {
        val state = _uiState.value
        val doc = state.document
        if (doc != null && doc.pdfPageCount > 0) {
            val fraction = if (doc.totalCharacterCount >= 100L) {
                doc.offsetToPercentage(state.currentOffset).coerceIn(0f, 1f)
            } else {
                (state.progressPercent / 100f).coerceIn(0f, 1f)
            }
            if (!enabled) {
                val targetPdfPage = (fraction * (doc.pdfPageCount - 1))
                    .roundToInt()
                    .coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
                _uiState.update {
                    it.copy(
                        currentPageIndex = targetPdfPage,
                        totalPages = doc.pdfPageCount
                    )
                }
            } else if (doc.totalCharacterCount >= 100L) {
                val targetOffset = doc.percentageToOffset(fraction)
                _uiState.update {
                    it.copy(currentOffset = targetOffset)
                }
            }
        }
        viewModelScope.launch {
            readerPreferencesDataStore.setReflowEnabled(enabled)
        }
    }

    fun setTapToTurnPages(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTapToTurnPages(enabled)
        }
    }

    fun setReaderOrientation(orientation: ReaderOrientation) {
        viewModelScope.launch {
            readerPreferencesDataStore.setReaderOrientation(orientation)
        }
    }

    fun cycleReaderOrientation(): ReaderOrientation {
        val next = when (_uiState.value.settings.readerOrientation) {
            ReaderOrientation.AUTO, ReaderOrientation.PORTRAIT -> ReaderOrientation.LANDSCAPE_LEFT
            ReaderOrientation.LANDSCAPE_LEFT -> ReaderOrientation.LANDSCAPE_RIGHT
            ReaderOrientation.LANDSCAPE_RIGHT -> ReaderOrientation.PORTRAIT
        }
        setReaderOrientation(next)
        return next
    }

    fun openBookSettings() {
        _uiState.update {
            it.copy(
                isBookSettingsVisible = true,
                activePopover = ReaderPopover.NONE
            )
        }
    }

    fun dismissBookSettings() {
        _uiState.update { it.copy(isBookSettingsVisible = false) }
    }

    fun openAboutDialog() {
        _uiState.update { it.copy(isAboutDialogVisible = true) }
    }

    fun dismissAboutDialog() {
        _uiState.update { it.copy(isAboutDialogVisible = false) }
    }

    fun setColorMode(mode: ReaderColorMode) {
        saveBookSettings { it.copy(colorMode = mode) }
    }

    fun setPageFlipStyle(style: PageFlipStyle) {
        saveBookSettings { it.copy(pageFlipStyle = style) }
    }

    fun setVolumeButtonsFlip(enabled: Boolean) {
        saveBookSettings { it.copy(volumeButtonsFlip = enabled) }
    }

    fun adjustBookFontSize(deltaSp: Float) {
        saveBookSettings { current ->
            current.copy(fontSizeSp = (current.fontSizeSp + deltaSp).coerceIn(12f, 28f))
        }
    }

    fun setBookFontFamily(family: ReaderFontFamily) {
        saveBookSettings { it.copy(fontFamily = family) }
    }

    fun setTextDirection(direction: ReaderTextDirection) {
        saveBookSettings { it.copy(textDirection = direction) }
    }

    fun setPageMarginDp(marginDp: Int) {
        saveBookSettings { it.copy(pageMarginDp = marginDp.coerceIn(8, 48)) }
    }

    fun setProgressIndicatorMode(mode: ProgressIndicatorMode) {
        saveBookSettings { it.copy(progressIndicatorMode = mode) }
    }

    private fun saveBookSettings(transform: (BookReaderSettings) -> BookReaderSettings) {
        val updated = transform(_uiState.value.bookSettings.copy(bookId = bookId))
        _uiState.update { it.copy(bookSettings = updated) }
        viewModelScope.launch {
            bookReaderSettingsRepository.saveSettings(updated)
        }
    }

    fun toggleFavorite() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            bookRepository.setFavorite(book.id, !book.isFavorite)
        }
    }

    fun toggleToRead() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            bookRepository.setToRead(book.id, !book.toRead)
        }
    }

    fun toggleHaveRead() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            bookRepository.setHaveRead(book.id, !book.haveRead)
        }
    }

    fun moveToTrash(onTrashed: () -> Unit) {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            trashRepository.moveToTrash(book.id, book.filePath)
            onTrashed()
        }
    }

    fun adjustFontSize(deltaSp: Float) = adjustBookFontSize(deltaSp)

    fun setFontFamily(family: ReaderFontFamily) = setBookFontFamily(family)

    fun onRequestHighlight(item: ReaderBlockItem) {
        _uiState.update { it.copy(selectedBlockForHighlight = item) }
    }

    fun onDismissHighlightDialog() {
        _uiState.update { it.copy(selectedBlockForHighlight = null) }
    }

    fun saveHighlight(
        item: ReaderBlockItem,
        highlightedText: String,
        note: String?,
        color: AnnotationColor
    ) {
        val trimmedText = highlightedText.trim()
        if (trimmedText.isEmpty()) {
            onDismissHighlightDialog()
            return
        }
        val trimmedNote = note?.trim()?.ifEmpty { null }
        _uiState.update { it.copy(selectedBlockForHighlight = null) }

        viewModelScope.launch {
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, item.chapterIndex)
            val blockStart = item.block.startOffset
            val idxInBlock = item.block.text.indexOf(trimmedText).coerceAtLeast(0)
            val startPos = blockStart + idxInBlock
            val endPos = startPos + trimmedText.length

            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = trimmedNote,
                    position = "$startPos:$endPos",
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveTextHighlight(
        highlightedText: String,
        color: AnnotationColor = AnnotationColor.YELLOW
    ) {
        val trimmedText = highlightedText.trim()
        if (trimmedText.isEmpty()) return
        val existing = bookAnnotations.firstOrNull {
            !it.position.startsWith("bookmark:") &&
                it.highlightedText.equals(trimmedText, ignoreCase = true)
        }
        if (existing != null) {
            updateAnnotationColor(existing, color)
            return
        }
        val state = _uiState.value
        val offset = state.currentOffset
        viewModelScope.launch {
            val chapterIndex = state.document?.chapterAtOffset(offset)?.orderIndex ?: 0
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, chapterIndex)
            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = null,
                    position = "$offset:${offset + trimmedText.length}",
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateAnnotationColor(annotation: Annotation, newColor: AnnotationColor) {
        viewModelScope.launch {
            annotationRepository.saveAnnotation(annotation.copy(color = newColor))
        }
    }

    fun toggleBookmark() {
        val state = _uiState.value
        val offset = state.currentOffset
        val existing = bookAnnotations.firstOrNull { it.position == "bookmark:$offset" }

        viewModelScope.launch {
            if (existing != null) {
                annotationRepository.deleteAnnotation(existing.id)
            } else {
                val chapterIndex = state.document?.chapterAtOffset(offset)?.orderIndex ?: 0
                val chapter = chapterRepository.getChapterByBookAndOrder(bookId, chapterIndex)
                annotationRepository.saveAnnotation(
                    Annotation(
                        bookId = bookId,
                        chapterId = chapter?.id,
                        highlightedText = state.currentChapterTitle.ifBlank { "Bookmark" },
                        note = "Bookmark at ${state.progressPercent}%",
                        position = "bookmark:$offset",
                        color = AnnotationColor.BLUE,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deleteAnnotation(annotationId: Long) {
        viewModelScope.launch {
            annotationRepository.deleteAnnotation(annotationId)
        }
    }

    fun pauseReadingSession() {
        if (!isSessionActive) return
        flushReadingSession()
        isSessionActive = false
    }

    fun resumeReadingSession() {
        sessionStartMillis = System.currentTimeMillis()
        isSessionActive = true
    }

    fun flushReadingSession() {
        if (!isSessionActive) return
        val now = System.currentTimeMillis()
        val elapsedSeconds = ((now - sessionStartMillis) / 1000L).coerceAtLeast(0L)
        sessionStartMillis = now

        val state = _uiState.value
        val doc = state.document
        applicationScope.launch {
            if (elapsedSeconds >= 5L) {
                readerPreferencesDataStore.recordReadingSession(elapsedSeconds)
            }
            if (doc != null) {
                val isScannedPdf = doc.totalCharacterCount < 100L
                val persistTotal = if (isScannedPdf) {
                    (state.totalPages - 1).coerceAtLeast(1).toLong()
                } else {
                    doc.totalCharacterCount
                }
                documentRepository.updateReadingPosition(
                    bookId = bookId,
                    characterOffset = state.currentOffset,
                    totalCharacterCount = persistTotal,
                    pdfPageIndex = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF) state.currentPageIndex else null
                )
            }
        }
    }

    private fun isPositionBookmarked(offset: Long): Boolean {
        return bookAnnotations.any { it.position == "bookmark:$offset" }
    }

    override fun onCleared() {
        super.onCleared()
        flushReadingSession()
    }
}
