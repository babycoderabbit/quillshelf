package com.quillshelf.reader.ui.library

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSearchBar
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun LibraryScreen(
    onOpenBook: (Long) -> Unit,
    searchTriggerCount: Int = 0,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val columnCount = when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 2
        WindowWidthSizeClass.Medium -> 3
        else -> 4
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        viewModel.onFolderPicked(uri)
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onAllFilesAccessResult()
    }

    fun launchAllFilesAccessSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        allFilesAccessLauncher.launch(intent)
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

    LiquidGlassBackdrop(
        modifier = Modifier.statusBarsPadding()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            contentPadding = PaddingValues(
                start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                top = 16.dp,
                bottom = 112.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryHeader(
                        scanStatus = uiState.scanStatus,
                        hasPermission = uiState.hasValidPermission,
                        onPickFolder = { folderPickerLauncher.launch(null) },
                        onRescan = viewModel::onRescanRequested
                    )
                    AnimatedVisibility(
                        visible = uiState.isSearchVisible,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        LiquidGlassSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            onClose = viewModel::closeSearch
                        )
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                LibraryStatsGlassCard(
                    stats = uiState.readingStats,
                    currentBook = uiState.currentBook,
                    onResumeBook = onOpenBook
                )
            }

            if (!uiState.hasValidPermission) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyLibraryGlassCard(
                        title = "Access Your Books",
                        subtitle = "Allow scanning your entire phone storage for PDF, EPUB, MOBI, Markdown, TXT, and DOCX books, or pick a single folder.",
                        actionLabel = "Allow Full Phone Scan",
                        onAction = { launchAllFilesAccessSettings() },
                        secondaryActionLabel = "Pick Single Folder",
                        onSecondaryAction = { folderPickerLauncher.launch(null) }
                    )
                }
            } else if (uiState.books.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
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
                }
            } else if (uiState.filteredBooks.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyLibraryGlassCard(
                        title = "No matching books",
                        subtitle = "Try a different search term or clear the filter.",
                        actionLabel = "Clear Search",
                        onAction = viewModel::closeSearch
                    )
                }
            } else {
                items(
                    items = uiState.filteredBooks,
                    key = { it.book.id }
                ) { item ->
                    BookCoverCard(
                        item = item,
                        onClick = { onOpenBook(item.book.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    scanStatus: ScanStatus,
    hasPermission: Boolean,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Quillshelf",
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

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidGlassCircleButton(
                icon = Icons.Rounded.FolderOpen,
                contentDescription = "Change Library Folder",
                onClick = onPickFolder,
                size = 40.dp,
                tint = glassColors.primaryAccent
            )
            if (hasPermission) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Rescan Library",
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
                    text = "Reading streak",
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
                    text = "Read this week",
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
                text = currentBook.book.title,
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
                color = glassColors.primaryAccent
            )
        }

        LinearProgressIndicator(
            progress = { (currentBook.progress?.percentageComplete ?: 0f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = glassColors.primaryAccent,
            trackColor = glassColors.primaryAccent.copy(alpha = 0.16f)
        )
    }
}

@Composable
private fun BookCoverCard(
    item: BookWithProgress,
    onClick: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val book = item.book
    val formattedSize = Formatter.formatShortFileSize(context, book.fileSizeBytes)

    LiquidGlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        tintAlpha = 0.66f,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.70f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(coverGradientForFormat(book.format, glassColors.primaryAccent, glassColors.secondaryTint))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (book.lastError != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.88f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Error",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = book.format.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    book.author?.let { author ->
                        Text(
                            text = author,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (book.lastError != null) {
                    Text(
                        text = book.lastError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { (item.progress?.percentageComplete ?: 0f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (item.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent,
                        trackColor = glassColors.primaryAccent.copy(alpha = 0.14f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${book.format.name} · $formattedSize",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                    Text(
                        text = "${item.progressPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (item.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent
                    )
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

private fun coverGradientForFormat(
    format: BookFormat,
    primary: Color,
    secondary: Color
): Brush {
    val (start, end) = when (format) {
        BookFormat.PDF -> primary to Color(0xFF1F3659)
        BookFormat.EPUB -> secondary to Color(0xFF335746)
        BookFormat.MOBI -> Color(0xFF5D6A8A) to Color(0xFF2E384D)
        BookFormat.MD -> Color(0xFF4F6D7A) to Color(0xFF293B45)
        BookFormat.TXT -> Color(0xFF6B7280) to Color(0xFF374151)
        BookFormat.DOCX -> Color(0xFF3B669C) to Color(0xFF223C5E)
    }
    return Brush.linearGradient(listOf(start, end))
}
