package com.quillshelf.reader.ui.diagnostic

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.ScanStatus
import java.text.DateFormat
import java.util.Date

@Composable
fun LibraryDiagnosticScreen(
    viewModel: LibraryDiagnosticViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        viewModel.onFolderPicked(uri)
    }

    LaunchedEffect(uiState.shouldPromptFolderPicker) {
        if (uiState.shouldPromptFolderPicker) {
            folderPickerLauncher.launch(null)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Quillshelf — SAF & Schema Diagnostic",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Root URI: ${uiState.libraryRootUri ?: "Not selected"}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = "Persisted Read Permission: ${if (uiState.hasValidPermission) "Valid" else "Missing / Revoked"}",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "Scan Status: ${formatScanStatus(uiState.scanStatus)}",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "Last Scan: ${uiState.lastScanTimestamp?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "Never"}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "Room Counts — Books: ${uiState.books.size} | Chapters: ${uiState.chapterCount} | Progress: ${uiState.progressCount} | Annotations: ${uiState.annotationCount}",
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { folderPickerLauncher.launch(null) }
                ) {
                    Text(if (uiState.libraryRootUri == null) "Pick Library Folder" else "Change Folder")
                }

                OutlinedButton(
                    onClick = viewModel::onRescanRequested,
                    enabled = uiState.hasValidPermission && uiState.scanStatus !is ScanStatus.Scanning
                ) {
                    Text("Rescan")
                }
            }

            HorizontalDivider()

            if (uiState.isParsingDocument) {
                Text(
                    text = "Parsing document...",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (uiState.parseError != null) {
                Text(
                    text = "Parse Error: ${uiState.parseError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val doc = uiState.parsedDocument
                if (doc != null) {
                    Text(
                        text = "Parsed: ${doc.title} [${doc.format.name}] — ${doc.chapters.size} chapter(s), ${doc.totalCharacterCount} chars (structured=${doc.hasChapterStructure})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    val previewTitles = doc.chapters.take(5).joinToString(" | ") { "${it.orderIndex + 1}. ${it.title}" }
                    if (previewTitles.isNotEmpty()) {
                        Text(
                            text = "Chapters: $previewTitles",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Text(
                text = "Discovered Books (${uiState.books.size}) — tap a book to test engine parsing",
                style = MaterialTheme.typography.titleMedium
            )

            if (uiState.books.isEmpty()) {
                Text(
                    text = "No supported files indexed yet (.pdf, .epub, .mobi, .md, .txt, .docx).",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = uiState.books,
                        key = { it.id }
                    ) { book ->
                        DiagnosticBookRow(
                            book = book,
                            formattedSize = Formatter.formatShortFileSize(context, book.fileSizeBytes),
                            onClick = { viewModel.onInspectBook(book) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticBookRow(
    book: Book,
    formattedSize: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = "${book.title} [${book.format.name}] ($formattedSize)",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = book.filePath,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    }
}

private fun formatScanStatus(status: ScanStatus): String = when (status) {
    ScanStatus.Idle -> "Idle"
    ScanStatus.Scanning -> "Scanning..."
    is ScanStatus.Success ->
        "Done (added=${status.addedCount}, updated=${status.updatedCount}, removed=${status.removedCount}, total=${status.totalCount})"
    is ScanStatus.Error -> "Error: ${status.message}"
}
