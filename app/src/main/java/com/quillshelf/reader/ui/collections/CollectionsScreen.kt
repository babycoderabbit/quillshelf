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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.domain.model.BookCollection
import com.quillshelf.reader.ui.components.BookActionsOverlays
import com.quillshelf.reader.ui.components.BookCollectionView
import com.quillshelf.reader.ui.components.LayoutModeToggleButton
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.rememberBookActionsController
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun CollectionsScreen(
    onOpenBook: (Long) -> Unit,
    onOpenDrawer: () -> Unit = {},
    viewModel: CollectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val collectionError by viewModel.collectionError.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(collectionError) {
        val msg = collectionError ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        viewModel.clearCollectionError()
    }
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val horizontalPadding = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp

    var showCreateDialog by remember { mutableStateOf(false) }
    var collectionToRename by remember { mutableStateOf<BookCollection?>(null) }
    var collectionToDelete by remember { mutableStateOf<BookCollection?>(null) }

    val selectedCollection = uiState.selectedCollection
    BackHandler(enabled = selectedCollection != null) {
        viewModel.clearSelectedCollection()
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extraBottomPadding = LocalExtraBottomBarPadding.current

    LiquidGlassBackdrop {
        if (selectedCollection == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = statusBarTop + 16.dp,
                        bottom = 112.dp + navBarBottom + extraBottomPadding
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
                                size = 44.dp,
                                tint = glassColors.textPrimary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStrings.drawerCollections,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = if (uiState.collections.size == 1) {
                                        "1 collection"
                                    } else {
                                        "${uiState.collections.size} collections"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.size(8.dp))

                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glassColors.primaryAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = appStrings.newItem,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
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
                                    color = glassColors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Group your books into custom collections for reading lists, topics, or series.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary,
                                    textAlign = TextAlign.Center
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
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { viewModel.selectCollection(entry.collection.id) },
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
                                IconButton(
                                    onClick = { collectionToRename = entry.collection }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Rename collection",
                                        tint = glassColors.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { collectionToDelete = entry.collection }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete collection",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        } else {
            val inProgressIds = remember(uiState.selectedCollectionBooks) {
                uiState.selectedCollectionBooks.filter { it.progress != null }.mapTo(HashSet()) { it.book.id }
            }
            val actionsController = rememberBookActionsController(
                visibleBooks = uiState.selectedCollectionBooks.map { it.book },
                inProgressBookIds = inProgressIds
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
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = statusBarTop + 16.dp,
                    bottom = 112.dp + navBarBottom + extraBottomPadding
                ),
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
                                    size = 44.dp,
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
                                color = glassColors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Add books to this collection from the library or when creating a collection.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glassColors.textSecondary,
                                textAlign = TextAlign.Center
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

        if (showCreateDialog) {
            CreateCollectionGlassDialog(
                books = uiState.allBooks,
                onCreate = { name, selectedIds, onError, onSuccess ->
                    viewModel.createCollection(
                        name = name,
                        selectedBookIds = selectedIds,
                        onError = onError,
                        onSuccess = onSuccess
                    )
                },
                onDismiss = { showCreateDialog = false }
            )
        }

        collectionToRename?.let { target ->
            RenameCollectionGlassDialog(
                target = target,
                onRename = { newName, onError, onSuccess ->
                    viewModel.renameCollection(
                        collectionId = target.id,
                        newName = newName,
                        onError = onError,
                        onSuccess = onSuccess
                    )
                },
                onDismiss = { collectionToRename = null }
            )
        }

        collectionToDelete?.let { target ->
            DeleteCollectionGlassDialog(
                target = target,
                onConfirm = {
                    viewModel.deleteCollection(target.id)
                    collectionToDelete = null
                },
                onDismiss = { collectionToDelete = null }
            )
        }
    }
}

@Composable
private fun RenameCollectionGlassDialog(
    target: BookCollection,
    onRename: (String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var renameText by remember(target.id) { mutableStateOf(target.name) }
    var inlineError by remember(target.id) { mutableStateOf<String?>(null) }
    var isSubmitting by remember(target.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .imePadding()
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
                    .widthIn(max = 460.dp)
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
                            text = "Rename Collection",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = glassColors.textPrimary
                        )
                        LiquidGlassCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close dialog",
                            onClick = onDismiss,
                            size = 44.dp,
                            tint = glassColors.textPrimary
                        )
                    }

                    OutlinedTextField(
                        value = renameText,
                        onValueChange = {
                            renameText = it
                            inlineError = null
                        },
                        label = { Text("Collection name") },
                        singleLine = true,
                        isError = inlineError != null,
                        supportingText = inlineError?.let { err ->
                            { Text(err, color = MaterialTheme.colorScheme.error) }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glassColors.primaryAccent,
                            focusedLabelColor = glassColors.primaryAccent,
                            cursorColor = glassColors.primaryAccent,
                            focusedTextColor = glassColors.textPrimary,
                            unfocusedTextColor = glassColors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        OutlinedButton(onClick = onDismiss, enabled = !isSubmitting) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                isSubmitting = true
                                inlineError = null
                                onRename(
                                    renameText,
                                    { err ->
                                        isSubmitting = false
                                        inlineError = err
                                    },
                                    {
                                        isSubmitting = false
                                        onDismiss()
                                    }
                                )
                            },
                            enabled = renameText.isNotBlank() && !isSubmitting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glassColors.primaryAccent
                            )
                        ) {
                            Text("Rename")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteCollectionGlassDialog(
    target: BookCollection,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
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
                    .widthIn(max = 440.dp)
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
                    Text(
                        text = "Delete collection?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Delete \"${target.name}\"? Books in this collection won't be deleted from your library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onConfirm,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCollectionGlassDialog(
    books: List<Book>,
    onCreate: (String, Set<Long>, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var name by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .imePadding()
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
                        size = 44.dp,
                        tint = glassColors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        inlineError = null
                    },
                    label = { Text("Collection name") },
                    singleLine = true,
                    isError = inlineError != null,
                    supportingText = inlineError?.let { err ->
                        { Text(err, color = MaterialTheme.colorScheme.error) }
                    },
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
                            .weight(1f, fill = false)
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
                    OutlinedButton(onClick = onDismiss, enabled = !isSubmitting) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            isSubmitting = true
                            inlineError = null
                            onCreate(
                                name,
                                selectedIds,
                                { err ->
                                    isSubmitting = false
                                    inlineError = err
                                },
                                {
                                    isSubmitting = false
                                    onDismiss()
                                }
                            )
                        },
                        enabled = name.isNotBlank() && !isSubmitting,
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
}
