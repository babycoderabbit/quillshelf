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
import com.quillshelf.reader.data.repository.DocumentRepositoryImpl
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.data.tts.TtsModelDownloadManager
import com.quillshelf.reader.data.tts.TtsModelDownloadState
import com.quillshelf.reader.data.tts.TtsPlaybackController
import com.quillshelf.reader.data.tts.TtsPlaybackState
import com.quillshelf.reader.data.tts.TtsSentence
import com.quillshelf.reader.data.tts.TtsSentenceTokenizer
import com.quillshelf.reader.data.tts.TtsVoiceCatalog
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
import com.quillshelf.reader.domain.model.ReadingProgress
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
import kotlinx.coroutines.flow.map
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
    private val ttsPlaybackController: TtsPlaybackController,
    private val ttsModelDownloadManager: TtsModelDownloadManager,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle.get<Long>("bookId"))

    private val _uiState = MutableStateFlow(ReaderUiState(bookSettings = BookReaderSettings(bookId = bookId)))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    val ttsState: StateFlow<TtsPlaybackState> = ttsPlaybackController.state
    val ttsCurrentSentence: StateFlow<TtsSentence?> = ttsPlaybackController.currentSentence
    val ttsDownloads: StateFlow<Map<String, TtsModelDownloadState>> = ttsModelDownloadManager.downloadStates

    val dictionaryWords: StateFlow<List<DictionaryEntry>> = dictionaryRepository.observeAllWords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val openDocumentsCount: StateFlow<Int> = openDocumentsManager.openDocuments
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 1
        )

    private var savePositionJob: Job? = null
    private var sessionStartMillis: Long = System.currentTimeMillis()
    private var isSessionActive: Boolean = true
    private var bookAnnotations: List<Annotation> = emptyList()
    private var currentVisibleStartOffset: Long = 0L
    private var currentVisibleEndOffset: Long = 0L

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
                val savedFraction = when {
                    doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0 ->
                        ChapterProgressHelper.computePageProgressFraction(initialPdfPage, doc.pdfPageCount)
                    savedPct > 0f -> savedPct.coerceIn(0f, 1f)
                    else -> doc.offsetToPercentage(savedOffset).coerceIn(0f, 1f)
                }
                val pct = (savedFraction * 100f).roundToInt().coerceIn(0, 100)
                val chapterTitle = doc.chapterAtOffset(savedOffset)?.title ?: doc.title
                currentVisibleStartOffset = savedOffset
                currentVisibleEndOffset = savedOffset

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        document = doc,
                        flattenedBlocks = flattened,
                        chapterStartBlockIndices = chapterStarts,
                        initialScrollBlockIndex = initialBlockIndex,
                        currentOffset = savedOffset,
                        progressPercent = pct,
                        progressFraction = savedFraction,
                        currentPageIndex = if (isScannedPdf) initialPdfPage else 0,
                        currentPdfPageIndex = initialPdfPage,
                        totalPages = if (isScannedPdf) doc.pdfPageCount else state.totalPages,
                        currentChapterTitle = chapterTitle,
                        chapterProgressList = if (isScannedPdf) {
                            ChapterProgressHelper.computeChapterProgressForPdfPage(
                                doc.chapters,
                                initialPdfPage,
                                doc.pdfPageCount
                            )
                        } else {
                            ChapterProgressHelper.computeChapterProgress(
                                doc.chapters,
                                savedOffset
                            )
                        },
                        isBookmarked = isRangeBookmarked(currentVisibleStartOffset, currentVisibleEndOffset)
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
            var lastPrewarmedVoiceId: String? = null
            readerPreferencesDataStore.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
                if (settings.ttsVoiceId != lastPrewarmedVoiceId) {
                    lastPrewarmedVoiceId = settings.ttsVoiceId
                    ttsPlaybackController.prewarmVoice(settings.ttsVoiceId)
                }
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
                        isBookmarked = isRangeBookmarked(
                            currentVisibleStartOffset,
                            currentVisibleEndOffset.coerceAtLeast(currentVisibleStartOffset)
                        )
                    )
                }
            }
        }
    }

    private suspend fun persistReadingProgress(
        characterOffset: Long,
        totalCharacterCount: Long,
        percentageFraction: Float,
        pdfPageIndex: Int?,
        allowAutoComplete: Boolean = true
    ) {
        val clampedOffset = if (totalCharacterCount > 0L) {
            characterOffset.coerceIn(0L, totalCharacterCount)
        } else {
            characterOffset.coerceAtLeast(0L)
        }
        val clampedFraction = percentageFraction.coerceIn(0f, 1f)
        val previousPct = readingProgressRepository.observeProgress(bookId)
            .firstOrNull()?.percentageComplete ?: 0f

        readingProgressRepository.saveProgress(
            ReadingProgress(
                bookId = bookId,
                textPosition = if (pdfPageIndex != null) "pdf_page:$pdfPageIndex" else "offset:$clampedOffset",
                characterOffset = clampedOffset,
                percentageComplete = clampedFraction,
                lastReadTimestamp = System.currentTimeMillis()
            )
        )
        if (allowAutoComplete &&
            previousPct < DocumentRepositoryImpl.HAVE_READ_THRESHOLD &&
            clampedFraction >= DocumentRepositoryImpl.HAVE_READ_THRESHOLD
        ) {
            bookRepository.setHaveRead(bookId, true)
        }
    }

    fun onVisibleBlockChanged(
        firstVisibleIndex: Int,
        isAtBottom: Boolean = false,
        pageIndex: Int? = null,
        totalPages: Int? = null
    ) {
        val state = _uiState.value
        val doc = state.document ?: return
        val item = state.flattenedBlocks.getOrNull(firstVisibleIndex) ?: return
        val newOffset = if (isAtBottom && doc.totalCharacterCount > 0L) {
            doc.totalCharacterCount
        } else {
            item.block.startOffset
        }
        val blockEnd = item.block.startOffset + item.block.text.length
        currentVisibleStartOffset = item.block.startOffset
        currentVisibleEndOffset = blockEnd.coerceAtLeast(item.block.startOffset)

        val matchedPdfPage = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            (item.block.pdfPageIndex ?: state.flattenedBlocks
                .take(firstVisibleIndex + 1)
                .lastOrNull { it.block.pdfPageIndex != null }
                ?.block?.pdfPageIndex)
                ?.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
        } else {
            null
        }

        val effectiveTotalPages = (totalPages ?: state.flattenedBlocks.size).coerceAtLeast(1)
        val effectivePageIndex = (pageIndex ?: firstVisibleIndex).coerceIn(0, effectiveTotalPages - 1)
        val exactFraction = if (isAtBottom) {
            1f
        } else if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            ChapterProgressHelper.computePageProgressFraction(
                (matchedPdfPage ?: state.currentPdfPageIndex).coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0)),
                doc.pdfPageCount
            )
        } else {
            ChapterProgressHelper.computePageProgressFraction(effectivePageIndex, effectiveTotalPages)
        }
        val pct = (exactFraction * 100f).roundToInt().coerceIn(0, 100)

        val unchanged = newOffset == state.currentOffset &&
            effectivePageIndex == state.currentPageIndex &&
            effectiveTotalPages == state.totalPages &&
            pct == state.progressPercent &&
            (matchedPdfPage == null || matchedPdfPage == state.currentPdfPageIndex) &&
            !isAtBottom
        if (unchanged) return

        val chapterTitle = doc.chapterAtOffset(newOffset)?.title ?: doc.title
        _uiState.update { s ->
            s.copy(
                currentOffset = newOffset,
                currentPageIndex = effectivePageIndex,
                totalPages = effectiveTotalPages,
                currentPdfPageIndex = matchedPdfPage ?: s.currentPdfPageIndex,
                progressPercent = pct,
                progressFraction = exactFraction,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                    doc.chapters,
                    newOffset
                ),
                isBookmarked = isRangeBookmarked(currentVisibleStartOffset, currentVisibleEndOffset)
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(250L)
            persistReadingProgress(
                characterOffset = newOffset,
                totalCharacterCount = doc.totalCharacterCount,
                percentageFraction = exactFraction,
                pdfPageIndex = matchedPdfPage,
                allowAutoComplete = effectiveTotalPages > 1
            )
        }
    }

    fun resolveTargetPdfPage(chapter: DocumentChapter): Int {
        val doc = _uiState.value.document ?: return 0
        if (doc.pdfPageCount <= 0) return 0
        val maxPage = (doc.pdfPageCount - 1).coerceAtLeast(0)
        return chapter.blocks.firstNotNullOfOrNull { it.pdfPageIndex }
            ?.coerceIn(0, maxPage)
            ?: if (doc.totalCharacterCount > 0L) {
                (doc.offsetToPercentage(chapter.startOffset) * maxPage)
                    .roundToInt()
                    .coerceIn(0, maxPage)
            } else {
                0
            }
    }

    fun jumpToChapter(chapter: DocumentChapter, isOriginalPdf: Boolean = false): Int? {
        val state = _uiState.value
        val doc = state.document ?: return null
        val targetBlockIndex = state.chapterStartBlockIndices[chapter.orderIndex] ?: return null
        val fromPage = if (isOriginalPdf) state.currentPdfPageIndex else state.currentPageIndex
        if (fromPage >= 0 && state.currentOffset != chapter.startOffset) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = fromPage,
                    jumpReturnOffset = state.currentOffset,
                    jumpReturnIsPdf = isOriginalPdf
                )
            }
        }
        if (isOriginalPdf && doc.pdfPageCount > 0) {
            val targetPdfPage = resolveTargetPdfPage(chapter)
            currentVisibleStartOffset = chapter.startOffset
            currentVisibleEndOffset = chapter.startOffset
            _uiState.update {
                it.copy(
                    currentPdfPageIndex = targetPdfPage,
                    isTocVisible = false
                )
            }
            updateOffsetState(doc, chapter.startOffset, pdfPageIndex = targetPdfPage)
            applicationScope.launch {
                documentRepository.updateReadingPosition(
                    bookId = bookId,
                    characterOffset = chapter.startOffset,
                    totalCharacterCount = doc.totalCharacterCount,
                    pdfPageIndex = targetPdfPage
                )
            }
        } else {
            val targetPdfPage = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF) {
                chapter.blocks.firstNotNullOfOrNull { it.pdfPageIndex }
            } else {
                null
            }
            currentVisibleStartOffset = chapter.startOffset
            currentVisibleEndOffset = chapter.startOffset
            if (targetPdfPage != null) {
                _uiState.update { it.copy(currentPdfPageIndex = targetPdfPage) }
            }
            updateOffsetState(doc, chapter.startOffset, pdfPageIndex = targetPdfPage)
            _uiState.update { it.copy(isTocVisible = false) }
            applicationScope.launch {
                documentRepository.updateReadingPosition(
                    bookId = bookId,
                    characterOffset = chapter.startOffset,
                    totalCharacterCount = doc.totalCharacterCount,
                    pdfPageIndex = targetPdfPage
                )
            }
        }
        return targetBlockIndex
    }

    fun recordJumpFrom(fromPage: Int, toPage: Int, isOriginalPdf: Boolean = false) {
        if (kotlin.math.abs(toPage - fromPage) < 2) return
        val state = _uiState.value
        _uiState.update {
            it.copy(
                jumpReturnPage = fromPage,
                jumpReturnOffset = state.currentOffset,
                jumpReturnIsPdf = isOriginalPdf
            )
        }
    }

    fun dismissJumpReturn() {
        _uiState.update {
            it.copy(jumpReturnPage = null, jumpReturnOffset = null, jumpReturnIsPdf = false)
        }
    }

    fun consumeJumpReturn(): Triple<Int, Long?, Boolean>? {
        val state = _uiState.value
        val page = state.jumpReturnPage ?: return null
        val result = Triple(page, state.jumpReturnOffset, state.jumpReturnIsPdf)
        _uiState.update {
            it.copy(jumpReturnPage = null, jumpReturnOffset = null, jumpReturnIsPdf = false)
        }
        return result
    }

    private fun updateOffsetState(doc: Document, offset: Long, pdfPageIndex: Int? = null) {
        val fraction = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            val safePage = (pdfPageIndex ?: _uiState.value.currentPdfPageIndex)
                .coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
            ChapterProgressHelper.computePageProgressFraction(safePage, doc.pdfPageCount)
        } else {
            doc.offsetToPercentage(offset).coerceIn(0f, 1f)
        }
        val pct = (fraction * 100f).roundToInt().coerceIn(0, 100)
        val chapterTitle = doc.chapterAtOffset(offset)?.title ?: doc.title
        _uiState.update { state ->
            state.copy(
                currentOffset = offset,
                progressPercent = pct,
                progressFraction = fraction,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                    doc.chapters,
                    offset
                ),
                isBookmarked = isRangeBookmarked(
                    currentVisibleStartOffset.coerceAtMost(offset),
                    currentVisibleEndOffset.coerceAtLeast(offset)
                )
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
        openDocumentsManager.setReaderActive(active, bookId)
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

    fun onPageChanged(
        pageIndex: Int,
        totalPages: Int,
        pageStartOffset: Long,
        isLastPage: Boolean,
        pageEndOffset: Long = pageStartOffset
    ) {
        val state = _uiState.value
        val doc = state.document ?: return
        val safeTotal = totalPages.coerceAtLeast(1)
        val clampedPage = pageIndex.coerceIn(0, safeTotal - 1)
        val effectiveOffset = if (isLastPage && doc.totalCharacterCount > 0L) {
            doc.totalCharacterCount
        } else {
            pageStartOffset
        }
        currentVisibleStartOffset = pageStartOffset
        currentVisibleEndOffset = pageEndOffset.coerceAtLeast(pageStartOffset)

        if (kotlin.math.abs(clampedPage - state.currentPageIndex) >= 3 && state.jumpReturnPage == null) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = state.currentPageIndex,
                    jumpReturnOffset = state.currentOffset,
                    jumpReturnIsPdf = false
                )
            }
        }
        val matchedPdfPage = if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            if (isLastPage) {
                (doc.pdfPageCount - 1).coerceAtLeast(0)
            } else {
                state.flattenedBlocks
                    .lastOrNull { it.block.startOffset <= effectiveOffset && it.block.pdfPageIndex != null }
                    ?.block?.pdfPageIndex
                    ?.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0))
            }
        } else {
            null
        }
        val exactFraction = if (isLastPage) {
            1f
        } else if (doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF && doc.pdfPageCount > 0) {
            ChapterProgressHelper.computePageProgressFraction(
                (matchedPdfPage ?: state.currentPdfPageIndex).coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0)),
                doc.pdfPageCount
            )
        } else {
            ChapterProgressHelper.computePageProgressFraction(clampedPage, safeTotal)
        }
        val pct = (exactFraction * 100f).roundToInt().coerceIn(0, 100)
        val chapterTitle = doc.chapterAtOffset(effectiveOffset)?.title ?: doc.title
        _uiState.update {
            it.copy(
                currentOffset = effectiveOffset,
                progressPercent = pct,
                progressFraction = exactFraction,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                    doc.chapters,
                    effectiveOffset
                ),
                isBookmarked = isRangeBookmarked(
                    currentVisibleStartOffset.coerceAtMost(effectiveOffset),
                    currentVisibleEndOffset.coerceAtLeast(effectiveOffset)
                ),
                currentPageIndex = clampedPage,
                currentPdfPageIndex = matchedPdfPage ?: it.currentPdfPageIndex,
                totalPages = safeTotal
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(80L)
            persistReadingProgress(
                characterOffset = effectiveOffset,
                totalCharacterCount = doc.totalCharacterCount,
                percentageFraction = exactFraction,
                pdfPageIndex = matchedPdfPage,
                allowAutoComplete = safeTotal > 1
            )
        }
    }

    fun onPdfPageChanged(pageIndex: Int, totalPages: Int) {
        val state = _uiState.value
        val doc = state.document ?: return
        val safeTotal = totalPages.coerceAtLeast(1)
        val clampedPage = pageIndex.coerceIn(0, safeTotal - 1)
        val prevPage = state.currentPdfPageIndex
        if (kotlin.math.abs(clampedPage - prevPage) >= 3 && state.jumpReturnPage == null) {
            _uiState.update {
                it.copy(
                    jumpReturnPage = prevPage,
                    jumpReturnOffset = state.currentOffset,
                    jumpReturnIsPdf = true
                )
            }
        }
        val exactFraction = ChapterProgressHelper.computePageProgressFraction(clampedPage, safeTotal)
        val pct = (exactFraction * 100f).roundToInt().coerceIn(0, 100)
        val isScannedPdf = doc.totalCharacterCount < 100L
        val exactBlock = if (!isScannedPdf) {
            state.flattenedBlocks.firstOrNull { (it.block.pdfPageIndex ?: -1) >= clampedPage }?.block
        } else {
            null
        }
        val lastBlockOnPage = if (!isScannedPdf) {
            state.flattenedBlocks.lastOrNull { (it.block.pdfPageIndex ?: -1) == clampedPage }?.block
        } else {
            null
        }
        val persistOffset = if (isScannedPdf) {
            clampedPage.toLong()
        } else {
            exactBlock?.startOffset ?: doc.percentageToOffset(exactFraction)
        }
        val persistTotal = if (isScannedPdf) {
            (safeTotal - 1).coerceAtLeast(1).toLong()
        } else {
            doc.totalCharacterCount
        }
        currentVisibleStartOffset = persistOffset
        currentVisibleEndOffset = if (!isScannedPdf && lastBlockOnPage != null) {
            (lastBlockOnPage.startOffset + lastBlockOnPage.text.length).coerceAtLeast(persistOffset)
        } else {
            persistOffset
        }
        val chapterTitle = doc.chapterAtOffset(persistOffset)?.title ?: doc.title

        _uiState.update {
            it.copy(
                currentPdfPageIndex = clampedPage,
                currentPageIndex = if (isScannedPdf) clampedPage else it.currentPageIndex,
                totalPages = if (isScannedPdf) safeTotal else it.totalPages,
                progressPercent = pct,
                progressFraction = exactFraction,
                currentOffset = persistOffset,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgressForPdfPage(
                    doc.chapters,
                    clampedPage,
                    safeTotal
                ),
                isBookmarked = isRangeBookmarked(currentVisibleStartOffset, currentVisibleEndOffset)
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(80L)
            persistReadingProgress(
                characterOffset = persistOffset,
                totalCharacterCount = persistTotal,
                percentageFraction = exactFraction,
                pdfPageIndex = clampedPage,
                allowAutoComplete = safeTotal > 1
            )
        }
    }

    fun setReflowEnabled(enabled: Boolean) {
        val state = _uiState.value
        val doc = state.document
        flushReadingProgress()
        _uiState.update {
            it.copy(
                jumpReturnPage = null,
                jumpReturnOffset = null,
                jumpReturnIsPdf = false
            )
        }
        if (doc != null && doc.pdfPageCount > 0) {
            val maxPdfPage = (doc.pdfPageCount - 1).coerceAtLeast(0)
            if (!enabled) {
                val safePdfPage = state.currentPdfPageIndex.coerceIn(0, maxPdfPage)
                val exactFraction = ChapterProgressHelper.computePageProgressFraction(safePdfPage, doc.pdfPageCount)
                val matchedOffset = if (doc.totalCharacterCount >= 100L) {
                    state.flattenedBlocks
                        .firstOrNull { (it.block.pdfPageIndex ?: -1) >= safePdfPage }
                        ?.block?.startOffset ?: state.currentOffset
                } else {
                    safePdfPage.toLong()
                }
                _uiState.update {
                    it.copy(
                        currentPdfPageIndex = safePdfPage,
                        currentOffset = matchedOffset,
                        progressFraction = exactFraction,
                        progressPercent = (exactFraction * 100f).roundToInt().coerceIn(0, 100),
                        chapterProgressList = ChapterProgressHelper.computeChapterProgressForPdfPage(
                            doc.chapters,
                            safePdfPage,
                            doc.pdfPageCount
                        )
                    )
                }
            } else if (doc.totalCharacterCount >= 100L) {
                val safePdfPage = state.currentPdfPageIndex.coerceIn(0, maxPdfPage)
                val targetFraction = ChapterProgressHelper.computePageProgressFraction(safePdfPage, doc.pdfPageCount)
                val exactBlockIndex = state.flattenedBlocks
                    .indexOfFirst { (it.block.pdfPageIndex ?: -1) >= safePdfPage }
                    .takeIf { it >= 0 }
                    ?: state.flattenedBlocks
                        .indexOfLast { (it.block.pdfPageIndex ?: -1) <= safePdfPage && it.block.pdfPageIndex != null }
                        .takeIf { it >= 0 }
                    ?: state.flattenedBlocks
                        .indexOfLast { it.block.startOffset <= doc.percentageToOffset(targetFraction) }
                        .coerceAtLeast(0)
                val exactBlock = state.flattenedBlocks.getOrNull(exactBlockIndex)?.block
                val targetOffset = exactBlock?.startOffset ?: doc.percentageToOffset(targetFraction)
                val chapterTitle = doc.chapterAtOffset(targetOffset)?.title ?: doc.title
                currentVisibleStartOffset = targetOffset
                currentVisibleEndOffset = if (exactBlock != null) {
                    (exactBlock.startOffset + exactBlock.text.length).coerceAtLeast(targetOffset)
                } else {
                    targetOffset
                }
                _uiState.update {
                    it.copy(
                        currentPdfPageIndex = safePdfPage,
                        initialScrollBlockIndex = exactBlockIndex,
                        currentOffset = targetOffset,
                        progressFraction = targetFraction,
                        progressPercent = (targetFraction * 100f).roundToInt().coerceIn(0, 100),
                        currentChapterTitle = chapterTitle,
                        chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                            doc.chapters,
                            targetOffset
                        ),
                        isBookmarked = isRangeBookmarked(currentVisibleStartOffset, currentVisibleEndOffset)
                    )
                }
            }
        }
        viewModelScope.launch {
            readerPreferencesDataStore.setReflowEnabled(enabled)
        }
    }

    fun setDocxReflowEnabled(enabled: Boolean) {
        flushReadingProgress()
        _uiState.update {
            it.copy(
                jumpReturnPage = null,
                jumpReturnOffset = null,
                jumpReturnIsPdf = false
            )
        }
        viewModelScope.launch {
            readerPreferencesDataStore.setDocxReflowEnabled(enabled)
        }
    }

    fun onDocxProgressFractionChanged(fraction: Float) {
        val state = _uiState.value
        val doc = state.document ?: return
        val clamped = fraction.coerceIn(0f, 1f)
        val newOffset = doc.percentageToOffset(clamped)
        val pct = (clamped * 100f).roundToInt().coerceIn(0, 100)
        val chapterTitle = doc.chapterAtOffset(newOffset)?.title ?: doc.title

        currentVisibleStartOffset = newOffset
        currentVisibleEndOffset = newOffset

        _uiState.update { s ->
            val maxPageIdx = (s.totalPages - 1).coerceAtLeast(0)
            val syncedPageIndex = (clamped * maxPageIdx).roundToInt().coerceIn(0, maxPageIdx)
            s.copy(
                currentOffset = newOffset,
                currentPageIndex = syncedPageIndex,
                progressPercent = pct,
                progressFraction = clamped,
                currentChapterTitle = chapterTitle,
                chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                    doc.chapters,
                    newOffset
                ),
                isBookmarked = isRangeBookmarked(newOffset, newOffset)
            )
        }
        registerOpenDocument(doc = doc, progressPercent = pct)

        savePositionJob?.cancel()
        savePositionJob = applicationScope.launch {
            delay(200L)
            persistReadingProgress(
                characterOffset = newOffset,
                totalCharacterCount = doc.totalCharacterCount,
                percentageFraction = clamped,
                pdfPageIndex = null,
                allowAutoComplete = doc.totalCharacterCount > 0L
            )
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
            openDocumentsManager.closeDocument(book.id)
            trashRepository.moveToTrash(book.id, book.filePath)
            onTrashed()
        }
    }

    fun adjustFontSize(deltaSp: Float) = adjustBookFontSize(deltaSp)

    fun setFontFamily(family: ReaderFontFamily) = setBookFontFamily(family)

    fun onRequestHighlight(
        item: ReaderBlockItem,
        initialText: String? = null,
        explicitPosition: String? = null
    ) {
        _uiState.update {
            it.copy(
                selectedBlockForHighlight = item,
                highlightInitialText = initialText?.trim()?.ifEmpty { null },
                highlightExplicitPosition = explicitPosition
            )
        }
    }

    fun onDismissHighlightDialog() {
        _uiState.update {
            it.copy(
                selectedBlockForHighlight = null,
                highlightInitialText = null,
                highlightExplicitPosition = null
            )
        }
    }

    fun saveHighlight(
        item: ReaderBlockItem,
        highlightedText: String,
        note: String?,
        color: AnnotationColor,
        isOriginalPdf: Boolean = false,
        pdfPageIndex: Int? = null,
        explicitPosition: String? = null
    ) {
        val trimmedText = highlightedText.trim()
        if (trimmedText.isEmpty()) {
            onDismissHighlightDialog()
            return
        }
        val trimmedNote = note?.trim()?.ifEmpty { null }
        _uiState.update {
            it.copy(
                selectedBlockForHighlight = null,
                highlightInitialText = null,
                highlightExplicitPosition = null
            )
        }

        viewModelScope.launch {
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, item.chapterIndex)
            val resolvedPosition = when {
                !explicitPosition.isNullOrBlank() -> explicitPosition
                isOriginalPdf -> {
                    val targetPage = pdfPageIndex ?: item.block.pdfPageIndex ?: _uiState.value.currentPdfPageIndex
                    "pdf_page:$targetPage"
                }
                else -> {
                    val blockStart = item.block.startOffset
                    val idxInBlock = item.block.text.indexOf(trimmedText).coerceAtLeast(0)
                    val startPos = blockStart + idxInBlock
                    val endPos = startPos + trimmedText.length
                    "$startPos:$endPos"
                }
            }

            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = trimmedNote,
                    position = resolvedPosition,
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveTextHighlight(
        highlightedText: String,
        color: AnnotationColor = AnnotationColor.YELLOW,
        isOriginalPdf: Boolean = false
    ) {
        val trimmedText = highlightedText.trim()
        if (trimmedText.isEmpty()) return
        val state = _uiState.value
        val matchedBlock = findMatchingBlockForText(state, trimmedText, isOriginalPdf)
        val exactPos = if (isOriginalPdf) {
            "pdf_page:${state.currentPdfPageIndex}"
        } else if (matchedBlock != null) {
            val idxInBlock = matchedBlock.block.text.indexOf(trimmedText)
            if (idxInBlock >= 0) {
                val startPos = matchedBlock.block.startOffset + idxInBlock
                "$startPos:${startPos + trimmedText.length}"
            } else {
                "${matchedBlock.block.startOffset}:${matchedBlock.block.startOffset + trimmedText.length}"
            }
        } else {
            val offset = state.currentOffset
            "$offset:${offset + trimmedText.length}"
        }
        val existing = bookAnnotations.firstOrNull {
            !it.position.startsWith("bookmark:") &&
                it.position == exactPos &&
                it.highlightedText.equals(trimmedText, ignoreCase = true)
        }
        if (existing != null) {
            updateAnnotationColor(existing, color)
            return
        }
        val offset = matchedBlock?.block?.startOffset ?: state.currentOffset
        viewModelScope.launch {
            val chapterIndex = matchedBlock?.chapterIndex
                ?: state.document?.chapterAtOffset(offset)?.orderIndex
                ?: 0
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, chapterIndex)
            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = null,
                    position = exactPos,
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    private fun findMatchingBlockForText(
        state: ReaderUiState,
        text: String,
        isOriginalPdf: Boolean
    ): ReaderBlockItem? {
        if (state.flattenedBlocks.isEmpty()) return null
        if (isOriginalPdf) {
            return state.flattenedBlocks.firstOrNull {
                it.block.pdfPageIndex == state.currentPdfPageIndex &&
                    it.block.text.contains(text, ignoreCase = false)
            } ?: state.flattenedBlocks.firstOrNull {
                it.block.pdfPageIndex == state.currentPdfPageIndex
            }
        }
        val nearStart = currentVisibleStartOffset
        val nearEnd = currentVisibleEndOffset.coerceAtLeast(nearStart)
        val exactVisible = state.flattenedBlocks.firstOrNull {
            val bStart = it.block.startOffset
            val bEnd = bStart + it.block.text.length
            bEnd >= nearStart && bStart <= nearEnd && it.block.text.contains(text)
        }
        if (exactVisible != null) return exactVisible

        val targetOffset = state.currentOffset
        return state.flattenedBlocks
            .filter { it.block.text.contains(text) }
            .minByOrNull { block ->
                val bStart = block.block.startOffset
                val bEnd = bStart + block.block.text.length
                when {
                    targetOffset in bStart..bEnd -> 0L
                    targetOffset < bStart -> bStart - targetOffset
                    else -> targetOffset - bEnd
                }
            }
    }

    fun saveExactHighlight(
        item: ReaderBlockItem,
        startCharIndex: Int,
        endCharIndex: Int,
        color: AnnotationColor = AnnotationColor.YELLOW,
        note: String? = null
    ) {
        val text = item.block.text
        val safeStart = startCharIndex.coerceIn(0, text.length)
        val safeEnd = endCharIndex.coerceIn(safeStart, text.length)
        val rawSlice = text.substring(safeStart, safeEnd)
        val trimmedText = rawSlice.trim()
        if (trimmedText.isEmpty()) return

        val leadingTrim = rawSlice.indexOf(trimmedText).coerceAtLeast(0)
        val startPos = item.block.startOffset + safeStart + leadingTrim
        val endPos = startPos + trimmedText.length
        val exactPos = "$startPos:$endPos"
        val trimmedNote = note?.trim()?.ifEmpty { null }

        val existing = bookAnnotations.firstOrNull {
            !it.position.startsWith("bookmark:") && it.position == exactPos
        }
        if (existing != null) {
            updateAnnotation(
                annotation = existing,
                highlightedText = trimmedText,
                note = trimmedNote ?: existing.note,
                color = color
            )
            return
        }

        viewModelScope.launch {
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, item.chapterIndex)
            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = trimmedNote,
                    position = exactPos,
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveMultiBlockHighlight(
        startItem: ReaderBlockItem,
        startCharIndex: Int,
        endItem: ReaderBlockItem,
        endCharIndex: Int,
        combinedText: String,
        color: AnnotationColor = AnnotationColor.YELLOW,
        note: String? = null
    ) {
        if (startItem.id == endItem.id) {
            saveExactHighlight(
                item = startItem,
                startCharIndex = startCharIndex,
                endCharIndex = endCharIndex,
                color = color,
                note = note
            )
            return
        }
        val trimmedText = combinedText.trim()
        if (trimmedText.isEmpty()) return

        val sText = startItem.block.text
        val eText = endItem.block.text
        val safeStart = startCharIndex.coerceIn(0, sText.length)
        val safeEnd = endCharIndex.coerceIn(0, eText.length)
        val startPos = startItem.block.startOffset + safeStart
        val endPos = endItem.block.startOffset + safeEnd
        if (endPos <= startPos) return

        val exactPos = "$startPos:$endPos"
        val trimmedNote = note?.trim()?.ifEmpty { null }

        val existing = bookAnnotations.firstOrNull {
            !it.position.startsWith("bookmark:") && it.position == exactPos
        }
        if (existing != null) {
            updateAnnotation(
                annotation = existing,
                highlightedText = trimmedText,
                note = trimmedNote ?: existing.note,
                color = color
            )
            return
        }

        viewModelScope.launch {
            val chapter = chapterRepository.getChapterByBookAndOrder(bookId, startItem.chapterIndex)
            annotationRepository.saveAnnotation(
                Annotation(
                    bookId = bookId,
                    chapterId = chapter?.id,
                    highlightedText = trimmedText,
                    note = trimmedNote,
                    position = exactPos,
                    color = color,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateAnnotation(
        annotation: Annotation,
        highlightedText: String,
        note: String?,
        color: AnnotationColor
    ) {
        val trimmedText = highlightedText.trim().ifEmpty { annotation.highlightedText }
        val trimmedNote = note?.trim()?.ifEmpty { null }
        viewModelScope.launch {
            annotationRepository.saveAnnotation(
                annotation.copy(
                    highlightedText = trimmedText,
                    note = trimmedNote,
                    color = color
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
        val rangeStart = currentVisibleStartOffset.coerceAtMost(offset)
        val rangeEnd = currentVisibleEndOffset.coerceAtLeast(offset)
        val existing = bookAnnotations.firstOrNull { ann ->
            if (!ann.position.startsWith("bookmark:")) return@firstOrNull false
            val pos = ann.position.removePrefix("bookmark:").toLongOrNull() ?: return@firstOrNull false
            pos in rangeStart..rangeEnd
        }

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

    fun restoreAnnotation(annotation: Annotation) {
        viewModelScope.launch {
            annotationRepository.saveAnnotation(annotation.copy(id = 0L))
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
                val isPdf = doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF
                val isScannedPdf = isPdf && doc.pdfPageCount > 0 && doc.totalCharacterCount < 100L
                val persistOffset = if (isScannedPdf) {
                    state.currentPdfPageIndex.toLong()
                } else {
                    state.currentOffset
                }
                val persistTotal = if (isScannedPdf) {
                    (doc.pdfPageCount - 1).coerceAtLeast(1).toLong()
                } else {
                    doc.totalCharacterCount
                }
                val persistFraction = if (isPdf && doc.pdfPageCount > 0) {
                    ChapterProgressHelper.computePageProgressFraction(
                        state.currentPdfPageIndex.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0)),
                        doc.pdfPageCount
                    )
                } else {
                    state.progressFraction.coerceIn(0f, 1f)
                }
                val effectiveTotalPages = if (isPdf) doc.pdfPageCount else state.totalPages
                persistReadingProgress(
                    characterOffset = persistOffset,
                    totalCharacterCount = persistTotal,
                    percentageFraction = persistFraction,
                    pdfPageIndex = if (isPdf) state.currentPdfPageIndex else null,
                    allowAutoComplete = effectiveTotalPages > 1
                )
            }
        }
    }

    private fun isRangeBookmarked(startOffset: Long, endOffset: Long): Boolean {
        val safeStart = startOffset.coerceAtMost(endOffset)
        val safeEnd = endOffset.coerceAtLeast(startOffset)
        return bookAnnotations.any { ann ->
            if (!ann.position.startsWith("bookmark:")) return@any false
            val pos = ann.position.removePrefix("bookmark:").toLongOrNull() ?: return@any false
            pos in safeStart..safeEnd
        }
    }

    fun flushReadingProgress() {
        savePositionJob?.cancel()
        savePositionJob = null
        val state = _uiState.value
        val doc = state.document ?: return
        val isPdf = doc.format == com.quillshelf.reader.domain.model.BookFormat.PDF
        val isScannedPdf = isPdf && doc.pdfPageCount > 0 && doc.totalCharacterCount < 100L
        val persistOffset = if (isScannedPdf) {
            state.currentPdfPageIndex.toLong()
        } else {
            state.currentOffset
        }
        val persistTotal = if (isScannedPdf) {
            (doc.pdfPageCount - 1).coerceAtLeast(1).toLong()
        } else {
            doc.totalCharacterCount
        }
        val persistFraction = if (isPdf && doc.pdfPageCount > 0) {
            ChapterProgressHelper.computePageProgressFraction(
                state.currentPdfPageIndex.coerceIn(0, (doc.pdfPageCount - 1).coerceAtLeast(0)),
                doc.pdfPageCount
            )
        } else {
            state.progressFraction.coerceIn(0f, 1f)
        }
        val effectiveTotalPages = if (isPdf) doc.pdfPageCount else state.totalPages
        applicationScope.launch {
            persistReadingProgress(
                characterOffset = persistOffset,
                totalCharacterCount = persistTotal,
                percentageFraction = persistFraction,
                pdfPageIndex = if (isPdf) state.currentPdfPageIndex else null,
                allowAutoComplete = effectiveTotalPages > 1
            )
        }
    }

    fun isSelectedVoiceReady(): Boolean {
        val voiceId = _uiState.value.settings.ttsVoiceId
        if (voiceId == TtsVoiceCatalog.SYSTEM_DEFAULT_VOICE_ID) return true
        return ttsModelDownloadManager.isVoiceAvailable(voiceId)
    }

    fun startTtsFromCurrentPosition(
        startBlockIndex: Int = 0,
        startCharOffset: Int = 0,
        pdfPageIndex: Int? = null,
        exactBlockProvided: Boolean = false
    ) {
        val state = _uiState.value
        val blocks = state.flattenedBlocks
        if (blocks.isEmpty()) {
            ttsPlaybackController.reportError(
                "No readable text found on this page. Scanned image PDFs cannot be read aloud yet."
            )
            return
        }

        val sentences = mutableListOf<TtsSentence>()
        var targetSentenceIdx = 0
        var matchedTarget = false

        val clampedStartBlock = if (!exactBlockProvided && pdfPageIndex != null) {
            blocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= pdfPageIndex }
                .takeIf { it >= 0 }
                ?: startBlockIndex.coerceIn(0, blocks.lastIndex)
        } else {
            startBlockIndex.coerceIn(0, blocks.lastIndex)
        }

        for (bIdx in clampedStartBlock..blocks.lastIndex) {
            val block = blocks[bIdx].block
            val text = block.text
            if (text.isBlank()) continue
            val blockSentences = TtsSentenceTokenizer.tokenize(
                text = text,
                blockIndex = bIdx,
                startSentenceIndex = sentences.size,
                pdfPageIndex = block.pdfPageIndex
            ).toMutableList()
            if (!matchedTarget && bIdx >= clampedStartBlock && blockSentences.isNotEmpty()) {
                val offsetMatch = if (startCharOffset > 0 && bIdx == clampedStartBlock) {
                    blockSentences.indexOfFirst { it.endCharInBlock > startCharOffset }.takeIf { it >= 0 } ?: 0
                } else {
                    0
                }
                if (startCharOffset > 0 && bIdx == clampedStartBlock) {
                    val target = blockSentences[offsetMatch]
                    if (startCharOffset > target.startCharInBlock && startCharOffset < target.endCharInBlock) {
                        var wordStart = startCharOffset.coerceIn(target.startCharInBlock, text.length)
                        while (wordStart > target.startCharInBlock && !text[wordStart - 1].isWhitespace()) {
                            wordStart--
                        }
                        val slicedText = text.substring(wordStart, target.endCharInBlock.coerceAtMost(text.length))
                            .replace(Regex("""\s+"""), " ")
                            .trim()
                        if (slicedText.any { it.isLetterOrDigit() }) {
                            blockSentences[offsetMatch] = target.copy(
                                text = slicedText,
                                startCharInBlock = wordStart
                            )
                        }
                    }
                }
                targetSentenceIdx = sentences.size + offsetMatch
                matchedTarget = true
            }
            sentences.addAll(blockSentences)
        }

        if (sentences.isEmpty()) {
            ttsPlaybackController.reportError(
                "No readable text found on this page. Scanned image PDFs cannot be read aloud yet."
            )
            return
        }
        val title = state.book?.displayTitle ?: state.document?.title.orEmpty()
        ttsPlaybackController.startReading(
            bookId = bookId.toString(),
            bookTitle = title,
            coverPath = state.book?.coverImagePath,
            sentences = sentences,
            startIndex = targetSentenceIdx.coerceIn(0, sentences.lastIndex),
            voiceId = state.settings.ttsVoiceId,
            speed = state.settings.ttsSpeed
        )
    }

    fun startTtsFromText(
        text: String,
        blockIndex: Int = 0,
        pdfPageIndex: Int? = null
    ) {
        val state = _uiState.value
        val blocks = state.flattenedBlocks
        val rawSnippet = text.trim()
        val normalizedSnippet = rawSnippet.replace(Regex("""\s+"""), " ")
        val shortPrefix = normalizedSnippet.split(" ").take(5).joinToString(" ")

        fun buildBoundaryRegex(snippet: String): Regex? {
            val words = snippet.split(Regex("""\s+""")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return null
            val core = words.joinToString("""\s+""") { Regex.escape(it) }
            val leading = if (words.first().first().isLetterOrDigit()) """\b""" else ""
            val trailing = if (words.last().last().isLetterOrDigit()) """\b""" else ""
            return runCatching {
                Regex(leading + core + trailing, RegexOption.IGNORE_CASE)
            }.getOrNull()
        }

        fun findCharOffsetInBlock(blockText: String): Int {
            if (normalizedSnippet.isNotEmpty()) {
                val match = buildBoundaryRegex(normalizedSnippet)?.find(blockText)
                if (match != null) return match.range.first
            }
            if (shortPrefix.length >= 4) {
                val match = buildBoundaryRegex(shortPrefix)?.find(blockText)
                if (match != null) return match.range.first
            }
            return blockText.indexOf(rawSnippet, ignoreCase = true)
        }

        if (blocks.isNotEmpty() && normalizedSnippet.isNotEmpty()) {
            val candidateIndices = when {
                pdfPageIndex != null -> {
                    val onPage = blocks.indices.filter { blocks[it].block.pdfPageIndex == pdfPageIndex }
                    val nearby = blocks.indices.filter {
                        val p = blocks[it].block.pdfPageIndex
                        p != null && p in (pdfPageIndex - 1)..(pdfPageIndex + 1)
                    }
                    (onPage + nearby).distinct()
                }
                blockIndex in blocks.indices -> listOf(blockIndex) + blocks.indices.filter { it != blockIndex }
                else -> blocks.indices.toList()
            }
            var matchedBlockIdx: Int? = null
            var matchedCharOffset = 0
            for (idx in candidateIndices) {
                val foundOffset = findCharOffsetInBlock(blocks[idx].block.text)
                if (foundOffset >= 0) {
                    matchedBlockIdx = idx
                    matchedCharOffset = foundOffset
                    break
                }
            }
            if (matchedBlockIdx == null && pdfPageIndex != null) {
                matchedBlockIdx = blocks.indexOfFirst { (it.block.pdfPageIndex ?: -1) >= pdfPageIndex }
                    .takeIf { it >= 0 }
                matchedCharOffset = 0
            }
            if (matchedBlockIdx != null && matchedBlockIdx in blocks.indices) {
                startTtsFromCurrentPosition(
                    startBlockIndex = matchedBlockIdx,
                    startCharOffset = matchedCharOffset,
                    pdfPageIndex = pdfPageIndex,
                    exactBlockProvided = true
                )
                return
            }
        }
        val fallbackSentences = TtsSentenceTokenizer.tokenize(
            text = normalizedSnippet,
            blockIndex = blockIndex.coerceAtLeast(0),
            startSentenceIndex = 0,
            pdfPageIndex = pdfPageIndex
        )
        if (fallbackSentences.isEmpty()) return
        val title = state.book?.displayTitle ?: state.document?.title.orEmpty()
        ttsPlaybackController.startReading(
            bookId = bookId.toString(),
            bookTitle = title,
            coverPath = state.book?.coverImagePath,
            sentences = fallbackSentences,
            startIndex = 0,
            voiceId = state.settings.ttsVoiceId,
            speed = state.settings.ttsSpeed
        )
    }

    fun toggleTtsPlayPause() {
        ttsPlaybackController.togglePlayPause()
    }

    fun ttsNext() {
        ttsPlaybackController.next()
    }

    fun ttsPrevious() {
        ttsPlaybackController.previous()
    }

    fun setTtsSpeed(speed: Float) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsSpeed(speed)
        }
        ttsPlaybackController.setSpeed(speed)
    }

    fun setTtsSleepTimer(minutes: Int) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsSleepTimerMinutes(minutes)
        }
        ttsPlaybackController.setSleepTimer(minutes)
    }

    fun stopTts() {
        ttsPlaybackController.stop()
    }

    fun downloadDefaultVoicePack() {
        ttsModelDownloadManager.downloadPack(TtsVoiceCatalog.DEFAULT_PACK_ID)
    }

    fun cancelDefaultVoiceDownload() {
        ttsModelDownloadManager.cancelDownload(TtsVoiceCatalog.DEFAULT_PACK_ID)
    }

    fun useSystemDeviceVoice() {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsVoiceId(TtsVoiceCatalog.SYSTEM_DEFAULT_VOICE_ID)
        }
        ttsPlaybackController.setVoice(TtsVoiceCatalog.SYSTEM_DEFAULT_VOICE_ID)
    }

    fun clearTtsError() {
        ttsPlaybackController.clearError()
    }

    override fun onCleared() {
        super.onCleared()
        flushReadingProgress()
        flushReadingSession()
    }
}
