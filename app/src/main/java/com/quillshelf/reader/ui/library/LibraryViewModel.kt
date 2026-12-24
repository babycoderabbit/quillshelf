package com.quillshelf.reader.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.LibraryLayoutMode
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
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : ViewModel() {

    private val hasDismissedInitialPrompt = MutableStateFlow(false)
    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val searchQuery = MutableStateFlow("")
    private val isSearchVisible = MutableStateFlow(false)
    private val expandedActionBookId = MutableStateFlow<Long?>(null)

    private val configFlow = combine(
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        libraryRootRepository.scanStatus,
        hasDismissedInitialPrompt,
        permissionRefreshTrigger
    ) { rootUri, hasPermission, scanStatus, dismissed, _ ->
        val effectivePermission = hasPermission ||
            (rootUri == com.quillshelf.reader.data.saf.SafLibraryManager.FULL_DEVICE_SCAN_URI &&
                libraryRootRepository.isAllFilesAccessGranted())
        ConfigSnapshot(
            rootUri = rootUri,
            hasPermission = effectivePermission,
            scanStatus = scanStatus,
            shouldPrompt = false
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
            ?: booksWithProgress
                .filter { it.progress != null || it.book.haveRead }
                .maxByOrNull { it.progress?.lastReadTimestamp ?: 0L }
            ?: booksWithProgress.firstOrNull()
        LibraryContentSnapshot(
            books = booksWithProgress,
            currentBook = currentBook,
            stats = stats
        )
    }

    private val uiInteractionFlow = combine(
        searchQuery,
        isSearchVisible,
        readerPreferencesDataStore.settings,
        expandedActionBookId
    ) { query, visible, settings, actionBookId ->
        UiInteractionSnapshot(
            query = query,
            isSearchVisible = visible,
            layoutMode = settings.libraryLayoutMode,
            expandedActionBookId = actionBookId
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        configFlow,
        booksAndProgressFlow,
        uiInteractionFlow
    ) { config, content, interaction ->
        val trimmed = interaction.query.trim()
        val filtered = if (trimmed.isEmpty()) {
            content.books
        } else {
            content.books.filter { item ->
                item.book.displayTitle.contains(trimmed, ignoreCase = true) ||
                    item.book.title.contains(trimmed, ignoreCase = true) ||
                    (item.book.author?.contains(trimmed, ignoreCase = true) == true) ||
                    (item.book.series?.contains(trimmed, ignoreCase = true) == true) ||
                    item.book.format.name.contains(trimmed, ignoreCase = true)
            }
        }
        LibraryUiState(
            libraryRootUri = config.rootUri,
            hasValidPermission = config.hasPermission,
            shouldPromptFolderPicker = config.shouldPrompt,
            scanStatus = config.scanStatus,
            books = content.books,
            filteredBooks = filtered,
            currentBook = content.currentBook,
            readingStats = content.stats,
            searchQuery = interaction.query,
            isSearchVisible = interaction.isSearchVisible,
            layoutMode = interaction.layoutMode,
            expandedActionBookId = interaction.expandedActionBookId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(
            hasValidPermission = libraryRootRepository.isAllFilesAccessGranted()
        )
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

    fun onAllFilesAccessResult() {
        permissionRefreshTrigger.value++
        val needsRootOrScan = uiState.value.libraryRootUri == null || !uiState.value.hasValidPermission
        if (libraryRootRepository.isAllFilesAccessGranted() && needsRootOrScan) {
            viewModelScope.launch {
                libraryRootRepository.enableFullDeviceScan()
            }
        }
    }

    fun refreshPermissionState() {
        permissionRefreshTrigger.value++
        val needsRootOrScan = uiState.value.libraryRootUri == null || !uiState.value.hasValidPermission
        if (libraryRootRepository.isAllFilesAccessGranted() && needsRootOrScan) {
            viewModelScope.launch {
                libraryRootRepository.enableFullDeviceScan()
            }
        }
    }

    fun openSearch() {
        isSearchVisible.value = true
    }

    fun closeSearch() {
        isSearchVisible.value = false
        searchQuery.value = ""
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun toggleLayoutMode() {
        val nextMode = if (uiState.value.layoutMode == LibraryLayoutMode.GRID) {
            LibraryLayoutMode.LIST
        } else {
            LibraryLayoutMode.GRID
        }
        viewModelScope.launch {
            readerPreferencesDataStore.setLibraryLayoutMode(nextMode)
        }
    }

    fun onBookLongPress(bookId: Long) {
        expandedActionBookId.value = if (expandedActionBookId.value == bookId) null else bookId
    }

    fun dismissBookActions() {
        expandedActionBookId.value = null
    }

    private data class UiInteractionSnapshot(
        val query: String,
        val isSearchVisible: Boolean,
        val layoutMode: LibraryLayoutMode,
        val expandedActionBookId: Long?
    )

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
