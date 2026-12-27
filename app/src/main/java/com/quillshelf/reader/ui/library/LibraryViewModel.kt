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
import kotlinx.coroutines.flow.first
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

    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val searchQuery = MutableStateFlow("")
    private val isSearchVisible = MutableStateFlow(false)

    private val configFlow = combine(
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        libraryRootRepository.scanStatus,
        permissionRefreshTrigger
    ) { rootUri, hasPermission, scanStatus, _ ->
        val effectivePermission = hasPermission ||
            (rootUri == com.quillshelf.reader.data.saf.SafLibraryManager.FULL_DEVICE_SCAN_URI &&
                libraryRootRepository.isAllFilesAccessGranted())
        ConfigSnapshot(
            rootUri = rootUri,
            hasPermission = effectivePermission,
            scanStatus = scanStatus
        )
    }

    private val booksAndProgressFlow = combine(
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress(),
        readerPreferencesDataStore.readingStats
    ) { books, recentProgressList, stats ->
        val progressByBookId = recentProgressList.associateBy { it.bookId }
        val booksWithProgress = books.map { book ->
            BookWithProgress(book = book, progress = progressByBookId[book.id])
        }
        LibraryContentSnapshot(
            books = booksWithProgress,
            stats = stats
        )
    }

    private val uiInteractionFlow = combine(
        searchQuery,
        isSearchVisible,
        readerPreferencesDataStore.settings
    ) { query, visible, settings ->
        UiInteractionSnapshot(
            query = query,
            isSearchVisible = visible,
            layoutMode = settings.libraryLayoutMode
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
            scanStatus = config.scanStatus,
            books = content.books,
            filteredBooks = filtered,
            readingStats = content.stats,
            searchQuery = interaction.query,
            isSearchVisible = interaction.isSearchVisible,
            layoutMode = interaction.layoutMode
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

    fun setLibraryRoot(uri: Uri) {
        viewModelScope.launch {
            libraryRootRepository.setLibraryRoot(uri)
        }
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
    }

    fun onAllFilesAccessResult() {
        refreshPermissionAndMaybeEnableFullScan()
    }

    fun refreshPermissionState() {
        refreshPermissionAndMaybeEnableFullScan()
    }

    private fun refreshPermissionAndMaybeEnableFullScan() {
        permissionRefreshTrigger.value++
        if (!libraryRootRepository.isAllFilesAccessGranted()) return
        viewModelScope.launch {
            val persistedRootUri = libraryRootRepository.libraryRootUri.first()
            val hasValidPermission = libraryRootRepository.hasValidPermission.first()
            if (persistedRootUri == null || !hasValidPermission) {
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

    private data class UiInteractionSnapshot(
        val query: String,
        val isSearchVisible: Boolean,
        val layoutMode: LibraryLayoutMode
    )

    private data class ConfigSnapshot(
        val rootUri: String?,
        val hasPermission: Boolean,
        val scanStatus: ScanStatus
    )

    private data class LibraryContentSnapshot(
        val books: List<BookWithProgress>,
        val stats: ReadingStats
    )
}
