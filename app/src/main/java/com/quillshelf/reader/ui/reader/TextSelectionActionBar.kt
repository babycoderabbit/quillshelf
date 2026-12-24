package com.quillshelf.reader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quillshelf.reader.domain.model.AnnotationColor

/**
 * Floating dark iOS/Apple-Books-style selection action bar shown when text is
 * selected in either Original PDF Pages or Reflowed Reading mode.
 * Includes an inline highlight color picker strip so users can choose any color in 1 tap.
 */
@Composable
fun TextSelectionActionBar(
    onHighlight: () -> Unit,
    onCopy: () -> Unit,
    onDictionary: () -> Unit,
    onWebSearch: () -> Unit,
    onTranslate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onHighlightWithColor: ((AnnotationColor) -> Unit)? = null,
    onNote: (() -> Unit)? = null
) {
    var showColorPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showColorPicker && onHighlightWithColor != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF1F2125),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { colorOption ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(colorOption.argbHex))
                                .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                .clickable {
                                    showColorPicker = false
                                    onHighlightWithColor(colorOption)
                                }
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.widthIn(max = 360.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF1F2125),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SelectionActionItem(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = "Highlight",
                    onClick = {
                        if (onHighlightWithColor != null) {
                            showColorPicker = !showColorPicker
                        } else {
                            onHighlight()
                        }
                    }
                )
                if (onNote != null) {
                    SelectionDivider()
                    SelectionActionItem(
                        icon = Icons.Rounded.EditNote,
                        label = "Note",
                        onClick = onNote
                    )
                }
                SelectionDivider()
                SelectionActionItem(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    onClick = onCopy
                )
                SelectionDivider()
                SelectionActionItem(
                    icon = Icons.Rounded.MenuBook,
                    label = "Dictionary",
                    onClick = onDictionary
                )
                SelectionDivider()
                SelectionActionItem(
                    icon = Icons.Rounded.Search,
                    label = "Search",
                    onClick = onWebSearch
                )
                SelectionDivider()
                SelectionActionItem(
                    icon = Icons.Rounded.Translate,
                    label = "Translate",
                    onClick = onTranslate
                )
                SelectionDivider()
                SelectionActionItem(
                    icon = Icons.Rounded.Close,
                    label = "Done",
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun SelectionActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color(0xFFE5E7EB),
            maxLines = 1
        )
    }
}

@Composable
private fun SelectionDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}
