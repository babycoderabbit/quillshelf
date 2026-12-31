package com.quillshelf.reader.ui.components

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.library.BookWithProgress
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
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

    /**
     * Minimal selection header inside scrollable content.
     * The single canonical action surface in selection mode is [FloatingSelectionOverlay]
     * so action controls are never duplicated and remain reachable while scrolled.
     */
    @Composable
    fun SelectionTopBar() {
        val glassColors = LocalGlassColors.current
        LiquidGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
            shape = RoundedCornerShape(16.dp),
            tintAlpha = 0.88f,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Exit selection mode",
                    onClick = actionsViewModel::clearSelection,
                    size = 36.dp,
                    tint = glassColors.textPrimary
                )
                Text(
                    text = "${selectedBookIds.size} selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
            }
        }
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
                    .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
                    .zIndex(8f),
                contentAlignment = Alignment.BottomCenter
            ) {
                LiquidGlassPanel(
                    modifier = Modifier.widthIn(max = 360.dp),
                    shape = RoundedCornerShape(999.dp),
                    tintAlpha = 0.94f,
                    useFrostedGlass = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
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
    val undoEvent by actionsViewModel.undoEvent.collectAsStateWithLifecycle()
    val errorContext = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val dockOwner = remember { Any() }

    LaunchedEffect(collectionError) {
        val msg = collectionError ?: return@LaunchedEffect
        Toast.makeText(errorContext, msg, Toast.LENGTH_SHORT).show()
        actionsViewModel.clearCollectionError()
    }

    LaunchedEffect(undoEvent) {
        val event = undoEvent ?: return@LaunchedEffect
        val message = when (event) {
            is BookActionUndoEvent.MovedToTrash -> {
                val count = event.books.size
                if (count == 1) {
                    "Moved \"${event.books.first().displayTitle}\" to Trash"
                } else {
                    "Moved $count books to Trash"
                }
            }
            is BookActionUndoEvent.RemovedFromReading -> {
                "Removed \"${event.book.displayTitle}\" from Reading"
            }
        }
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            actionsViewModel.undoLastAction(event)
        } else {
            actionsViewModel.clearUndoEvent()
        }
    }

    DisposableEffect(dockOwner, selectedIds.isNotEmpty()) {
        MultiSelectDockState.setActive(dockOwner, selectedIds.isNotEmpty())
        onDispose {
            MultiSelectDockState.setActive(dockOwner, false)
        }
    }

    BackHandler(enabled = selectedIds.isNotEmpty() && collectionsSheetIds == null && editingBook == null) {
        actionsViewModel.clearSelection()
    }

    if (collectionsSheetIds == null && editingBook == null) {
        controller?.FloatingSelectionOverlay()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 104.dp,
                bottom = 104.dp + LocalExtraBottomBarPadding.current
            )
            .zIndex(20f),
        contentAlignment = Alignment.BottomCenter
    ) {
        SnackbarHost(hostState = snackbarHostState)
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
