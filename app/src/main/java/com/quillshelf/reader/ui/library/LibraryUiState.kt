package com.quillshelf.reader.ui.library

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ScanStatus

import kotlin.math.roundToInt

data class BookWithProgress(
    val book: Book,
    val progress: ReadingProgress?
) {
    val progressFraction: Float
        get() = if (book.haveRead) {
            1f
        } else {
            (progress?.percentageComplete ?: 0f).coerceIn(0f, 1f)
        }

    val progressPercent: Int
        get() = if (book.haveRead) {
            100
        } else {
            (progressFraction * 100f).roundToInt().coerceIn(0, 100)
        }
}

data class LibraryUiState(
    val libraryRootUri: String? = null,
    val hasValidPermission: Boolean = false,
    val shouldPromptFolderPicker: Boolean = false,
    val scanStatus: ScanStatus = ScanStatus.Idle,
    val books: List<BookWithProgress> = emptyList(),
    val filteredBooks: List<BookWithProgress> = emptyList(),
    val currentBook: BookWithProgress? = null,
    val readingStats: ReadingStats = ReadingStats(),
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val expandedActionBookId: Long? = null
)
