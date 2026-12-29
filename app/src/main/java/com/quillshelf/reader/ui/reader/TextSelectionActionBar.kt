package com.quillshelf.reader.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Floating selection action bar shown when text is selected in Original PDF Pages
 * or Reflowed/DOCX modes. Matches the active chrome/page theme with 1-tap highlight
 * color dots and unified actions.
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
    onNote: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onReadFromHere: (() -> Unit)? = null,
    onAllHighlights: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    selectedText: String = "",
    surfaceColor: Color? = null,
    borderColor: Color? = null,
    contentColor: Color? = null,
    secondaryContentColor: Color? = null
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val resolvedSurface = surfaceColor ?: if (glassColors.isDark) Color(0xFF1A1C20) else Color(0xFFF3F4F8)
    val isDarkSurface = resolvedSurface.luminance() < 0.5f
    val resolvedText = contentColor ?: if (isDarkSurface) Color(0xFFF3F4F6) else Color(0xFF111317)
    val resolvedSecondary = secondaryContentColor ?: resolvedText.copy(alpha = 0.78f)
    val resolvedBorder = borderColor ?: resolvedText.copy(alpha = 0.16f)
    var moreExpanded by remember { mutableStateOf(false) }
    val processTextApps = remember(context, moreExpanded) {
        if (moreExpanded) ExternalLookupHelper.queryProcessTextApps(context) else emptyList()
    }

    Surface(
        modifier = modifier.widthIn(max = 380.dp),
        shape = RoundedCornerShape(16.dp),
        color = resolvedSurface,
        border = BorderStroke(1.dp, resolvedBorder),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (onHighlightWithColor != null) {
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { colorOption ->
                        val colorLabel = "${colorOption.name.lowercase().replaceFirstChar { it.uppercase() }} highlight"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = colorLabel
                                    role = Role.RadioButton
                                    selected = false
                                }
                                .clickable { onHighlightWithColor(colorOption) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorOption.argbHex))
                                    .border(1.5.dp, resolvedText.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                    }
                }
                HorizontalDivider(color = resolvedBorder)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onHighlightWithColor == null) {
                    SelectionActionItem(
                        icon = Icons.Rounded.Bookmark,
                        label = "Highlight",
                        tint = resolvedText,
                        secondaryTint = resolvedSecondary,
                        onClick = onHighlight
                    )
                    SelectionDivider(resolvedBorder)
                }
                SelectionActionItem(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    tint = resolvedText,
                    secondaryTint = resolvedSecondary,
                    onClick = onCopy
                )
                if (onNote != null) {
                    SelectionDivider(resolvedBorder)
                    SelectionActionItem(
                        icon = Icons.Rounded.EditNote,
                        label = "Note",
                        tint = resolvedText,
                        secondaryTint = resolvedSecondary,
                        onClick = onNote
                    )
                }
                SelectionDivider(resolvedBorder)
                SelectionActionItem(
                    icon = Icons.Rounded.Translate,
                    label = "Translate",
                    tint = resolvedText,
                    secondaryTint = resolvedSecondary,
                    onClick = onTranslate
                )
                SelectionDivider(resolvedBorder)
                SelectionActionItem(
                    icon = Icons.Rounded.MenuBook,
                    label = "Dictionary",
                    tint = resolvedText,
                    secondaryTint = resolvedSecondary,
                    onClick = onDictionary
                )
                if (onSelectAll != null) {
                    SelectionDivider(resolvedBorder)
                    SelectionActionItem(
                        icon = Icons.Rounded.SelectAll,
                        label = "Select All",
                        tint = resolvedText,
                        secondaryTint = resolvedSecondary,
                        onClick = onSelectAll
                    )
                }
                if (onReadFromHere != null) {
                    SelectionDivider(resolvedBorder)
                    SelectionActionItem(
                        icon = Icons.Rounded.VolumeUp,
                        label = "Read from here",
                        tint = resolvedText,
                        secondaryTint = resolvedSecondary,
                        onClick = onReadFromHere
                    )
                }
                SelectionDivider(resolvedBorder)
                Box {
                    SelectionActionItem(
                        icon = Icons.Rounded.MoreVert,
                        label = "More",
                        tint = resolvedText,
                        secondaryTint = resolvedSecondary,
                        onClick = { moreExpanded = true }
                    )
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = resolvedSurface
                    ) {
                        if (onAllHighlights != null) {
                            DropdownMenuItem(
                                text = { Text("All Highlights", color = resolvedText) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Bookmark, null, tint = resolvedText)
                                },
                                onClick = {
                                    moreExpanded = false
                                    onAllHighlights()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Web Search", color = resolvedText) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, null, tint = resolvedText)
                            },
                            onClick = {
                                moreExpanded = false
                                onWebSearch()
                            }
                        )
                        if (onShare != null) {
                            DropdownMenuItem(
                                text = { Text("Share", color = resolvedText) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, null, tint = resolvedText)
                                },
                                onClick = {
                                    moreExpanded = false
                                    onShare()
                                }
                            )
                        }
                        if (processTextApps.isNotEmpty() && selectedText.isNotBlank()) {
                            HorizontalDivider(color = resolvedBorder)
                            processTextApps.forEach { app ->
                                DropdownMenuItem(
                                    text = { Text(app.label, color = resolvedText) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.OpenInNew, null, tint = resolvedText)
                                    },
                                    onClick = {
                                        val textToSend = selectedText
                                        moreExpanded = false
                                        onDismiss()
                                        ExternalLookupHelper.launchProcessTextApp(context, app, textToSend)
                                    }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("Done", color = resolvedText) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Close, null, tint = resolvedText)
                            },
                            onClick = {
                                moreExpanded = false
                                onDismiss()
                            }
                        )
                    }
                }
                SelectionDivider(resolvedBorder)
                SelectionActionItem(
                    icon = Icons.Rounded.Close,
                    label = "Done",
                    tint = resolvedText,
                    secondaryTint = resolvedSecondary,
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
    tint: Color,
    secondaryTint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = secondaryTint,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectionDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(color)
    )
}
