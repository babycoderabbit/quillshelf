package com.quillshelf.reader.ui.folders

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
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
    val displayPath: String,
    val books: List<BookWithProgress>
) {
    val bookCount: Int get() = books.size
}

data class FoldersUiState(
    val folders: List<FolderEntry> = emptyList(),
    val selectedFolder: FolderEntry? = null,
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID
)

@HiltViewModel
class FoldersViewModel @Inject constructor(
    bookRepository: BookRepository,
    readingProgressRepository: ReadingProgressRepository,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val libraryRootRepository: LibraryRootRepository
) : ViewModel() {

    private val selectedFolderPath = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FoldersUiState> = combine(
        bookRepository.observeAllBooks(),
        readingProgressRepository.observeAllProgress(),
        readerPreferencesDataStore.settings,
        selectedFolderPath
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val books = values[0] as List<Book>
        @Suppress("UNCHECKED_CAST")
        val recentProgress = values[1] as List<ReadingProgress>
        val settings = values[2] as ReaderSettings
        val selectedPath = values[3] as String?

        val progressByBookId = recentProgress.associateBy { it.bookId }
        val folders = books
            .groupBy { book -> parentPathFor(book.filePath) }
            .map { (path, folderBooks) ->
                val displayPath = formatDisplayPath(path)
                val folderName = displayNameForFolder(displayPath)
                val items = folderBooks
                    .sortedBy { it.displayTitle.lowercase() }
                    .map { book ->
                        BookWithProgress(book = book, progress = progressByBookId[book.id])
                    }
                FolderEntry(
                    path = path,
                    name = folderName,
                    displayPath = displayPath,
                    books = items
                )
            }
            .sortedWith(compareBy<FolderEntry> { it.name.lowercase() }.thenBy { it.displayPath.lowercase() })

        val selectedFolder = selectedPath?.let { path ->
            folders.firstOrNull { it.path == path }
        }
        if (selectedPath != null && selectedFolder == null) {
            selectedFolderPath.value = null
        }

        FoldersUiState(
            folders = folders,
            selectedFolder = selectedFolder,
            layoutMode = settings.libraryLayoutMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FoldersUiState()
    )

    fun selectFolder(path: String) {
        selectedFolderPath.value = path
    }

    fun clearSelectedFolder() {
        selectedFolderPath.value = null
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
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

    private fun parentPathFor(filePath: String): String {
        if (filePath.startsWith("content://")) {
            val decoded = runCatching { Uri.decode(filePath) }.getOrDefault(filePath)
            val docSegment = decoded.substringAfter("/document/", missingDelimiterValue = "")
                .ifBlank { decoded.substringAfterLast('/') }
            val colonIndex = docSegment.lastIndexOf(':')
            if (colonIndex >= 0) {
                val authorityPrefix = docSegment.substring(0, colonIndex)
                val relativePath = docSegment.substring(colonIndex + 1).trimEnd('/')
                val parentRelative = relativePath.substringBeforeLast('/', missingDelimiterValue = "")
                return if (parentRelative.isBlank()) {
                    "saf://$authorityPrefix"
                } else {
                    "saf://$authorityPrefix/$parentRelative"
                }
            }
            return decoded.substringBeforeLast('/', missingDelimiterValue = decoded).ifBlank { decoded }
        }
        return File(filePath).parent?.takeIf { it.isNotBlank() } ?: "/"
    }

    private fun formatDisplayPath(normalizedPath: String): String {
        if (normalizedPath.startsWith("saf://")) {
            val body = normalizedPath.removePrefix("saf://")
            val authority = body.substringBefore('/')
            val relative = body.substringAfter('/', missingDelimiterValue = "")
            val rootLabel = when {
                authority.equals("primary", ignoreCase = true) -> "Internal storage"
                authority.equals("home", ignoreCase = true) -> "Documents"
                authority.isBlank() -> "Storage"
                else -> authority
            }
            return if (relative.isBlank()) rootLabel else "$rootLabel/$relative"
        }
        return normalizedPath
    }

    private fun displayNameForFolder(displayPath: String): String {
        val trimmed = displayPath.trimEnd('/')
        if (trimmed.isEmpty()) return "/"
        return trimmed.substringAfterLast('/', missingDelimiterValue = trimmed).ifBlank { trimmed }
    }
}
