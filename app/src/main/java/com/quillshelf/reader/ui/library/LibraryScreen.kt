package com.quillshelf.reader.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.LayoutModeToggleButton
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSearchBar
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun LibraryScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    searchTriggerCount: Int = 0,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onAllFilesAccessResult()
    }

    fun launchAllFilesAccessSettings() {
        allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(searchTriggerCount) {
        if (searchTriggerCount > 0) {
            viewModel.openSearch()
        }
    }

    LiquidGlassBackdrop {
        val visibleBooks = if (!uiState.hasValidPermission) emptyList() else uiState.filteredBooks
        val actionsController = rememberBookActionsController(
            visibleBooks = visibleBooks.map { it.book }
        )

        BookCollectionView(
            books = visibleBooks,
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (actionsController.isMultiSelectMode) {
                        actionsController.SelectionTopBar()
                    } else {
                        LibraryHeader(
                            scanStatus = uiState.scanStatus,
                            hasPermission = uiState.hasValidPermission,
                            layoutMode = uiState.layoutMode,
                            onOpenDrawer = onOpenDrawer,
                            onToggleLayoutMode = viewModel::toggleLayoutMode,
                            onGrantFullAccess = { launchAllFilesAccessSettings() },
                            onRescan = viewModel::onRescanRequested
                        )
                    }
                    AnimatedVisibility(
                        visible = uiState.isSearchVisible,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val appStrings = LocalAppStrings.current
                        LiquidGlassSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            onClose = viewModel::closeSearch,
                            placeholder = appStrings.searchPlaceholder
                        )
                    }
                    LibraryStatsGlassCard(
                        stats = uiState.readingStats,
                        currentBook = uiState.currentBook,
                        onResumeBook = onOpenBook
                    )
                    val readingNowBooks = visibleBooks
                        .filter { item ->
                            val pct = item.progress?.percentageComplete ?: 0f
                            !item.book.haveRead &&
                                pct < 0.995f &&
                                ((item.progress?.characterOffset ?: 0L) > 0L || pct > 0f)
                        }
                        .sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
                    if (readingNowBooks.isNotEmpty()) {
                        PinnedReadingNowStrip(
                            books = readingNowBooks,
                            onBookClick = onOpenBook
                        )
                    }
                }
            },
            emptyContent = {
                if (!uiState.hasValidPermission) {
                    EmptyLibraryGlassCard(
                        title = "Access Device Books",
                        subtitle = "Grant 'All files access' so Quillshelf can automatically find all PDF, EPUB, MOBI, Markdown, TXT, and DOCX books across your phone and SD card.",
                        actionLabel = "Allow All Files Access",
                        onAction = { launchAllFilesAccessSettings() }
                    )
                } else if (uiState.books.isEmpty()) {
                    EmptyLibraryGlassCard(
                        title = if (uiState.scanStatus is ScanStatus.Scanning) {
                            "Scanning library folder..."
                        } else {
                            "No supported books found"
                        },
                        subtitle = "Supported formats: .pdf, .epub, .mobi, .md, .txt, .docx",
                        actionLabel = "Rescan Folder",
                        onAction = viewModel::onRescanRequested
                    )
                } else {
                    EmptyLibraryGlassCard(
                        title = "No matching books",
                        subtitle = "Try a different search term or clear the filter.",
                        actionLabel = "Clear Search",
                        onAction = viewModel::closeSearch
                    )
                }
            }
        )

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
private fun LibraryHeader(
    scanStatus: ScanStatus,
    hasPermission: Boolean,
    layoutMode: LibraryLayoutMode,
    onOpenDrawer: () -> Unit,
    onToggleLayoutMode: () -> Unit,
    onGrantFullAccess: () -> Unit,
    onRescan: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCircleButton(
                icon = Icons.Rounded.Menu,
                contentDescription = "Open navigation drawer",
                onClick = onOpenDrawer,
                size = 40.dp,
                tint = glassColors.textPrimary
            )
            Column {
                val appStrings = LocalAppStrings.current
                Text(
                    text = appStrings.libraryTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
                val statusText = when (scanStatus) {
                    ScanStatus.Scanning -> "Indexing library..."
                    is ScanStatus.Error -> "Scan error: ${scanStatus.message}"
                    is ScanStatus.Success -> "${scanStatus.totalCount} books indexed"
                    ScanStatus.Idle -> if (hasPermission) "Offline Library" else "Folder not connected"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LayoutModeToggleButton(
                layoutMode = layoutMode,
                onToggle = onToggleLayoutMode
            )
            if (!hasPermission) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.FolderOpen,
                    contentDescription = "Allow All Files Access",
                    onClick = onGrantFullAccess,
                    size = 40.dp,
                    tint = glassColors.primaryAccent
                )
            } else {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Rescan Device",
                    onClick = { if (scanStatus !is ScanStatus.Scanning) onRescan() },
                    size = 40.dp,
                    tint = glassColors.primaryAccent
                )
            }
        }
    }
}

