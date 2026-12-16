package com.quillshelf.reader.ui.diagnostic

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.repository.AnnotationRepository
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ChapterRepository
import com.quillshelf.reader.data.repository.DocumentRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.document.Document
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
    private val documentRepository: DocumentRepository,
    bookRepository: BookRepository,
    chapterRepository: ChapterRepository,
    readingProgressRepository: ReadingProgressRepository,
    annotationRepository: AnnotationRepository
) : ViewModel() {

    private val hasDismissedInitialPrompt = MutableStateFlow(false)
    private val isParsingDocument = MutableStateFlow(false)
    private val parsedDocument = MutableStateFlow<Document?>(null)
    private val parseError = MutableStateFlow<String?>(null)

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

    private val parseStateFlow = combine(
        isParsingDocument,
        parsedDocument,
        parseError
    ) { parsing, doc, error ->
        ParseSnapshot(
            isParsing = parsing,
            document = doc,
            error = error
        )
    }

    val uiState: StateFlow<LibraryDiagnosticUiState> = combine(
        libraryConfigFlow,
        schemaCountsFlow,
        parseStateFlow
    ) { config, schema, parse ->
        LibraryDiagnosticUiState(
            libraryRootUri = config.rootUri,
            hasValidPermission = config.hasPermission,
            shouldPromptFolderPicker = config.shouldPrompt,
            scanStatus = config.scanStatus,
            books = schema.books,
            chapterCount = schema.chapterCount,
            progressCount = schema.progressCount,
            annotationCount = schema.annotationCount,
            lastScanTimestamp = config.lastScanTimestamp,
            isParsingDocument = parse.isParsing,
            parsedDocument = parse.document,
            parseError = parse.error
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

    fun onInspectBook(book: Book) {
        viewModelScope.launch {
            isParsingDocument.value = true
            parseError.value = null
            runCatching {
                documentRepository.loadDocument(book.id)
            }.onSuccess { document ->
                parsedDocument.value = document
            }.onFailure { throwable ->
                parsedDocument.value = null
                parseError.value = throwable.message ?: "Failed to parse ${book.title}"
            }
            isParsingDocument.value = false
        }
    }

    private data class LibraryConfigSnapshot(
        val rootUri: String?,
        val hasPermission: Boolean,
        val scanStatus: ScanStatus,
        val lastScanTimestamp: Long?,
        val shouldPrompt: Boolean
    )

    private data class SchemaSnapshot(
        val books: List<Book>,
        val chapterCount: Int,
        val progressCount: Int,
        val annotationCount: Int
    )

    private data class ParseSnapshot(
        val isParsing: Boolean,
        val document: Document?,
        val error: String?
    )
}
