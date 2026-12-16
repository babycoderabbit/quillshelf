package com.quillshelf.reader.ui.diagnostic

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.ScanStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryDiagnosticViewModel @Inject constructor(
    private val libraryRootRepository: LibraryRootRepository,
    bookRepository: BookRepository,
    chapterRepository: ChapterRepository,
    readingProgressRepository: ReadingProgressRepository,
    annotationRepository: AnnotationRepository
) : ViewModel() {

    private val hasDismissedInitialPrompt = MutableStateFlow(false)

    private val libraryConfigFlow = combine(
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        libraryRootRepository.scanStatus,
        libraryRootRepository.lastScanTimestamp,
        hasDismissedInitialPrompt
    ) { rootUri, hasPermission, scanStatus, lastScanTimestamp, dismissedPrompt ->
        LibraryConfigSnapshot(
            rootUri = rootUri,
            hasPermission = hasPermission,
            scanStatus = scanStatus,
            lastScanTimestamp = lastScanTimestamp,
            shouldPrompt = (rootUri.isNullOrBlank() || !hasPermission) && !dismissedPrompt
        )
    }

    private val schemaCountsFlow = combine(
        bookRepository.observeAllBooks(),
        chapterRepository.observeChapterCount(),
        readingProgressRepository.observeProgressCount(),
        annotationRepository.observeAnnotationCount()
    ) { books, chapterCount, progressCount, annotationCount ->
        SchemaSnapshot(
            books = books,
            chapterCount = chapterCount,
            progressCount = progressCount,
            annotationCount = annotationCount
        )
    }

    val uiState: StateFlow<LibraryDiagnosticUiState> = combine(
        libraryConfigFlow,
        schemaCountsFlow
    ) { config, schema ->
        LibraryDiagnosticUiState(
            libraryRootUri = config.rootUri,
            hasValidPermission = config.hasPermission,
            shouldPromptFolderPicker = config.shouldPrompt,
            scanStatus = config.scanStatus,
            books = schema.books,
            chapterCount = schema.chapterCount,
            progressCount = schema.progressCount,
            annotationCount = schema.annotationCount,
            lastScanTimestamp = config.lastScanTimestamp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryDiagnosticUiState()
    )

    init {
        viewModelScope.launch {
            libraryRootRepository.startObservingFolderChanges()
        }
    }

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) {
            hasDismissedInitialPrompt.value = true
            return
        }
        hasDismissedInitialPrompt.value = false
        viewModelScope.launch {
            libraryRootRepository.setLibraryRoot(uri)
        }
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
    }

    private data class LibraryConfigSnapshot(
        val rootUri: String?,
        val hasPermission: Boolean,
        val scanStatus: ScanStatus,
        val lastScanTimestamp: Long?,
        val shouldPrompt: Boolean
    )

    private data class SchemaSnapshot(
        val books: List<com.quillshelf.reader.domain.model.Book>,
        val chapterCount: Int,
        val progressCount: Int,
        val annotationCount: Int
    )
}
