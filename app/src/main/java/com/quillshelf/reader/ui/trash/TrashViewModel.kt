package com.quillshelf.reader.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.TrashRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class TrashedBookItem(
    val book: Book,
    val record: TrashRecord,
    val daysRemaining: Long
)

data class TrashUiState(
    val items: List<TrashedBookItem> = emptyList()
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val trashRepository: TrashRepository,
    bookRepository: BookRepository
) : ViewModel() {

    val uiState: StateFlow<TrashUiState> = combine(
        trashRepository.observeAllTrash(),
        bookRepository.observeTrashedBooks()
    ) { records, trashedBooks ->
        val booksById = trashedBooks.associateBy { it.id }
        val now = System.currentTimeMillis()
        val items = records.mapNotNull { record ->
            val book = booksById[record.bookId] ?: return@mapNotNull null
            val elapsedMs = (now - record.trashedTimestamp).coerceAtLeast(0L)
            val daysRemaining = (7L - TimeUnit.MILLISECONDS.toDays(elapsedMs)).coerceIn(0L, 7L)
            TrashedBookItem(
                book = book,
                record = record,
                daysRemaining = daysRemaining
            )
        }
        TrashUiState(items = items)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrashUiState()
    )

    fun restoreBook(bookId: Long) {
        viewModelScope.launch {
            trashRepository.restoreFromTrash(bookId)
        }
    }

    fun deletePermanently(bookId: Long, originalFilePath: String) {
        viewModelScope.launch {
            trashRepository.deletePermanently(bookId, originalFilePath)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            trashRepository.emptyTrash()
        }
    }
}
