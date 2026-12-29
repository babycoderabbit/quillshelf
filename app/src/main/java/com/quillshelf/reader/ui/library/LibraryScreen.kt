package com.quillshelf.reader.ui.library

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.BookCoverLoader
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSearchBar
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import kotlinx.coroutines.launch

private enum class LibrarySubTab {
    ALL,
    READING,
    TO_READ,
    FINISHED,
    COLLECTIONS
}

@Composable
fun LibraryScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenCollections: () -> Unit = {},
    searchTriggerCount: Int = 0,
    onSearchTriggerConsumed: () -> Unit = {},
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

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.setLibraryRoot(uri)
        }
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
            onSearchTriggerConsumed()
        }
    }

    var sawScanning by rememberSaveable { mutableStateOf(false) }
    var lastAnnouncedScanTs by rememberSaveable { mutableStateOf(0L) }
    var dismissedScanErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.scanStatus) {
        when (val status = uiState.scanStatus) {
            ScanStatus.Scanning -> {
                sawScanning = true
                dismissedScanErrorMessage = null
            }
            is ScanStatus.Success -> {
                dismissedScanErrorMessage = null
                if (sawScanning && status.timestamp > lastAnnouncedScanTs) {
                    lastAnnouncedScanTs = status.timestamp
                    sawScanning = false
                    val msg = if (status.addedCount > 0) {
                        if (status.addedCount == 1) "Found 1 new book" else "Found ${status.addedCount} new books"
                    } else {
                        val totalLabel = if (status.totalCount == 1) "1 book" else "${status.totalCount} books"
                        "Library is up to date ($totalLabel)"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
            is ScanStatus.Error -> {
                sawScanning = false
            }
            else -> Unit
        }
    }

    val isFullDeviceMode = uiState.libraryRootUri == null ||
        uiState.libraryRootUri == SafLibraryManager.FULL_DEVICE_SCAN_URI

    LiquidGlassBackdrop {
        val allVisibleBooks = if (!uiState.hasValidPermission) emptyList() else uiState.filteredBooks
        val swipeableTabs = remember {
            listOf(
                LibrarySubTab.ALL,
                LibrarySubTab.READING,
                LibrarySubTab.TO_READ,
                LibrarySubTab.FINISHED
            )
        }
        var selectedSubTab by rememberSaveable { mutableStateOf(LibrarySubTab.ALL) }
        val initialPage = remember { swipeableTabs.indexOf(selectedSubTab).coerceAtLeast(0) }
        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { swipeableTabs.size }
        )
        val coroutineScope = rememberCoroutineScope()

        fun selectSubTab(tab: LibrarySubTab) {
            if (tab == LibrarySubTab.COLLECTIONS) {
                onOpenCollections()
                return
            }
            selectedSubTab = tab
            val targetPage = swipeableTabs.indexOf(tab)
            if (targetPage >= 0 && pagerState.currentPage != targetPage) {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(targetPage)
                }
            }
        }

        LaunchedEffect(pagerState.settledPage) {
            val settledTab = swipeableTabs[pagerState.settledPage]
            if (selectedSubTab != settledTab) {
                selectedSubTab = settledTab
            }
        }

        val displayedBooks = remember(allVisibleBooks, selectedSubTab) {
            when (selectedSubTab) {
                LibrarySubTab.ALL, LibrarySubTab.COLLECTIONS -> allVisibleBooks
                LibrarySubTab.READING -> allVisibleBooks.filter { it.isInProgress }
                LibrarySubTab.TO_READ -> allVisibleBooks.filter { it.book.toRead }
                LibrarySubTab.FINISHED -> allVisibleBooks.filter { it.isCompleted }
            }
        }

        val readingNowBooks = remember(allVisibleBooks) {
            allVisibleBooks
                .filter { it.isInProgress }
                .sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
        }

        val inProgressIds = remember(displayedBooks) {
            displayedBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
        }
        val actionsController = rememberBookActionsController(
            visibleBooks = displayedBooks.map { it.book },
            inProgressBookIds = inProgressIds
        )

        val widthSizeClass = LocalWindowWidthSizeClass.current
        val horizontalPadding = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 16.dp + statusBarTop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (actionsController.isMultiSelectMode) {
                    actionsController.SelectionTopBar()
                } else {
                    LibraryHeader(
                        visibleBooks = allVisibleBooks.size,
                        totalLibraryBooks = uiState.books.size,
                        isFiltered = uiState.searchQuery.isNotBlank(),
                        dailyMinutes = uiState.readingStats.dailyReadingMinutes,
                        scanStatus = uiState.scanStatus,
                        hasPermission = uiState.hasValidPermission,
                        onOpenDrawer = onOpenDrawer,
                        onOpenStats = onOpenStats,
                        onGrantFullAccess = { launchAllFilesAccessSettings() },
                        onRescan = viewModel::onRescanRequested
                    )
                }
                if (uiState.scanStatus is ScanStatus.Scanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = LocalGlassColors.current.primaryAccent,
                        trackColor = LocalGlassColors.current.primaryAccent.copy(alpha = 0.14f)
                    )
                }
                val activeScanError = (uiState.scanStatus as? ScanStatus.Error)?.message
                if (activeScanError != null && activeScanError != dismissedScanErrorMessage && uiState.books.isNotEmpty()) {
                    ScanErrorBanner(
                        message = activeScanError,
                        onRetry = {
                            dismissedScanErrorMessage = null
                            viewModel.onRescanRequested()
                        },
                        onDismiss = { dismissedScanErrorMessage = activeScanError }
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

                LibrarySubTabsRow(
                    selectedTab = selectedSubTab,
                    onSelectTab = ::selectSubTab
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = horizontalPadding),
                beyondViewportPageCount = 1,
                key = { page -> swipeableTabs[page].name }
            ) { page ->
                val tab = swipeableTabs[page]
                val pageBooks = remember(allVisibleBooks, tab) {
                    when (tab) {
                        LibrarySubTab.ALL, LibrarySubTab.COLLECTIONS -> allVisibleBooks
                        LibrarySubTab.READING -> allVisibleBooks.filter { it.isInProgress }
                        LibrarySubTab.TO_READ -> allVisibleBooks.filter { it.book.toRead }
                        LibrarySubTab.FINISHED -> allVisibleBooks.filter { it.isCompleted }
                    }
                }

                BookCollectionView(
                    books = pageBooks,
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
                    contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp + navBarBottom + LocalExtraBottomBarPadding.current),
                    headerContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (tab == LibrarySubTab.ALL && readingNowBooks.isNotEmpty()) {
                                PinnedReadingNowStrip(
                                    books = readingNowBooks,
                                    onBookClick = onOpenBook
                                )
                            }

                            LibraryUtilityRow(
                                count = pageBooks.size,
                                totalCount = if (uiState.searchQuery.isNotBlank()) uiState.books.size else null,
                                layoutMode = uiState.layoutMode,
                                onToggleLayoutMode = viewModel::toggleLayoutMode
                            )
                        }
                    },
                    emptyContent = {
                        if (!uiState.hasValidPermission) {
                            EmptyLibraryGlassCard(
                                title = "Access Device Books",
                                subtitle = "Grant 'All files access' so Quillshelf can automatically find all PDF, EPUB, MOBI, Markdown, TXT, and DOCX books across your phone and SD card.",
                                actionLabel = "Allow All Files Access",
                                onAction = { launchAllFilesAccessSettings() },
                                secondaryActionLabel = "Choose folder instead",
                                onSecondaryAction = { folderPickerLauncher.launch(null) }
                            )
                        } else if (uiState.books.isEmpty()) {
                            val scanError = (uiState.scanStatus as? ScanStatus.Error)?.message
                            EmptyLibraryGlassCard(
                                title = when {
                                    uiState.scanStatus is ScanStatus.Scanning -> {
                                        if (isFullDeviceMode) "Scanning device for books..." else "Scanning library folder..."
                                    }
                                    scanError != null -> "Scan failed"
                                    else -> "No supported books found"
                                },
                                subtitle = scanError ?: "Supported formats: .pdf, .epub, .mobi, .md, .txt, .docx",
                                actionLabel = when {
                                    scanError != null -> "Retry"
                                    isFullDeviceMode -> "Rescan Device"
                                    else -> "Rescan Folder"
                                },
                                onAction = viewModel::onRescanRequested
                            )
                        } else if (uiState.searchQuery.isNotBlank()) {
                            EmptyLibraryGlassCard(
                                title = "No matching books",
                                subtitle = "Try a different search term or clear the filter.",
                                actionLabel = "Clear Search",
                                onAction = viewModel::closeSearch
                            )
                        } else {
                            when (tab) {
                                LibrarySubTab.READING -> EmptyLibraryGlassCard(
                                    title = "No books in progress",
                                    subtitle = "Open any book to start reading and it will appear here.",
                                    actionLabel = "View All Books",
                                    onAction = { selectSubTab(LibrarySubTab.ALL) }
                                )
                                LibrarySubTab.TO_READ -> EmptyLibraryGlassCard(
                                    title = "Your To Read list is empty",
                                    subtitle = "Long-press any book to queue it for later.",
                                    actionLabel = "View All Books",
                                    onAction = { selectSubTab(LibrarySubTab.ALL) }
                                )
                                LibrarySubTab.FINISHED -> EmptyLibraryGlassCard(
                                    title = "No finished books yet",
                                    subtitle = "Books you finish or mark as Have Read will appear here.",
                                    actionLabel = "View All Books",
                                    onAction = { selectSubTab(LibrarySubTab.ALL) }
                                )
                                else -> EmptyLibraryGlassCard(
                                    title = "No matching books",
                                    subtitle = "Try a different search term or clear the filter.",
                                    actionLabel = "Clear Search",
                                    onAction = viewModel::closeSearch
                                )
                            }
                        }
                    }
                )
            }
        }

        BookActionsOverlays(
            actionsViewModel = actionsController.actionsViewModel,
            controller = actionsController
        )
    }
}

