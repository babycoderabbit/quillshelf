package com.quillshelf.reader.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.library.BookWithProgress
import com.quillshelf.reader.ui.theme.LocalGlassColors
import java.io.File

enum class BookSortOption(val label: String) {
    NAME("Name"),
    FILE_NAME("File name"),
    FILE_FORMAT("File format"),
    FILE_SIZE("File size"),
    MODIFIED_TIME("Modified time"),
    DATE_READ("Date read")
}

fun sortBooks(books: List<BookWithProgress>, option: BookSortOption): List<BookWithProgress> {
    return when (option) {
        BookSortOption.NAME -> books.sortedBy { it.book.displayTitle.lowercase() }
        BookSortOption.FILE_NAME -> books.sortedBy { File(it.book.filePath).name.lowercase() }
        BookSortOption.FILE_FORMAT -> books.sortedBy { it.book.format.name }
        BookSortOption.FILE_SIZE -> books.sortedByDescending { it.book.fileSizeBytes }
        BookSortOption.MODIFIED_TIME -> books.sortedByDescending { it.book.lastModified }
        BookSortOption.DATE_READ -> books.sortedByDescending { it.progress?.lastReadTimestamp ?: 0L }
    }
}

@Composable
fun BookSortDropdownButton(
    selectedSort: BookSortOption?,
    onSelectSort: (BookSortOption) -> Unit,
    onClearList: (() -> Unit)? = null,
    listTitle: String? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val glassColors = LocalGlassColors.current

    Box(modifier = modifier) {
        LiquidGlassCircleButton(
            icon = Icons.AutoMirrored.Rounded.Sort,
            contentDescription = "Sort books",
            onClick = { expanded = true }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = glassColors.glassTint.copy(alpha = 0.96f)
        ) {
            BookSortOption.entries.forEach { option ->
                val isSelected = option == selectedSort
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = glassColors.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectSort(option)
                    }
                )
            }

            if (onClearList != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Clear list",
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        expanded = false
                        showClearConfirm = true
                    }
                )
            }
        }
    }

    if (showClearConfirm && onClearList != null) {
        val resolvedTitle = listTitle?.takeIf { it.isNotBlank() } ?: "list"
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear $resolvedTitle?") },
            text = { Text("This will remove all items from $resolvedTitle. Your files will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearList()
                    }
                ) {
                    Text(
                        text = "Clear",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun GroupedViewReturnChip(
    activeSort: BookSortOption,
    onReturnToGrouped: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current

    LiquidGlassPanel(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onReturnToGrouped),
        shape = CircleShape,
        tintAlpha = 0.68f,
        blurRadius = 18.dp,
        shadowElevation = 4.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = "Sorted by ${activeSort.label} · Grouped view",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
