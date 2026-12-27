package com.quillshelf.reader.ui.components

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.CollectionRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BookActionUndoEvent {
    data class MovedToTrash(val books: List<Book>) : BookActionUndoEvent
    data class RemovedFromReading(
        val book: Book,
        val previousProgress: com.quillshelf.reader.domain.model.ReadingProgress?
    ) : BookActionUndoEvent
}

/**
 * Shared ViewModel handling Phase 3 per-book actions, multi-select mode,
 * Collections bottom sheet state, metadata editing, and Trash moves across
 * all library screens.
 */
@HiltViewModel
class BookActionsViewModel @Inject constructor(
    private val bookRepository: BookRepository,
    private val collectionRepository: CollectionRepository,
    private val trashRepository: TrashRepository,
    private val readingProgressRepository: ReadingProgressRepository
) : ViewModel() {

    val allCollections: StateFlow<List<BookCollection>> =
        collectionRepository.observeAllCollections().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _selectedBookIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedBookIds: StateFlow<Set<Long>> = _selectedBookIds.asStateFlow()

    private val _collectionsSheetBookIds = MutableStateFlow<Set<Long>?>(null)
    val collectionsSheetBookIds: StateFlow<Set<Long>?> = _collectionsSheetBookIds.asStateFlow()

    private val _editingBook = MutableStateFlow<Book?>(null)
    val editingBook: StateFlow<Book?> = _editingBook.asStateFlow()

    private val _collectionError = MutableStateFlow<String?>(null)
    val collectionError: StateFlow<String?> = _collectionError.asStateFlow()

    private val _undoEvent = MutableStateFlow<BookActionUndoEvent?>(null)
    val undoEvent: StateFlow<BookActionUndoEvent?> = _undoEvent.asStateFlow()

    fun clearCollectionError() {
        _collectionError.value = null
    }

    fun clearUndoEvent() {
        _undoEvent.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val memberCollectionIdsForSheet: StateFlow<Set<Long>> = _collectionsSheetBookIds
        .flatMapLatest { bookIds ->
            if (bookIds.isNullOrEmpty()) {
                flowOf(emptySet())
            } else {
                val perBookFlows = bookIds.map { id ->
                    collectionRepository.observeCollectionsForBook(id)
                        .map { list -> list.map { it.id }.toSet() }
                }
                combine(perBookFlows) { sets ->
                    sets.fold(emptySet<Long>()) { acc, set -> acc + set }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    fun onBookLongPress(bookId: Long) {
        onToggleSelection(bookId)
    }

    fun onToggleSelection(bookId: Long) {
        val current = _selectedBookIds.value
        _selectedBookIds.value = if (bookId in current) {
            current - bookId
        } else {
            current + bookId
        }
    }

    fun selectAll(bookIds: List<Long>) {
        _selectedBookIds.value = bookIds.toSet()
    }

    fun clearSelection() {
        _selectedBookIds.value = emptySet()
    }

    fun toggleFavorite(book: Book) {
        viewModelScope.launch {
            bookRepository.setFavorite(book.id, !book.isFavorite)
        }
    }

    fun toggleToRead(book: Book) {
        viewModelScope.launch {
            bookRepository.setToRead(book.id, !book.toRead)
        }
    }

    fun toggleHaveRead(book: Book) {
        viewModelScope.launch {
            bookRepository.setHaveRead(book.id, !book.haveRead)
        }
    }

    fun openCollectionsSheet(bookIds: Set<Long>) {
        if (bookIds.isNotEmpty()) {
            _collectionsSheetBookIds.value = bookIds
        }
    }

    fun closeCollectionsSheet() {
        _collectionsSheetBookIds.value = null
    }

    fun addBooksToCollections(bookIds: Set<Long>, collectionIds: Set<Long>) {
        if (bookIds.isEmpty() || collectionIds.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                collectionIds.forEach { collectionId ->
                    bookIds.forEach { bookId ->
                        collectionRepository.addBookToCollection(collectionId, bookId)
                    }
                }
            }.onFailure { error ->
                _collectionError.value = "Could not add to collection: ${error.message ?: "Unknown error"}"
            }
        }
    }

    fun createCollectionAndAdd(name: String, bookIds: Set<Long>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || bookIds.isEmpty()) return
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
                bookIds.forEach { bookId ->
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

    fun removeBooksFromCollection(bookIds: Set<Long>, collectionId: Long) {
        if (bookIds.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                bookIds.forEach { bookId ->
                    collectionRepository.removeBookFromCollection(collectionId, bookId)
                }
            }.onFailure { error ->
                _collectionError.value = "Could not remove from collection: ${error.message ?: "Unknown error"}"
            }
        }
    }

    fun openEditDialog(book: Book) {
        _editingBook.value = book
    }

    fun closeEditDialog() {
        _editingBook.value = null
    }

    fun saveBookMetadata(
        bookId: Long,
        titleOverride: String?,
        author: String?,
        series: String?
    ) {
        viewModelScope.launch {
            bookRepository.updateBookMetadata(
                bookId = bookId,
                titleOverride = titleOverride,
                author = author,
                series = series
            )
            _editingBook.value = null
        }
    }

    fun moveBooksToTrash(books: List<Book>) {
        if (books.isEmpty()) return
        val idsToRemove = books.map { it.id }.toSet()
        _selectedBookIds.value = _selectedBookIds.value - idsToRemove
        viewModelScope.launch {
            val trashed = mutableListOf<Book>()
            books.forEach { book ->
                runCatching {
                    trashRepository.moveToTrash(book.id, book.filePath)
                }.onSuccess {
                    trashed.add(book)
                }.onFailure { error ->
                    _collectionError.value = "Could not move \"${book.displayTitle}\" to Trash: ${error.message ?: "Unknown error"}"
                }
            }
            if (trashed.isNotEmpty()) {
                _undoEvent.value = BookActionUndoEvent.MovedToTrash(trashed)
            }
        }
    }

    fun undoLastAction(event: BookActionUndoEvent) {
        _undoEvent.value = null
        viewModelScope.launch {
            when (event) {
                is BookActionUndoEvent.MovedToTrash -> {
                    event.books.forEach { book ->
                        runCatching { trashRepository.restoreFromTrash(book.id) }
                    }
                }
                is BookActionUndoEvent.RemovedFromReading -> {
                    val prev = event.previousProgress ?: return@launch
                    runCatching { readingProgressRepository.saveProgress(prev) }
                }
            }
        }
    }

    fun removeFromReading(book: Book) {
        _selectedBookIds.value = _selectedBookIds.value - book.id
        viewModelScope.launch {
            val previousProgress = runCatching {
                readingProgressRepository.observeProgress(book.id).firstOrNull()
            }.getOrNull()
            runCatching {
                readingProgressRepository.deleteProgress(book.id)
            }.onSuccess {
                _undoEvent.value = BookActionUndoEvent.RemovedFromReading(
                    book = book,
                    previousProgress = previousProgress
                )
            }.onFailure { error ->
                _collectionError.value = "Could not remove from Reading: ${error.message ?: "Unknown error"}"
            }
        }
    }
}
