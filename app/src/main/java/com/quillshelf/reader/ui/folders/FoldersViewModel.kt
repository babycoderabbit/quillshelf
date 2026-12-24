package com.quillshelf.reader.ui.folders

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ReadingProgress
import com.quillshelf.reader.ui.library.BookWithProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class FolderEntry(
    val path: String,
    val name: String,
    val books: List<BookWithProgress>
) {
    val bookCount: Int get() = books.size
}

data class FoldersUiState(
    val folders: List<FolderEntry> = emptyList(),
    val selectedFolder: FolderEntry? = null,
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val expandedActionBookId: Long? = null
)

@HiltViewModel
class FoldersViewModel @Inject constructor(
    bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : ViewModel() {

    private val selectedFolderPath = MutableStateFlow<String?>(null)
    private val expandedActionBookId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<FoldersUiState> = combine(
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress(),
        readerPreferencesDataStore.settings,
        selectedFolderPath,
        expandedActionBookId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val books = values[0] as List<Book>
        @Suppress("UNCHECKED_CAST")
        val recentProgress = values[1] as List<ReadingProgress>
        val settings = values[2] as ReaderSettings
        val selectedPath = values[3] as String?
        val actionBookId = values[4] as Long?

        val progressByBookId = recentProgress.associateBy { it.bookId }
        val folders = books
            .groupBy { book -> parentPathFor(book.filePath) }
            .map { (path, folderBooks) ->
                val folderName = displayNameForFolder(path)
                val items = folderBooks
                    .sortedBy { it.displayTitle.lowercase() }
                    .map { book ->
                        BookWithProgress(book = book, progress = progressByBookId[book.id])
                    }
                FolderEntry(
                    path = path,
                    name = folderName,
                    books = items
                )
            }
            .sortedWith(compareBy<FolderEntry> { it.name.lowercase() }.thenBy { it.path.lowercase() })

        val selectedFolder = selectedPath?.let { path ->
            folders.firstOrNull { it.path == path }
        }

        FoldersUiState(
            folders = folders,
            selectedFolder = selectedFolder,
            layoutMode = settings.libraryLayoutMode,
            expandedActionBookId = actionBookId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FoldersUiState()
    )

    fun selectFolder(path: String) {
        selectedFolderPath.value = path
        expandedActionBookId.value = null
    }

    fun clearSelectedFolder() {
        selectedFolderPath.value = null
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

    private fun parentPathFor(filePath: String): String {
        if (filePath.startsWith("content://")) {
            val decoded = runCatching { Uri.decode(filePath) }.getOrDefault(filePath)
            val trimmed = decoded.substringBeforeLast('/', missingDelimiterValue = "")
            return trimmed.ifBlank { decoded }
        }
        return File(filePath).parent?.takeIf { it.isNotBlank() } ?: "/"
    }

    private fun displayNameForFolder(path: String): String {
        val decoded = runCatching { Uri.decode(path) }.getOrDefault(path)
        if (path.startsWith("content://")) {
            val afterColon = decoded.substringAfterLast(':', missingDelimiterValue = decoded)
            val leaf = afterColon.trimEnd('/').substringAfterLast('/', missingDelimiterValue = afterColon)
            return leaf.ifBlank { afterColon.ifBlank { decoded } }
        }
        return File(decoded).name.ifBlank { decoded }
    }
}
