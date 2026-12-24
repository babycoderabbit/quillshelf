package com.quillshelf.reader.ui.collections

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.CollectionRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.ui.library.BookWithProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CollectionWithBookCount(
    val collection: BookCollection,
    val bookCount: Int,
    val books: List<Book>
)

data class CollectionsUiState(
    val collections: List<CollectionWithBookCount> = emptyList(),
    val allBooks: List<Book> = emptyList(),
    val selectedCollection: BookCollection? = null,
    val selectedCollectionBooks: List<BookWithProgress> = emptyList(),
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val expandedActionBookId: Long? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val collectionRepository: CollectionRepository,
    bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : ViewModel() {

    private val selectedCollectionId = MutableStateFlow<Long?>(null)
    private val expandedActionBookId = MutableStateFlow<Long?>(null)
    private val _collectionError = MutableStateFlow<String?>(null)
    val collectionError: StateFlow<String?> = _collectionError.asStateFlow()

    fun clearCollectionError() {
        _collectionError.value = null
    }

    private val collectionsWithBooksFlow: Flow<List<CollectionWithBookCount>> =
        collectionRepository.observeAllCollections().flatMapLatest { collections ->
            if (collections.isEmpty()) {
                flowOf(emptyList())
            } else {
                val perCollectionFlows = collections.map { collection ->
                    collectionRepository.observeBooksInCollection(collection.id).map { books ->
                        CollectionWithBookCount(
                            collection = collection,
                            bookCount = books.size,
                            books = books
                        )
                    }
                }
                combine(perCollectionFlows) { items -> items.toList() }
            }
        }

    val uiState: StateFlow<CollectionsUiState> = combine(
        collectionsWithBooksFlow,
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress(),
        readerPreferencesDataStore.settings,
        selectedCollectionId,
        expandedActionBookId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val collections = values[0] as List<CollectionWithBookCount>
        @Suppress("UNCHECKED_CAST")
        val allBooks = values[1] as List<Book>
        @Suppress("UNCHECKED_CAST")
        val recentProgress = values[2] as List<com.quillshelf.reader.domain.model.ReadingProgress>
        val settings = values[3] as com.quillshelf.reader.domain.model.ReaderSettings
        val selectedId = values[4] as Long?
        val actionBookId = values[5] as Long?

        val selectedEntry = selectedId?.let { id ->
            collections.firstOrNull { it.collection.id == id }
        }
        val progressByBookId = recentProgress.associateBy { it.bookId }
        val selectedBooks = selectedEntry?.books.orEmpty().map { book ->
            BookWithProgress(book = book, progress = progressByBookId[book.id])
        }

        CollectionsUiState(
            collections = collections,
            allBooks = allBooks,
            selectedCollection = selectedEntry?.collection,
            selectedCollectionBooks = selectedBooks,
            layoutMode = settings.libraryLayoutMode,
            expandedActionBookId = actionBookId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionsUiState()
    )

    fun selectCollection(collectionId: Long) {
        selectedCollectionId.value = collectionId
        expandedActionBookId.value = null
    }

    fun clearSelectedCollection() {
        selectedCollectionId.value = null
        expandedActionBookId.value = null
    }

    fun toggleLayoutMode() {
        val current = uiState.value.layoutMode
        val next = if (current == LibraryLayoutMode.GRID) {
            LibraryLayoutMode.LIST
        } else {
            LibraryLayoutMode.GRID
        }
        viewModelScope.launch {
            readerPreferencesDataStore.setLibraryLayoutMode(next)
        }
    }

    fun onBookLongPress(bookId: Long) {
        expandedActionBookId.value = if (expandedActionBookId.value == bookId) null else bookId
    }

    fun dismissBookActions() {
        expandedActionBookId.value = null
    }

    fun createCollection(name: String, selectedBookIds: Set<Long>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val duplicate = runCatching {
                collectionRepository.findByNameIgnoreCase(trimmed)
            }.getOrNull()
            if (duplicate != null) {
                _collectionError.value = "A collection named \"$trimmed\" already exists"
                return@launch
            }
            runCatching {
                val collectionId = collectionRepository.createCollection(trimmed)
                selectedBookIds.forEach { bookId ->
                    collectionRepository.addBookToCollection(collectionId, bookId)
                }
            }.onSuccess {
                _collectionError.value = null
            }.onFailure { error ->
                _collectionError.value = if (error is SQLiteConstraintException) {
                    "A collection named \"$trimmed\" already exists"
                } else {
                    "Could not create collection: ${error.message ?: "Unknown error"}"
                }
            }
        }
    }

    fun renameCollection(collectionId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val duplicate = runCatching {
                collectionRepository.findByNameIgnoreCase(trimmed)
            }.getOrNull()
            if (duplicate != null && duplicate.id != collectionId) {
                _collectionError.value = "A collection named \"$trimmed\" already exists"
                return@launch
            }
            runCatching {
                collectionRepository.renameCollection(collectionId, trimmed)
            }.onSuccess {
                _collectionError.value = null
            }.onFailure { error ->
                _collectionError.value = if (error is SQLiteConstraintException) {
                    "A collection named \"$trimmed\" already exists"
                } else {
                    "Could not rename collection: ${error.message ?: "Unknown error"}"
                }
            }
        }
    }

    fun deleteCollection(collectionId: Long) {
        viewModelScope.launch {
            collectionRepository.deleteCollection(collectionId)
            if (selectedCollectionId.value == collectionId) {
                selectedCollectionId.value = null
            }
        }
    }
}
