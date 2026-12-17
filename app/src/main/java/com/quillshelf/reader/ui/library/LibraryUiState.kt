package com.quillshelf.reader.ui.library

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ScanStatus

data class BookWithProgress(
    val book: Book,
    val progress: ReadingProgress?
) {
    val progressPercent: Int
        get() = ((progress?.percentageComplete ?: 0f) * 100f).toInt().coerceIn(0, 100)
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
