package com.quillshelf.reader.ui.diagnostic

import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.document.Document

data class LibraryDiagnosticUiState(
    val libraryRootUri: String? = null,
    val hasValidPermission: Boolean = false,
    val shouldPromptFolderPicker: Boolean = false,
    val scanStatus: ScanStatus = ScanStatus.Idle,
    val books: List<Book> = emptyList(),
    val chapterCount: Int = 0,
    val progressCount: Int = 0,
    val annotationCount: Int = 0,
    val lastScanTimestamp: Long? = null,
    val isParsingDocument: Boolean = false,
    val parsedDocument: Document? = null,
    val parseError: String? = null
)
