package com.quillshelf.reader.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.ui.library.BookWithProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class StatsUiState(
    val readingStats: ReadingStats = ReadingStats(),
    val totalBooks: Int = 0,
    val booksStarted: Int = 0,
    val booksCompleted: Int = 0,
    val formatCounts: Map<BookFormat, Int> = emptyMap(),
    val recentlyRead: List<BookWithProgress> = emptyList()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    readerPreferencesDataStore: ReaderPreferencesDataStore,
    bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository
) : ViewModel() {

    val uiState: StateFlow<StatsUiState> = combine(
        readerPreferencesDataStore.readingStats,
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress()
    ) { stats, books, progressList ->
        val progressByBookId = progressList.associateBy { it.bookId }
        val booksWithProgress = books.map { book ->
            BookWithProgress(book = book, progress = progressByBookId[book.id])
        }
        val booksById = books.associateBy { it.id }
        val activeProgress = progressList.filter { it.bookId in booksById }

        val started = booksWithProgress.count { it.isStarted }
        val completed = booksWithProgress.count { it.isCompleted }
        val formatCounts = books.groupingBy { it.format }.eachCount()
        val recent = activeProgress.mapNotNull { progress ->
            booksById[progress.bookId]?.let { book ->
                BookWithProgress(book = book, progress = progress)
            }
        }.take(6)

        StatsUiState(
            readingStats = stats,
            totalBooks = books.size,
            booksStarted = started,
            booksCompleted = completed,
            formatCounts = formatCounts,
            recentlyRead = recent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )
}
