package com.quillshelf.reader.ui.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.LayoutModeToggleButton
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun CollectionsScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: CollectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val horizontalPadding = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp

    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedCollection = uiState.selectedCollection
    BackHandler(enabled = selectedCollection != null) {
        viewModel.clearSelectedCollection()
    }

    LiquidGlassBackdrop(
        modifier = Modifier.statusBarsPadding()
    ) {
        if (selectedCollection == null) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 16.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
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
                                    text = "Collections",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = "${uiState.collections.size} collections",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                            }
                        }

                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glassColors.primaryAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Create Collection",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (uiState.collections.isEmpty()) {
                    item {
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
                                    text = "No collections yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = "Group your books into custom collections for reading lists, topics, or series.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary
                                )
                                Button(
                                    onClick = { showCreateDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = glassColors.primaryAccent
                                    )
                                ) {
                                    Text("Create Collection")
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.collections,
                        key = { it.collection.id }
                    ) { entry ->
                        LiquidGlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectCollection(entry.collection.id) },
                            shape = RoundedCornerShape(22.dp),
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
                                        imageVector = Icons.Rounded.CollectionsBookmark,
                                        contentDescription = null,
                                        tint = glassColors.primaryAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.collection.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (entry.bookCount == 1) "1 book" else "${entry.bookCount} books",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val actionsController = rememberBookActionsController(
                visibleBooks = uiState.selectedCollectionBooks.map { it.book }
            )

            BookCollectionView(
                books = uiState.selectedCollectionBooks,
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
                                    contentDescription = "Back to collections",
                                    onClick = viewModel::clearSelectedCollection,
                                    size = 40.dp,
                                    tint = glassColors.textPrimary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedCollection.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val count = uiState.selectedCollectionBooks.size
                                    Text(
                                        text = if (count == 1) "1 book" else "$count books",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.textSecondary
                                    )
                                }
                            }

                            LayoutModeToggleButton(
                                layoutMode = uiState.layoutMode,
                                onToggle = viewModel::toggleLayoutMode
                            )
                        }
                    }
                },
                emptyContent = {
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
                                text = "This collection is empty",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary
                            )
                            Text(
                                text = "Add books to this collection from the library or when creating a collection.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glassColors.textSecondary
                            )
                        }
                    }
                }
            )

            BookActionsOverlays(actionsViewModel = actionsController.actionsViewModel)
        }

        if (showCreateDialog) {
            CreateCollectionGlassDialog(
                books = uiState.allBooks,
                onCreate = { name, selectedIds ->
                    viewModel.createCollection(name, selectedIds)
                    showCreateDialog = false
                },
                onDismiss = { showCreateDialog = false }
            )
        }
    }
}

@Composable
private fun CreateCollectionGlassDialog(
    books: List<Book>,
    onCreate: (String, Set<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var name by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.74f,
            blurRadius = 26.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Create Collection",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = glassColors.textPrimary
                    )
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close dialog",
                        onClick = onDismiss,
                        size = 34.dp,
                        tint = glassColors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glassColors.primaryAccent,
                        focusedLabelColor = glassColors.primaryAccent,
                        cursorColor = glassColors.primaryAccent,
                        focusedTextColor = glassColors.textPrimary,
                        unfocusedTextColor = glassColors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Select books to add (${selectedIds.size} selected)",
                    style = MaterialTheme.typography.labelLarge,
                    color = glassColors.textSecondary
                )

                if (books.isEmpty()) {
                    Text(
                        text = "No indexed books available yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                } else {
                    val listBg = if (glassColors.isDark) {
                        Color.White.copy(alpha = 0.06f)
                    } else {
                        Color.Black.copy(alpha = 0.04f)
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(listBg),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(
                            items = books,
                            key = { it.id }
                        ) { book ->
                            val isChecked = book.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (isChecked) {
                                            selectedIds - book.id
                                        } else {
                                            selectedIds + book.id
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) {
                                            selectedIds + book.id
                                        } else {
                                            selectedIds - book.id
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = glassColors.primaryAccent
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = book.displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = book.author?.takeIf { it.isNotBlank() } ?: book.format.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onCreate(name, selectedIds) },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glassColors.primaryAccent
                        )
                    ) {
                        Text("Create")
                    }
                }
            }
        }
    }
}
