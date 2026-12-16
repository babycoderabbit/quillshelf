package com.quillshelf.reader.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.ReadingStats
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
class LibraryViewModel @Inject constructor(
    private val libraryRootRepository: LibraryRootRepository,
    bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository,
    readerPreferencesDataStore: ReaderPreferencesDataStore
) : ViewModel() {

    private val hasDismissedInitialPrompt = MutableStateFlow(false)

    private val configFlow = combine(
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        libraryRootRepository.scanStatus,
        hasDismissedInitialPrompt
    ) { rootUri, hasPermission, scanStatus, dismissed ->
        ConfigSnapshot(
            rootUri = rootUri,
            hasPermission = hasPermission,
            scanStatus = scanStatus,
            shouldPrompt = (rootUri.isNullOrBlank() || !hasPermission) && !dismissed
        )
    }

    private val booksAndProgressFlow = combine(
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeRecentlyRead(limit = 200),
        readerPreferencesDataStore.readingStats
    ) { books, recentProgressList, stats ->
        val progressByBookId = recentProgressList.associateBy { it.bookId }
        val booksWithProgress = books.map { book ->
            BookWithProgress(book = book, progress = progressByBookId[book.id])
        }
        val mostRecentBookId = recentProgressList.firstOrNull()?.bookId
        val currentBook = booksWithProgress.firstOrNull { it.book.id == mostRecentBookId }
            ?: booksWithProgress.firstOrNull()
        LibraryContentSnapshot(
            books = booksWithProgress,
            currentBook = currentBook,
            stats = stats
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        configFlow,
        booksAndProgressFlow
    ) { config, content ->
        LibraryUiState(
            libraryRootUri = config.rootUri,
            hasValidPermission = config.hasPermission,
            shouldPromptFolderPicker = config.shouldPrompt,
            scanStatus = config.scanStatus,
            books = content.books,
            currentBook = content.currentBook,
            readingStats = content.stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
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

    private data class ConfigSnapshot(
        val rootUri: String?,
        val hasPermission: Boolean,
        val scanStatus: ScanStatus,
        val shouldPrompt: Boolean
    )

    private data class LibraryContentSnapshot(
        val books: List<BookWithProgress>,
        val currentBook: BookWithProgress?,
        val stats: ReadingStats
    )
}
