package com.quillshelf.reader.ui.folders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.LayoutModeToggleButton
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun FoldersScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: FoldersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val horizontalPadding = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp

    val selectedFolder = uiState.selectedFolder
    BackHandler(enabled = selectedFolder != null) {
        viewModel.clearSelectedFolder()
    }

    LiquidGlassBackdrop {
        if (selectedFolder == null) {
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = statusBarTop + 16.dp,
                        bottom = 112.dp + navBarBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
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
                            Text(
                                text = appStrings.drawerFolders,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary
                            )
                            Text(
                                text = "${uiState.folders.size} folders",
                                style = MaterialTheme.typography.bodySmall,
                                color = glassColors.textSecondary
                            )
                        }
                    }
                }

                if (uiState.folders.isEmpty()) {
                    item {
                        LiquidGlassPanel(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No folders found",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = "Indexed books will be grouped by their device directory here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.folders,
                        key = { it.path }
                    ) { folder ->
                        LiquidGlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { viewModel.selectFolder(folder.path) },
                            shape = RoundedCornerShape(20.dp),
                            tintAlpha = 0.68f,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glassColors.primaryAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = glassColors.primaryAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = folder.path,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(glassColors.primaryAccent.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (folder.bookCount == 1) "1 book" else "${folder.bookCount} books",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.primaryAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        } else {
            val inProgressIds = remember(selectedFolder.books) {
                selectedFolder.books.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
            }
            val actionsController = rememberBookActionsController(
                visibleBooks = selectedFolder.books.map { it.book },
                inProgressBookIds = inProgressIds
            )

            BookCollectionView(
                books = selectedFolder.books,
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                LiquidGlassCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to folders",
                                    onClick = viewModel::clearSelectedFolder,
                                    size = 40.dp,
                                    tint = glassColors.textPrimary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedFolder.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = selectedFolder.path,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            LayoutModeToggleButton(
                                layoutMode = uiState.layoutMode,
                                onToggle = viewModel::toggleLayoutMode
                            )
                        }
                    }
                }
            )

            BookActionsOverlays(
                actionsViewModel = actionsController.actionsViewModel,
                controller = actionsController
            )
        }
    }
}
