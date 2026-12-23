package com.quillshelf.reader.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalGlassColors
import kotlin.math.roundToInt

/**
 * Multi-select top bar rendered when books are selected:
 * Close + count, Collections icon (bulk add/remove), Share icon (bulk share),
 * and three-dot menu with Move to Trash, Copy, and Select All.
 */
@Composable
fun MultiSelectTopBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onOpenCollections: () -> Unit,
    onShareSelected: () -> Unit,
    onMoveToTrashSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onSelectAll: () -> Unit,
    onRemoveFromReadingSelected: (() -> Unit)? = null,
    onEditSelected: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    LiquidGlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        tintAlpha = 0.74f,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Exit selection mode",
                    onClick = onClearSelection,
                    size = 38.dp,
                    tint = glassColors.textPrimary
                )
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassCircleButton(
                    icon = Icons.Rounded.LibraryBooks,
                    contentDescription = "Collections",
                    onClick = onOpenCollections,
                    size = 38.dp,
                    tint = glassColors.primaryAccent
                )

                LiquidGlassCircleButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share selected books",
                    onClick = onShareSelected,
                    size = 38.dp,
                    tint = glassColors.primaryAccent
                )

                Box {
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More selection actions",
                        onClick = { menuExpanded = true },
                        size = 38.dp,
                        tint = glassColors.textPrimary
                    )

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = glassColors.glassTint.copy(alpha = 0.96f)
                    ) {
                        if (onRemoveFromReadingSelected != null) {
                            DropdownMenuItem(
                                text = { Text("Remove from Reading", color = glassColors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.HistoryToggleOff,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRemoveFromReadingSelected()
                                }
                            )
                        }
                        if (onEditSelected != null) {
                            DropdownMenuItem(
                                text = { Text("Edit", color = glassColors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onEditSelected()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onMoveToTrashSelected()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy", color = glassColors.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = glassColors.textPrimary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onCopySelected()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Select All", color = glassColors.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SelectAll,
                                    contentDescription = null,
                                    tint = glassColors.textPrimary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onSelectAll()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating, draggable multi-select action bar reachable from anywhere on screen
 * without scrolling back to the top of the list.
 */
object MultiSelectDockState {
    var isActive by mutableStateOf(false)
}

@Composable
fun FloatingMultiSelectBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onOpenCollections: () -> Unit,
    onShareSelected: () -> Unit,
    onMoveToTrashSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onSelectAll: () -> Unit,
    onRemoveFromReadingSelected: (() -> Unit)? = null,
    onEditSelected: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var menuExpanded by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        MultiSelectDockState.isActive = true
        onDispose { MultiSelectDockState.isActive = false }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(-300f, 300f)
                        dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-900f, 160f)
                    }
                },
            shape = RoundedCornerShape(24.dp),
            tintAlpha = 0.90f,
            blurRadius = 24.dp,
            shadowElevation = 16.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = "Drag floating toolbar",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Exit selection mode",
                        onClick = onClearSelection,
                        size = 36.dp,
                        tint = glassColors.textPrimary
                    )
                    Text(
                        text = "$selectedCount",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = glassColors.textPrimary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.LibraryBooks,
                        contentDescription = "Collections",
                        onClick = onOpenCollections,
                        size = 38.dp,
                        tint = glassColors.primaryAccent
                    )

                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share selected books",
                        onClick = onShareSelected,
                        size = 38.dp,
                        tint = glassColors.primaryAccent
                    )

                    Box {
                        LiquidGlassCircleButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "More selection actions",
                            onClick = { menuExpanded = true },
                            size = 38.dp,
                            tint = glassColors.textPrimary
                        )

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = glassColors.glassTint.copy(alpha = 0.96f)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToTrashSelected()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy", color = glassColors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCopySelected()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Select All", color = glassColors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.SelectAll,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSelectAll()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
