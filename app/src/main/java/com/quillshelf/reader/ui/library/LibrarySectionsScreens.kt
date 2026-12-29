package com.quillshelf.reader.ui.library

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.BookCoverCard
import com.quillshelf.reader.ui.components.BookListRow
import com.quillshelf.reader.ui.components.BookSortDropdownButton
import com.quillshelf.reader.ui.components.GroupedViewReturnChip
import com.quillshelf.reader.ui.components.LayoutModeToggleButton
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.components.sortBooks
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun SectionTopBar(
    title: String,
    subtitle: String,
    layoutMode: LibraryLayoutMode,
    onOpenDrawer: () -> Unit,
    onToggleLayoutMode: () -> Unit,
    modifier: Modifier = Modifier,
    trailingActions: (@Composable RowScope.() -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCircleButton(
                icon = Icons.Rounded.Menu,
                contentDescription = "Open navigation drawer",
                onClick = onOpenDrawer,
                size = 44.dp,
                tint = glassColors.textPrimary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LayoutModeToggleButton(
                layoutMode = layoutMode,
                onToggle = onToggleLayoutMode
            )
            trailingActions?.invoke(this)
        }
    }
}

@Composable
fun ReadingNowScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val readingNowBooks = remember(uiState.books) {
        uiState.books
            .filter { it.isInProgress }
            .sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
    }

    LiquidGlassBackdrop {
        val appStrings = LocalAppStrings.current
        val inProgressIds = remember(readingNowBooks) {
            readingNowBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = readingNowBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        BookCollectionView(
            books = readingNowBooks,
            layoutMode = uiState.layoutMode,
            onBookClick = { item ->
                actionsController.handleBookClick(item, onOpenBook)
            },
            onBookLongPress = { item ->
                actionsController.handleBookLongPress(item)
            },
            expandedActionBookId = actionsController.expandedActionBookId,
            selectedBookIds = actionsController.selectedBookIds,
            actionRowContent = { item ->
                actionsController.ActionRow(item)
            },
            contentPadding = defaultSectionContentPadding(),
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = appStrings.drawerReadingNow,
                        subtitle = "${readingNowBooks.size} in progress",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "No books in progress",
                    subtitle = "Books you start reading will appear here.",
                    actionLabel = "Browse Library",
                    onAction = onOpenDrawer
                )
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BooksAndDocumentsScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    activeFormatFilter: BookFormat? = null,
    onClearFormatFilter: () -> Unit = {},
    hasStoragePermission: Boolean = true,
    onGrantStoragePermission: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveFormatFilter = activeFormatFilter ?: uiState.activeFormatFilter

    val formatFilteredBooks = remember(uiState.books, effectiveFormatFilter) {
        if (effectiveFormatFilter == null) {
            uiState.books
        } else {
            uiState.books.filter { it.book.format == effectiveFormatFilter }
        }
    }

    val activeSort = uiState.selectedSort
    val sortedBooks = remember(formatFilteredBooks, activeSort) {
        if (activeSort == null) {
            formatFilteredBooks
        } else {
            sortBooks(formatFilteredBooks, activeSort)
        }
    }

    val groupedSections = remember(formatFilteredBooks, sortedBooks, activeSort) {
        if (activeSort == null) {
            buildGroupedSections(formatFilteredBooks)
        } else {
            val pinnedReadingNow = formatFilteredBooks
                .filter { it.isInProgress }
                .sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
            val pinnedIds = pinnedReadingNow.mapTo(HashSet()) { it.book.id }
            val remainingSorted = sortedBooks.filter { it.book.id !in pinnedIds }
            buildList {
                if (pinnedReadingNow.isNotEmpty()) {
                    add(BookSectionGroup("Reading Now", pinnedReadingNow))
                }
                if (remainingSorted.isNotEmpty()) {
                    add(BookSectionGroup("All Books (${activeSort.label})", remainingSorted))
                }
            }
        }
    }

    val appStrings = LocalAppStrings.current
    val inProgressIds = remember(formatFilteredBooks) {
        formatFilteredBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
    }
    val actionsController = rememberBookActionsController(
        visibleBooks = formatFilteredBooks.map { it.book },
        inProgressBookIds = inProgressIds
    )

    val headerBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (actionsController.isMultiSelectMode) {
                actionsController.SelectionTopBar()
            } else {
                SectionTopBar(
                    title = appStrings.drawerBooksAndDocuments,
                    subtitle = "${formatFilteredBooks.size} indexed",
                    layoutMode = uiState.layoutMode,
                    onOpenDrawer = onOpenDrawer,
                    onToggleLayoutMode = viewModel::toggleLayoutMode,
                    trailingActions = {
                        BookSortDropdownButton(
                            selectedSort = activeSort,
                            onSelectSort = viewModel::setSortOption
                        )
                    }
                )
            }
            if (effectiveFormatFilter != null || activeSort != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (effectiveFormatFilter != null) {
                        FormatFilterChip(
                            format = effectiveFormatFilter,
                            onClear = {
                                onClearFormatFilter()
                                viewModel.setFormatFilter(null)
                            }
                        )
                    }
                    if (activeSort != null) {
                        GroupedViewReturnChip(
                            activeSort = activeSort,
                            onReturnToGrouped = { viewModel.setSortOption(null) }
                        )
                    }
                }
            }
        }
    }

    LiquidGlassBackdrop {
        if (formatFilteredBooks.isEmpty()) {
            BookCollectionView(
                books = sortedBooks,
                layoutMode = uiState.layoutMode,
                onBookClick = { item ->
                    actionsController.handleBookClick(item, onOpenBook)
                },
                onBookLongPress = { item ->
                    actionsController.handleBookLongPress(item)
                },
                expandedActionBookId = actionsController.expandedActionBookId,
                selectedBookIds = actionsController.selectedBookIds,
                actionRowContent = { item ->
                    actionsController.ActionRow(item)
                },
                contentPadding = defaultSectionContentPadding(),
                headerContent = headerBlock,
                emptyContent = {
                    SectionEmptyGlassCard(
                        title = if (!hasStoragePermission) {
                            "Access Device Books"
                        } else if (effectiveFormatFilter != null) {
                            "No ${effectiveFormatFilter.name} files"
                        } else {
                            "No books indexed"
                        },
                        subtitle = if (!hasStoragePermission) {
                            "Grant 'All files access' so Quillshelf can automatically find your books and documents."
                        } else if (effectiveFormatFilter != null) {
                            "Clear the format filter to see all indexed books and documents."
                        } else {
                            "Indexed PDF, EPUB, MOBI, Markdown, TXT, and DOCX files will appear here."
                        },
                        actionLabel = when {
                            !hasStoragePermission -> "Allow All Files Access"
                            effectiveFormatFilter != null -> "Clear Filter"
                            else -> "Rescan"
                        },
                        onAction = when {
                            !hasStoragePermission -> onGrantStoragePermission
                            effectiveFormatFilter != null -> {
                                {
                                    onClearFormatFilter()
                                    viewModel.setFormatFilter(null)
                                }
                            }
                            else -> viewModel::onRescanRequested
                        }
                    )
                }
            )
        } else {
            GroupedBookCollectionView(
                sections = groupedSections,
                layoutMode = uiState.layoutMode,
                onBookClick = { item ->
                    actionsController.handleBookClick(item, onOpenBook)
                },
                onBookLongPress = { item ->
                    actionsController.handleBookLongPress(item)
                },
                expandedActionBookId = actionsController.expandedActionBookId,
                selectedBookIds = actionsController.selectedBookIds,
                actionRowContent = { item ->
                    actionsController.ActionRow(item)
                },
                headerContent = headerBlock
            )
        }

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
fun FavoritesScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteBooks = remember(uiState.books, uiState.selectedSort) {
        val filtered = uiState.books.filter { it.book.isFavorite }
        val sort = uiState.selectedSort
        if (sort != null) sortBooks(filtered, sort) else filtered
    }

    LiquidGlassBackdrop {
        val appStrings = LocalAppStrings.current
        val inProgressIds = remember(favoriteBooks) {
            favoriteBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = favoriteBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        BookCollectionView(
            books = favoriteBooks,
            layoutMode = uiState.layoutMode,
            onBookClick = { item ->
                actionsController.handleBookClick(item, onOpenBook)
            },
            onBookLongPress = { item ->
                actionsController.handleBookLongPress(item)
            },
            expandedActionBookId = actionsController.expandedActionBookId,
            selectedBookIds = actionsController.selectedBookIds,
            actionRowContent = { item ->
                actionsController.ActionRow(item)
            },
            contentPadding = defaultSectionContentPadding(),
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = appStrings.drawerFavorites,
                        subtitle = if (favoriteBooks.size == 1) "1 favorite book" else "${favoriteBooks.size} favorite books",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearFavorites,
                                listTitle = appStrings.drawerFavorites
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "No favorite books yet",
                    subtitle = "Long-press any book to add it to your Favorites.",
                    actionLabel = "Browse Library",
                    onAction = onOpenDrawer
                )
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
fun ToReadScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toReadBooks = remember(uiState.books, uiState.selectedSort) {
        val filtered = uiState.books.filter { it.book.toRead }
        val sort = uiState.selectedSort
        if (sort != null) sortBooks(filtered, sort) else filtered
    }

    LiquidGlassBackdrop {
        val appStrings = LocalAppStrings.current
        val inProgressIds = remember(toReadBooks) {
            toReadBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = toReadBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        BookCollectionView(
            books = toReadBooks,
            layoutMode = uiState.layoutMode,
            onBookClick = { item ->
                actionsController.handleBookClick(item, onOpenBook)
            },
            onBookLongPress = { item ->
                actionsController.handleBookLongPress(item)
            },
            expandedActionBookId = actionsController.expandedActionBookId,
            selectedBookIds = actionsController.selectedBookIds,
            actionRowContent = { item ->
                actionsController.ActionRow(item)
            },
            contentPadding = defaultSectionContentPadding(),
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = appStrings.drawerToRead,
                        subtitle = "${toReadBooks.size} queued",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearToRead,
                                listTitle = appStrings.drawerToRead
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "Your To Read list is empty",
                    subtitle = "Queue books you want to read next from any book's action menu.",
                    actionLabel = "Browse Library",
                    onAction = onOpenDrawer
                )
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
fun HaveReadScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haveReadBooks = remember(uiState.books, uiState.selectedSort) {
        val filtered = uiState.books.filter { it.isCompleted }
        val sort = uiState.selectedSort
        if (sort != null) sortBooks(filtered, sort) else filtered
    }

    LiquidGlassBackdrop {
        val appStrings = LocalAppStrings.current
        val inProgressIds = remember(haveReadBooks) {
            haveReadBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = haveReadBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        BookCollectionView(
            books = haveReadBooks,
            layoutMode = uiState.layoutMode,
            onBookClick = { item ->
                actionsController.handleBookClick(item, onOpenBook)
            },
            onBookLongPress = { item ->
                actionsController.handleBookLongPress(item)
            },
            expandedActionBookId = actionsController.expandedActionBookId,
            selectedBookIds = actionsController.selectedBookIds,
            actionRowContent = { item ->
                actionsController.ActionRow(item)
            },
            contentPadding = defaultSectionContentPadding(),
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = appStrings.drawerHaveRead,
                        subtitle = "${haveReadBooks.size} completed",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearHaveRead,
                                listTitle = appStrings.drawerHaveRead
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "No completed books yet",
                    subtitle = "Books you finish or mark as Have Read will appear here.",
                    actionLabel = "Browse Library",
                    onAction = onOpenDrawer
                )
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
fun DownloadsScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    hasStoragePermission: Boolean = true,
    onGrantStoragePermission: () -> Unit = {},
    viewModel: LibrarySectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadBooks = remember(uiState.books) {
        uiState.books.filter { item ->
            val lower = item.book.filePath.lowercase()
            val decoded = runCatching { Uri.decode(lower) }.getOrDefault(lower)
            decoded.contains("/download/") ||
                decoded.contains("/downloads/") ||
                decoded.contains(":download/") ||
                decoded.contains(":downloads/") ||
                lower.contains("%3adownload%2f") ||
                lower.contains("%3adownloads%2f")
        }
    }

    LiquidGlassBackdrop {
        val appStrings = LocalAppStrings.current
        val inProgressIds = remember(downloadBooks) {
            downloadBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = downloadBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        BookCollectionView(
            books = downloadBooks,
            layoutMode = uiState.layoutMode,
            onBookClick = { item ->
                actionsController.handleBookClick(item, onOpenBook)
            },
            onBookLongPress = { item ->
                actionsController.handleBookLongPress(item)
            },
            expandedActionBookId = actionsController.expandedActionBookId,
            selectedBookIds = actionsController.selectedBookIds,
            actionRowContent = { item ->
                actionsController.ActionRow(item)
            },
            contentPadding = defaultSectionContentPadding(),
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = appStrings.drawerDownloads,
                        subtitle = "${downloadBooks.size} in Downloads",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = if (!hasStoragePermission) "Access Device Books" else "No books in Downloads",
                    subtitle = if (!hasStoragePermission) {
                        "Grant 'All files access' so Quillshelf can scan your Download and Downloads folders."
                    } else {
                        "Supported books found in your Download or Downloads folder will appear here."
                    },
                    actionLabel = if (!hasStoragePermission) "Allow All Files Access" else "Rescan",
                    onAction = if (!hasStoragePermission) onGrantStoragePermission else viewModel::onRescanRequested
                )
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

private data class BookSectionGroup(
    val title: String,
    val books: List<BookWithProgress>
)

private fun buildGroupedSections(books: List<BookWithProgress>): List<BookSectionGroup> {
    val readingNow = mutableListOf<BookWithProgress>()
    val toRead = mutableListOf<BookWithProgress>()
    val unread = mutableListOf<BookWithProgress>()
    val haveRead = mutableListOf<BookWithProgress>()

    for (item in books) {
        when {
            item.isCompleted -> haveRead.add(item)
            item.isInProgress -> readingNow.add(item)
            item.book.toRead -> toRead.add(item)
            else -> unread.add(item)
        }
    }

    readingNow.sortByDescending { it.progress?.lastReadTimestamp ?: 0L }

    return buildList {
        if (readingNow.isNotEmpty()) add(BookSectionGroup("Reading Now", readingNow))
        if (toRead.isNotEmpty()) add(BookSectionGroup("To Read", toRead))
        if (unread.isNotEmpty()) add(BookSectionGroup("Unread", unread))
        if (haveRead.isNotEmpty()) add(BookSectionGroup("Have Read", haveRead))
    }
}

@Composable
private fun defaultSectionContentPadding(): PaddingValues {
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extraBottomPadding = LocalExtraBottomBarPadding.current
    return PaddingValues(
        start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        top = statusBarTop + 16.dp,
        bottom = 112.dp + navBarBottom + extraBottomPadding
    )
}

@Composable
private fun GroupedBookCollectionView(
    sections: List<BookSectionGroup>,
    layoutMode: LibraryLayoutMode,
    onBookClick: (BookWithProgress) -> Unit,
    onBookLongPress: (BookWithProgress) -> Unit,
    expandedActionBookId: Long?,
    selectedBookIds: Set<Long>,
    actionRowContent: @Composable (BookWithProgress) -> Unit,
    headerContent: @Composable () -> Unit
) {
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val resolvedPadding = defaultSectionContentPadding()

    when (layoutMode) {
        LibraryLayoutMode.GRID -> {
            val columnCount = when (widthSizeClass) {
                WindowWidthSizeClass.Compact -> 3
                WindowWidthSizeClass.Medium -> 4
                else -> 5
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                contentPadding = resolvedPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    headerContent()
                }
                sections.forEach { section ->
                    item(
                        key = "section_${section.title}",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        SectionGroupHeader(
                            title = section.title,
                            count = section.books.size
                        )
                    }
                    items(
                        items = section.books,
                        key = { it.book.id }
                    ) { item ->
                        BookCoverCard(
                            item = item,
                            onClick = { onBookClick(item) },
                            onLongPress = { onBookLongPress(item) },
                            isSelected = item.book.id in selectedBookIds,
                            isActionRowExpanded = expandedActionBookId == item.book.id,
                            actionRowContent = actionRowContent
                        )
                    }
                }
            }
        }

        LibraryLayoutMode.LIST -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = resolvedPadding,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                ) {
                    item {
                        headerContent()
                    }
                    sections.forEach { section ->
                        item(key = "section_${section.title}") {
                            SectionGroupHeader(
                                title = section.title,
                                count = section.books.size
                            )
                        }
                        items(
                            items = section.books,
                            key = { it.book.id }
                        ) { item ->
                            BookListRow(
                                item = item,
                                onClick = { onBookClick(item) },
                                onLongPress = { onBookLongPress(item) },
                                isSelected = item.book.id in selectedBookIds,
                                isActionRowExpanded = expandedActionBookId == item.book.id,
                                actionRowContent = actionRowContent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionGroupHeader(
    title: String,
    count: Int
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = glassColors.textPrimary
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = glassColors.textSecondary
        )
    }
}

@Composable
private fun FormatFilterChip(
    format: BookFormat,
    onClear: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClear),
        shape = CircleShape,
        tintAlpha = 0.68f,
        blurRadius = 18.dp,
        shadowElevation = 4.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Format: ${format.name}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.primaryAccent
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear format filter",
                tint = glassColors.primaryAccent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SectionEmptyGlassCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tintAlpha = 0.68f,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glassColors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glassColors.primaryAccent
                    )
                ) {
                    Text(actionLabel, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
