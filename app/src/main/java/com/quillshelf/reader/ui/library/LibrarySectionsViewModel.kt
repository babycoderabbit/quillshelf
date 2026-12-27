package com.quillshelf.reader.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.ui.components.BookSortOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibrarySectionsUiState(
    val books: List<BookWithProgress> = emptyList(),
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val selectedSort: BookSortOption? = null,
    val activeFormatFilter: BookFormat? = null
)

@HiltViewModel
class LibrarySectionsViewModel @Inject constructor(
    private val bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val libraryRootRepository: LibraryRootRepository
) : ViewModel() {

    private val selectedSort = MutableStateFlow<BookSortOption?>(null)
    private val activeFormatFilter = MutableStateFlow<BookFormat?>(null)

    private val booksAndProgressFlow = combine(
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress()
    ) { books, recentProgressList ->
        val progressByBookId = recentProgressList.associateBy { it.bookId }
        books.map { book ->
            BookWithProgress(book = book, progress = progressByBookId[book.id])
        }
    }

    private val interactionFlow = combine(
        selectedSort,
        activeFormatFilter,
        readerPreferencesDataStore.settings
    ) { sort, formatFilter, settings ->
        InteractionSnapshot(
            selectedSort = sort,
            activeFormatFilter = formatFilter,
            layoutMode = settings.libraryLayoutMode
        )
    }

    val uiState: StateFlow<LibrarySectionsUiState> = combine(
        booksAndProgressFlow,
        interactionFlow
    ) { books, interaction ->
        LibrarySectionsUiState(
            books = books,
            layoutMode = interaction.layoutMode,
            selectedSort = interaction.selectedSort,
            activeFormatFilter = interaction.activeFormatFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibrarySectionsUiState()
    )

    fun setSortOption(option: BookSortOption?) {
        selectedSort.value = option
    }

    fun setFormatFilter(format: BookFormat?) {
        activeFormatFilter.value = format
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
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

    fun clearFavorites() {
        viewModelScope.launch {
            bookRepository.clearAllFavorites()
        }
    }

    fun clearToRead() {
        viewModelScope.launch {
            bookRepository.clearAllToRead()
        }
    }

    fun clearHaveRead() {
        viewModelScope.launch {
            bookRepository.clearAllHaveRead()
        }
    }

    fun toggleHaveRead(bookId: Long, current: Boolean) {
        viewModelScope.launch {
            bookRepository.setHaveRead(bookId, !current)
        }
    }

    private data class InteractionSnapshot(
        val selectedSort: BookSortOption?,
        val activeFormatFilter: BookFormat?,
        val layoutMode: LibraryLayoutMode
    )
}
