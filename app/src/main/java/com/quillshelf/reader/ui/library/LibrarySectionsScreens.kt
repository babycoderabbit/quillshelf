package com.quillshelf.reader.ui.library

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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassCircleButton(
                icon = Icons.Rounded.Menu,
                contentDescription = "Open navigation drawer",
                onClick = onOpenDrawer,
                size = 36.dp,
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
                    overflow = TextOverflow.Ellipsis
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
            .filter { item ->
                val pct = item.progress?.percentageComplete ?: 0f
                !item.book.haveRead &&
                    pct < 0.995f &&
                    ((item.progress?.characterOffset ?: 0L) > 0L || pct > 0f)
            }
            .sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
    }

    LiquidGlassBackdrop {
        val actionsController = rememberBookActionsController(
            visibleBooks = readingNowBooks.map { it.book }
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
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = "Reading Now",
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
                    subtitle = "Books you start reading will appear here."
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
                .filter { item ->
                    val pct = item.progress?.percentageComplete ?: 0f
                    !item.book.haveRead &&
                        pct < 0.995f &&
                        ((item.progress?.characterOffset ?: 0L) > 0L || pct > 0f)
                }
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

    val actionsController = rememberBookActionsController(
        visibleBooks = formatFilteredBooks.map { it.book }
    )

    val headerBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (actionsController.isMultiSelectMode) {
                actionsController.SelectionTopBar()
            } else {
                SectionTopBar(
                    title = "Books & Documents",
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
                        actionLabel = if (!hasStoragePermission) "Allow All Files Access" else null,
                        onAction = if (!hasStoragePermission) onGrantStoragePermission else null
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
        val actionsController = rememberBookActionsController(
            visibleBooks = favoriteBooks.map { it.book }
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
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = "Favorites",
                        subtitle = "${favoriteBooks.size} favorite books",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearFavorites
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "No favorite books yet",
                    subtitle = "Long-press any book to add it to your Favorites."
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
        val actionsController = rememberBookActionsController(
            visibleBooks = toReadBooks.map { it.book }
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
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = "To Read",
                        subtitle = "${toReadBooks.size} queued",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearToRead
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "Your To Read list is empty",
                    subtitle = "Queue books you want to read next from any book's action menu."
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
        val filtered = uiState.books.filter { it.book.haveRead }
        val sort = uiState.selectedSort
        if (sort != null) sortBooks(filtered, sort) else filtered
    }

    LiquidGlassBackdrop {
        val actionsController = rememberBookActionsController(
            visibleBooks = haveReadBooks.map { it.book }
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
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = "Have Read",
                        subtitle = "${haveReadBooks.size} completed",
                        layoutMode = uiState.layoutMode,
                        onOpenDrawer = onOpenDrawer,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        trailingActions = {
                            BookSortDropdownButton(
                                selectedSort = uiState.selectedSort,
                                onSelectSort = viewModel::setSortOption,
                                onClearList = viewModel::clearHaveRead
                            )
                        }
                    )
                }
            },
            emptyContent = {
                SectionEmptyGlassCard(
                    title = "No completed books yet",
                    subtitle = "Books you finish or mark as Have Read will appear here."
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
            item.book.filePath.contains("/Download/", ignoreCase = true) ||
                item.book.filePath.contains("/Downloads/", ignoreCase = true)
        }
    }

    LiquidGlassBackdrop {
        val actionsController = rememberBookActionsController(
            visibleBooks = downloadBooks.map { it.book }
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
            headerContent = {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    SectionTopBar(
                        title = "Downloads",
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
                    actionLabel = if (!hasStoragePermission) "Allow All Files Access" else null,
                    onAction = if (!hasStoragePermission) onGrantStoragePermission else null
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
        val pct = item.progress?.percentageComplete ?: 0f
        val hasProgress = (item.progress?.characterOffset ?: 0L) > 0L || pct > 0f
        when {
            item.book.haveRead || pct >= 0.995f -> haveRead.add(item)
            hasProgress -> readingNow.add(item)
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
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val resolvedPadding = PaddingValues(
        start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        top = statusBarTop + 16.dp,
        bottom = 112.dp + navBarBottom
    )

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
private fun HaveReadBookActionRow(
    isHaveRead: Boolean,
    onOpen: () -> Unit,
    onToggleHaveRead: () -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(glassColors.primaryAccent.copy(alpha = 0.14f))
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = "Open book",
                    tint = glassColors.primaryAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Open",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.primaryAccent
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(glassColors.secondaryTint.copy(alpha = 0.16f))
                    .clickable(onClick = onToggleHaveRead)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isHaveRead) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircle,
                    contentDescription = if (isHaveRead) "Unmark Have Read" else "Mark Have Read",
                    tint = glassColors.secondaryTint,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isHaveRead) "Unmark" else "Have Read",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.secondaryTint
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Dismiss actions",
            tint = glassColors.textSecondary,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .padding(4.dp)
        )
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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glassColors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glassColors.primaryAccent
                    )
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
