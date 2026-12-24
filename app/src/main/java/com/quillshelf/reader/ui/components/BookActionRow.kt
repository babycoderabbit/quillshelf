package com.quillshelf.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Exact 5-icon book action row rendered on long-press/selection in BookCollectionView:
 * Favorite (star), To Read (clock), Have Read (double-check), Collections (bookshelf), More (three-dot).
 */
@Composable
fun BookActionRow(
    book: Book,
    onToggleFavorite: () -> Unit,
    onToggleToRead: () -> Unit,
    onToggleHaveRead: () -> Unit,
    onOpenCollections: () -> Unit,
    onShare: () -> Unit,
    onMoveToTrash: () -> Unit,
    onEdit: () -> Unit,
    onRemoveFromReading: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    var moreExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionToggleIcon(
            icon = if (book.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
            contentDescription = if (book.isFavorite) "Remove from Favorites" else "Add to Favorites",
            isActive = book.isFavorite,
            activeTint = glassColors.primaryAccent,
            onClick = onToggleFavorite
        )

        ActionToggleIcon(
            icon = Icons.Rounded.Schedule,
            contentDescription = if (book.toRead) "Remove from To Read" else "Add to To Read",
            isActive = book.toRead,
            activeTint = glassColors.primaryAccent,
            onClick = onToggleToRead
        )

        ActionToggleIcon(
            icon = Icons.Rounded.DoneAll,
            contentDescription = if (book.haveRead) "Mark as unread" else "Mark as Have Read",
            isActive = book.haveRead,
            activeTint = glassColors.secondaryTint,
            onClick = onToggleHaveRead
        )

        ActionToggleIcon(
            icon = Icons.Rounded.LibraryBooks,
            contentDescription = "Collections",
            isActive = false,
            activeTint = glassColors.primaryAccent,
            onClick = onOpenCollections
        )

        Box {
            ActionToggleIcon(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "More actions",
                isActive = moreExpanded,
                activeTint = glassColors.primaryAccent,
                onClick = { moreExpanded = true }
            )

            DropdownMenu(
                expanded = moreExpanded,
                onDismissRequest = { moreExpanded = false },
                shape = RoundedCornerShape(16.dp),
                containerColor = glassColors.glassTint.copy(alpha = 0.96f)
            ) {
                DropdownMenuItem(
                    text = { Text("Share", color = glassColors.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = glassColors.textPrimary
                        )
                    },
                    onClick = {
                        moreExpanded = false
                        onShare()
                    }
                )
                if (onRemoveFromReading != null) {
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
                            moreExpanded = false
                            onRemoveFromReading()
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
                        moreExpanded = false
                        onMoveToTrash()
                    }
                )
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
                        moreExpanded = false
                        onEdit()
                    }
                )
            }
        }
    }
}

@Composable
private fun ActionToggleIcon(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    activeTint: Color,
    onClick: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                if (isActive) activeTint.copy(alpha = 0.16f) else Color.Transparent
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) activeTint else glassColors.textSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}
