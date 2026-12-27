package com.quillshelf.reader.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.TrashRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class TrashedBookItem(
    val book: Book,
    val record: TrashRecord,
    val daysRemaining: Long
)

data class TrashUiState(
    val items: List<TrashedBookItem> = emptyList(),
    val busyBookIds: Set<Long> = emptySet(),
    val isEmptyingTrash: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val trashRepository: TrashRepository,
    bookRepository: BookRepository
) : ViewModel() {

    private val busyBookIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isEmptyingTrash = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TrashUiState> = combine(
        trashRepository.observeAllTrash(),
        bookRepository.observeTrashedBooks(),
        busyBookIds,
        isEmptyingTrash,
        errorMessage
    ) { records, trashedBooks, busyIds, emptying, error ->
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
        TrashUiState(
            items = items,
            busyBookIds = busyIds,
            isEmptyingTrash = emptying,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrashUiState()
    )

    fun clearError() {
        errorMessage.value = null
    }

    fun restoreBook(bookId: Long) {
        if (isEmptyingTrash.value || bookId in busyBookIds.value) return
        busyBookIds.update { it + bookId }
        errorMessage.value = null
        viewModelScope.launch {
            runCatching {
                trashRepository.restoreFromTrash(bookId)
            }.onFailure { err ->
                errorMessage.value = "Could not restore book: ${err.message ?: "Unknown error"}"
            }
            busyBookIds.update { it - bookId }
        }
    }

    fun deletePermanently(bookId: Long, originalFilePath: String) {
        if (isEmptyingTrash.value || bookId in busyBookIds.value) return
        busyBookIds.update { it + bookId }
        errorMessage.value = null
        viewModelScope.launch {
            runCatching {
                trashRepository.deletePermanently(bookId, originalFilePath)
            }.onFailure { err ->
                errorMessage.value = "Could not delete book: ${err.message ?: "Unknown error"}"
            }
            busyBookIds.update { it - bookId }
        }
    }

    fun emptyTrash() {
        if (isEmptyingTrash.value) return
        isEmptyingTrash.value = true
        errorMessage.value = null
        viewModelScope.launch {
            runCatching {
                trashRepository.emptyTrash()
            }.onFailure { err ->
                errorMessage.value = "Could not empty trash: ${err.message ?: "Unknown error"}"
            }
            isEmptyingTrash.value = false
        }
    }
}
