package com.quillshelf.reader.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DocumentRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.di.ApplicationScope
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.document.Document
import com.quillshelf.reader.domain.model.document.DocumentChapter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val chapterRepository: ChapterRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val annotationRepository: AnnotationRepository,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle.get<Long>("bookId"))

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var savePositionJob: Job? = null
    private var sessionStartMillis: Long = System.currentTimeMillis()
    private var bookAnnotations: List<Annotation> = emptyList()

    init {
        loadBook()
        observeSettings()
        observeAnnotations()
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
                if (savedProgress == null) {
                    documentRepository.updateReadingPosition(
                        bookId = bookId,
                        characterOffset = initialOffset,
                        totalCharacterCount = doc.totalCharacterCount
                    )
                }
                doc to initialOffset
            }.onSuccess { (doc, savedOffset) ->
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

                val initialBlockIndex = flattened.indexOfLast {
                    it.block.startOffset <= savedOffset
                }.coerceAtLeast(0)

                val pct = (doc.offsetToPercentage(savedOffset) * 100f).toInt().coerceIn(0, 100)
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
                        currentChapterTitle = chapterTitle,
                        chapterProgressList = ChapterProgressHelper.computeChapterProgress(
                            doc.chapters,
                            savedOffset
                        ),
                        isBookmarked = isPositionBookmarked(savedOffset)
                    )
                }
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

    private fun observeSettings() {
        viewModelScope.launch {
            readerPreferencesDataStore.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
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
        updateOffsetState(doc, chapter.startOffset)
        _uiState.update { it.copy(isTocVisible = false) }

        viewModelScope.launch {
            documentRepository.updateReadingPosition(
                bookId = bookId,
                characterOffset = chapter.startOffset,
                totalCharacterCount = doc.totalCharacterCount
            )
        }
        return targetBlockIndex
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

    fun adjustFontSize(deltaSp: Float) {
        val next = (_uiState.value.settings.fontSizeSp + deltaSp).coerceIn(12f, 28f)
        viewModelScope.launch {
            readerPreferencesDataStore.setFontSize(next)
        }
    }

    fun setFontFamily(family: ReaderFontFamily) {
        viewModelScope.launch {
            readerPreferencesDataStore.setFontFamily(family)
        }
    }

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

    fun flushReadingSession() {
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
                documentRepository.updateReadingPosition(
                    bookId = bookId,
                    characterOffset = state.currentOffset,
                    totalCharacterCount = doc.totalCharacterCount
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
