package com.quillshelf.reader.ui.components

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
    private val inProgressBookIds: Set<Long>?,
    private val context: Context,
    private val scope: CoroutineScope,
    private val launchCopyPicker: () -> Unit
) {
    val isMultiSelectMode: Boolean
        get() = selectedBookIds.isNotEmpty()

    val expandedActionBookId: Long?
        get() = null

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
            onRemoveFromReading = if (item.progress != null) {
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
        val singleBook = selectedBooks.singleOrNull()
        MultiSelectTopBar(
            selectedCount = selectedBookIds.size,
            onClearSelection = actionsViewModel::clearSelection,
            onOpenCollections = { actionsViewModel.openCollectionsSheet(selectedBookIds) },
            onShareSelected = { BookFileSharer.shareBooks(context, selectedBooks) },
            onMoveToTrashSelected = { actionsViewModel.moveBooksToTrash(selectedBooks) },
            onCopySelected = launchCopyPicker,
            onSelectAll = { actionsViewModel.selectAll(visibleBooks.map { it.id }) },
            onRemoveFromReadingSelected = if (
                singleBook != null && inProgressBookIds?.contains(singleBook.id) == true
            ) {
                { actionsViewModel.removeFromReading(singleBook) }
            } else {
                null
            },
            onEditSelected = if (singleBook != null) {
                { actionsViewModel.openEditDialog(singleBook) }
            } else {
                null
            }
        )
    }

    @Composable
    fun FloatingSelectionOverlay() {
        if (!isMultiSelectMode) return
        val selectedBooks = remember(visibleBooks, selectedBookIds) {
            visibleBooks.filter { it.id in selectedBookIds }
        }
        val singleBook = selectedBooks.singleOrNull()
        if (singleBook != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = 104.dp, start = 24.dp, end = 24.dp)
                    .zIndex(8f),
                contentAlignment = Alignment.BottomCenter
            ) {
                LiquidGlassPanel(
                    modifier = Modifier.widthIn(max = 320.dp),
                    shape = RoundedCornerShape(999.dp),
                    tintAlpha = 0.90f,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    BookActionRow(
                        book = singleBook,
                        onToggleFavorite = { actionsViewModel.toggleFavorite(singleBook) },
                        onToggleToRead = { actionsViewModel.toggleToRead(singleBook) },
                        onToggleHaveRead = { actionsViewModel.toggleHaveRead(singleBook) },
                        onOpenCollections = { actionsViewModel.openCollectionsSheet(setOf(singleBook.id)) },
                        onShare = { BookFileSharer.shareBooks(context, listOf(singleBook)) },
                        onMoveToTrash = { actionsViewModel.moveBooksToTrash(listOf(singleBook)) },
                        onEdit = { actionsViewModel.openEditDialog(singleBook) },
                        onRemoveFromReading = if (inProgressBookIds?.contains(singleBook.id) == true) {
                            { actionsViewModel.removeFromReading(singleBook) }
                        } else {
                            null
                        }
                    )
                }
            }
            return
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
    inProgressBookIds: Set<Long>? = null,
    actionsViewModel: BookActionsViewModel = hiltViewModel()
): BookActionsController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedIds by actionsViewModel.selectedBookIds.collectAsStateWithLifecycle()

    val visibleBookIds = remember(visibleBooks) { visibleBooks.mapTo(HashSet()) { it.id } }
    LaunchedEffect(visibleBookIds) {
        val current = actionsViewModel.selectedBookIds.value
        if (current.isNotEmpty() && current.any { it !in visibleBookIds }) {
            val pruned = current.filter { it in visibleBookIds }
            if (pruned.isEmpty()) {
                actionsViewModel.clearSelection()
            } else {
                actionsViewModel.selectAll(pruned)
            }
        }
    }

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

    return remember(actionsViewModel, selectedIds, visibleBooks, inProgressBookIds, context, scope, copyTreeLauncher) {
        BookActionsController(
            actionsViewModel = actionsViewModel,
            selectedBookIds = selectedIds,
            visibleBooks = visibleBooks,
            inProgressBookIds = inProgressBookIds,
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
    val collectionError by actionsViewModel.collectionError.collectAsStateWithLifecycle()
    val errorContext = LocalContext.current

    LaunchedEffect(collectionError) {
        val msg = collectionError ?: return@LaunchedEffect
        Toast.makeText(errorContext, msg, Toast.LENGTH_SHORT).show()
        actionsViewModel.clearCollectionError()
    }

    DisposableEffect(selectedIds.isNotEmpty()) {
        MultiSelectDockState.isActive = selectedIds.isNotEmpty()
        onDispose {
            MultiSelectDockState.isActive = false
        }
    }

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