@Composable
private fun LibraryHeader(
    visibleBooks: Int,
    totalLibraryBooks: Int,
    isFiltered: Boolean,
    dailyMinutes: Int,
    scanStatus: ScanStatus,
    hasPermission: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenStats: () -> Unit,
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
                    text = appStrings.libraryTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                val statusText = when (scanStatus) {
                    ScanStatus.Scanning -> "Indexing library..."
                    is ScanStatus.Error -> "Scan error"
                    else -> if (!hasPermission) {
                        "Folder not connected"
                    } else if (isFiltered) {
                        "$visibleBooks of $totalLibraryBooks"
                    } else if (visibleBooks == 1) {
                        "1 book"
                    } else {
                        "$visibleBooks books"
                    }
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (scanStatus is ScanStatus.Error) {
                        MaterialTheme.colorScheme.error
                    } else {
                        glassColors.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DailyGoalRingButton(
                dailyMinutes = dailyMinutes,
                onClick = onOpenStats
            )
            if (!hasPermission) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.FolderOpen,
                    contentDescription = "Allow All Files Access",
                    onClick = onGrantFullAccess,
                    size = 44.dp,
                    tint = glassColors.primaryAccent
                )
            } else {
                val isScanning = scanStatus is ScanStatus.Scanning
                if (isScanning) {
                    val infiniteTransition = rememberInfiniteTransition(label = "scan_refresh_spin")
                    val spinDegrees by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 900, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "scan_refresh_angle"
                    )
                    Box(
                        modifier = Modifier.graphicsLayer {
                            rotationZ = spinDegrees
                        }
                    ) {
                        LiquidGlassCircleButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Scanning device",
                            onClick = {},
                            size = 44.dp,
                            tint = glassColors.primaryAccent
                        )
                    }
                } else {
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Rescan Device",
                        onClick = onRescan,
                        size = 44.dp,
                        tint = glassColors.primaryAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        tintAlpha = 0.85f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss", maxLines = 1, softWrap = false)
                }
                TextButton(onClick = onRetry) {
                    Text("Retry", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun DailyGoalRingButton(
    dailyMinutes: Int,
    onClick: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val progress = (dailyMinutes / 30f).coerceIn(0f, 1f)
    val label = if (dailyMinutes >= 60) "${dailyMinutes / 60}h" else "${dailyMinutes}m"
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "Daily reading goal: $dailyMinutes of 30 minutes"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val strokePx = 3.5.dp.toPx()
            drawArc(
                color = glassColors.textSecondary.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = glassColors.secondaryTint,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = glassColors.textPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LibrarySubTabsRow(
    selectedTab: LibrarySubTab,
    onSelectTab: (LibrarySubTab) -> Unit
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LibrarySubTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val tabLabel = when (tab) {
                    LibrarySubTab.ALL -> appStrings.tabAll
                    LibrarySubTab.READING -> appStrings.tabReading
                    LibrarySubTab.TO_READ -> appStrings.tabToRead
                    LibrarySubTab.FINISHED -> appStrings.tabFinished
                    LibrarySubTab.COLLECTIONS -> appStrings.drawerCollections
                }
                Column(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable { onSelectTab(tab) }
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) glassColors.primaryAccent else glassColors.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .background(
                                if (isSelected) glassColors.primaryAccent else Color.Transparent
                            )
                    )
                }
            }
        }
        HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.14f))
    }
}

