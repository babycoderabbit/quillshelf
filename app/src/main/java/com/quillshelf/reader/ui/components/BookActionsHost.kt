package com.quillshelf.reader.ui.components

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.library.BookWithProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class BookActionsController(
    val actionsViewModel: BookActionsViewModel,
    val selectedBookIds: Set<Long>,
    private val visibleBooks: List<Book>,
    private val context: Context,
    private val scope: CoroutineScope,
    private val launchCopyPicker: () -> Unit
) {
    val isMultiSelectMode: Boolean
        get() = selectedBookIds.isNotEmpty()

    val expandedActionBookId: Long?
        get() = if (selectedBookIds.size == 1) selectedBookIds.first() else null

    fun handleBookClick(item: BookWithProgress, onOpenBook: (Long) -> Unit) {
        if (isMultiSelectMode) {
            actionsViewModel.onToggleSelection(item.book.id)
        } else {
            onOpenBook(item.book.id)
        }
    }

    fun handleBookLongPress(item: BookWithProgress) {
        actionsViewModel.onBookLongPress(item.book.id)
    }

    @Composable
    fun ActionRow(item: BookWithProgress) {
        val book = item.book
        BookActionRow(
            book = book,
            onToggleFavorite = { actionsViewModel.toggleFavorite(book) },
            onToggleToRead = { actionsViewModel.toggleToRead(book) },
            onToggleHaveRead = { actionsViewModel.toggleHaveRead(book) },
            onOpenCollections = { actionsViewModel.openCollectionsSheet(setOf(book.id)) },
            onShare = { BookFileSharer.shareBooks(context, listOf(book)) },
            onMoveToTrash = { actionsViewModel.moveBooksToTrash(listOf(book)) },
            onEdit = { actionsViewModel.openEditDialog(book) },
            onRemoveFromReading = if (item.lastReadTimestamp != null || item.progressPercentage > 0f) {
                { actionsViewModel.removeFromReading(book) }
            } else {
                null
            }
        )
    }

    @Composable
    fun SelectionTopBar() {
        val selectedBooks = remember(visibleBooks, selectedBookIds) {
            visibleBooks.filter { it.id in selectedBookIds }
        }
        MultiSelectTopBar(
            selectedCount = selectedBookIds.size,
            onClearSelection = actionsViewModel::clearSelection,
            onOpenCollections = { actionsViewModel.openCollectionsSheet(selectedBookIds) },
            onShareSelected = { BookFileSharer.shareBooks(context, selectedBooks) },
            onMoveToTrashSelected = { actionsViewModel.moveBooksToTrash(selectedBooks) },
            onCopySelected = launchCopyPicker,
            onSelectAll = { actionsViewModel.selectAll(visibleBooks.map { it.id }) }
        )
    }

    @Composable
    fun FloatingSelectionOverlay() {
        if (selectedBookIds.size <= 1) return
        val selectedBooks = remember(visibleBooks, selectedBookIds) {
            visibleBooks.filter { it.id in selectedBookIds }
        }
        FloatingMultiSelectBar(
            selectedCount = selectedBookIds.size,
            onClearSelection = actionsViewModel::clearSelection,
            onOpenCollections = { actionsViewModel.openCollectionsSheet(selectedBookIds) },
            onShareSelected = { BookFileSharer.shareBooks(context, selectedBooks) },
            onMoveToTrashSelected = { actionsViewModel.moveBooksToTrash(selectedBooks) },
            onCopySelected = launchCopyPicker,
            onSelectAll = { actionsViewModel.selectAll(visibleBooks.map { it.id }) }
        )
    }
}

@Composable
fun rememberBookActionsController(
    visibleBooks: List<Book>,
    actionsViewModel: BookActionsViewModel = hiltViewModel()
): BookActionsController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedIds by actionsViewModel.selectedBookIds.collectAsStateWithLifecycle()

    val copyTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val selectedBooks = visibleBooks.filter { it.id in selectedIds }
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    BookFileSharer.copyBooksToTreeUri(context, selectedBooks, treeUri)
                }
                Toast.makeText(
                    context,
                    "Copied $count book${if (count == 1) "" else "s"}",
                    Toast.LENGTH_SHORT
                ).show()
                actionsViewModel.clearSelection()
            }
        }
    }

    return remember(actionsViewModel, selectedIds, visibleBooks, context, scope, copyTreeLauncher) {
        BookActionsController(
            actionsViewModel = actionsViewModel,
            selectedBookIds = selectedIds,
            visibleBooks = visibleBooks,
            context = context,
            scope = scope,
            launchCopyPicker = { copyTreeLauncher.launch(null) }
        )
    }
}

@Composable
fun BookActionsOverlays(
    actionsViewModel: BookActionsViewModel,
    controller: BookActionsController? = null
) {
    val selectedIds by actionsViewModel.selectedBookIds.collectAsStateWithLifecycle()
    val allCollections by actionsViewModel.allCollections.collectAsStateWithLifecycle()
    val collectionsSheetIds by actionsViewModel.collectionsSheetBookIds.collectAsStateWithLifecycle()
    val memberCollectionIds by actionsViewModel.memberCollectionIdsForSheet.collectAsStateWithLifecycle()
    val editingBook by actionsViewModel.editingBook.collectAsStateWithLifecycle()

    BackHandler(enabled = selectedIds.isNotEmpty() && collectionsSheetIds == null && editingBook == null) {
        actionsViewModel.clearSelection()
    }

    if (collectionsSheetIds == null && editingBook == null) {
        controller?.FloatingSelectionOverlay()
    }

    BookCollectionsBottomSheet(
        visible = collectionsSheetIds != null,
        selectedBookCount = collectionsSheetIds?.size ?: 0,
        allCollections = allCollections,
        memberCollectionIds = memberCollectionIds,
        onAddToCollections = { collectionIds ->
            collectionsSheetIds?.let { bookIds ->
                actionsViewModel.addBooksToCollections(bookIds, collectionIds)
            }
        },
        onCreateAndAddCollection = { name ->
            collectionsSheetIds?.let { bookIds ->
                actionsViewModel.createCollectionAndAdd(name, bookIds)
            }
        },
        onRemoveFromCollection = { collectionId ->
            collectionsSheetIds?.let { bookIds ->
                actionsViewModel.removeBooksFromCollection(bookIds, collectionId)
            }
        },
        onDismiss = actionsViewModel::closeCollectionsSheet
    )

    editingBook?.let { book ->
        EditBookMetadataDialog(
            book = book,
            onSave = { titleOverride, author, series ->
                actionsViewModel.saveBookMetadata(
                    bookId = book.id,
                    titleOverride = titleOverride,
                    author = author,
                    series = series
                )
            },
            onDismiss = actionsViewModel::closeEditDialog
        )
    }
}