@Composable
private fun LibraryStatsGlassCard(
    stats: ReadingStats,
    currentBook: BookWithProgress?,
    onResumeBook: (Long) -> Unit
) {
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        tintAlpha = 0.70f,
        contentPadding = PaddingValues(18.dp)
    ) {
        if (isTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatsMetricsRow(
                    stats = stats,
                    modifier = Modifier.weight(1f)
                )
                CurrentBookProgressBlock(
                    currentBook = currentBook,
                    onResumeBook = onResumeBook,
                    modifier = Modifier.weight(1.2f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StatsMetricsRow(stats = stats)
                CurrentBookProgressBlock(
                    currentBook = currentBook,
                    onResumeBook = onResumeBook
                )
            }
        }
    }
}

@Composable
private fun StatsMetricsRow(
    stats: ReadingStats,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = glassColors.secondaryTint,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text(
                    text = "${stats.streakDays} ${if (stats.streakDays == 1) "day" else "days"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
                Text(
                    text = appStrings.readingStreak,
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = glassColors.primaryAccent,
                modifier = Modifier.size(26.dp)
            )
            Column {
                val hours = stats.weeklyReadingMinutes / 60
                val mins = stats.weeklyReadingMinutes % 60
                val timeLabel = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
                Text(
                    text = appStrings.timeThisWeek,
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun CurrentBookProgressBlock(
    currentBook: BookWithProgress?,
    onResumeBook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    if (currentBook == null) {
        Column(modifier = modifier.fillMaxWidth()) {
            Text(
                text = "No active book",
                style = MaterialTheme.typography.labelMedium,
                color = glassColors.textSecondary
            )
            Text(
                text = "Tap any book below to start reading",
                style = MaterialTheme.typography.bodySmall,
                color = glassColors.textSecondary
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onResumeBook(currentBook.book.id) }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = currentBook.book.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "${currentBook.progressPercent}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (currentBook.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent
            )
        }

        LinearProgressIndicator(
            progress = { currentBook.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (currentBook.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent,
            trackColor = glassColors.textSecondary.copy(alpha = 0.22f),
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun PinnedReadingNowStrip(
    books: List<BookWithProgress>,
    onBookClick: (Long) -> Unit
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = appStrings.drawerReadingNow,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = glassColors.textPrimary
            )
            Text(
                text = "${books.size}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.primaryAccent
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(books, key = { it.book.id }) { item ->
                LiquidGlassPanel(
                    modifier = Modifier
                        .size(width = 180.dp, height = 84.dp)
                        .clickable { onBookClick(item.book.id) },
                    shape = RoundedCornerShape(18.dp),
                    tintAlpha = 0.68f,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.book.displayTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = glassColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.book.format.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = glassColors.textSecondary
                            )
                            Text(
                                text = "${item.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.primaryAccent
                            )
                        }
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = glassColors.primaryAccent,
                            trackColor = glassColors.textSecondary.copy(alpha = 0.22f),
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryGlassCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glassColors.primaryAccent
                    )
                ) {
                    Text(actionLabel)
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel)
                    }
                }
            }
        }
    }
}