@Composable
private fun LibraryUtilityRow(
    count: Int,
    totalCount: Int?,
    layoutMode: LibraryLayoutMode,
    onToggleLayoutMode: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    val countLabel = when {
        totalCount != null -> "$count of $totalCount ${appStrings.booksUnit}"
        count == 1 -> "1 book"
        else -> "$count ${appStrings.booksUnit}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val isList = layoutMode == LibraryLayoutMode.LIST
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable { if (!isList) onToggleLayoutMode() }
                    .semantics {
                        role = Role.Tab
                        selected = isList
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appStrings.viewList,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isList) FontWeight.Bold else FontWeight.Normal,
                    textDecoration = if (isList) TextDecoration.Underline else TextDecoration.None,
                    color = if (isList) glassColors.primaryAccent else glassColors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable { if (isList) onToggleLayoutMode() }
                    .semantics {
                        role = Role.Tab
                        selected = !isList
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appStrings.viewGallery,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (!isList) FontWeight.Bold else FontWeight.Normal,
                    textDecoration = if (!isList) TextDecoration.Underline else TextDecoration.None,
                    color = if (!isList) glassColors.primaryAccent else glassColors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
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
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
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
                val context = LocalContext.current
                val coverBitmap by produceState<android.graphics.Bitmap?>(
                    initialValue = null,
                    key1 = item.book.id,
                    key2 = item.book.filePath
                ) {
                    value = BookCoverLoader.loadCover(context, item.book)
                }
                LiquidGlassPanel(
                    modifier = Modifier
                        .width(216.dp)
                        .heightIn(min = 86.dp)
                        .clickable { onBookClick(item.book.id) },
                    shape = RoundedCornerShape(16.dp),
                    tintAlpha = 0.72f,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 62.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    coverGradientForFormat(
                                        format = item.book.format,
                                        primary = glassColors.primaryAccent,
                                        secondary = glassColors.secondaryTint,
                                        isDark = glassColors.isDark
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = coverBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = item.book.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = item.book.format.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = item.book.displayTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = glassColors.secondaryTint,
                                    trackColor = glassColors.textSecondary.copy(alpha = 0.22f),
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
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
                color = glassColors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glassColors.textSecondary,
                textAlign = TextAlign.Center
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glassColors.primaryAccent
                    )
                ) {
                    Text(actionLabel, maxLines = 1, softWrap = false)
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

private fun coverGradientForFormat(
    format: BookFormat,
    primary: Color,
    secondary: Color,
    isDark: Boolean
): Brush {
    val (start, end) = when (format) {
        BookFormat.PDF -> (if (isDark) Color(0xFF2B4C7E) else primary) to Color(0xFF1F3659)
        BookFormat.EPUB -> (if (isDark) Color(0xFF3E6B56) else secondary) to Color(0xFF335746)
        BookFormat.MOBI -> Color(0xFF5D6A8A) to Color(0xFF2E384D)
        BookFormat.MD -> Color(0xFF4F6D7A) to Color(0xFF293B45)
        BookFormat.TXT -> Color(0xFF6B7280) to Color(0xFF374151)
        BookFormat.DOCX -> Color(0xFF3B669C) to Color(0xFF223C5E)
    }
    return Brush.linearGradient(listOf(start, end))
}
