package com.quillshelf.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.domain.model.Annotation
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.ui.components.LiquidGlassCircleButton
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HighlightAnnotationDialog(
    blockText: String,
    initialText: String? = null,
    initialNote: String = "",
    initialColor: AnnotationColor = AnnotationColor.YELLOW,
    isBookmarked: Boolean = false,
    translatorBaseUrl: String,
    useExternalDictionaryApp: Boolean,
    onAddToDictionary: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (highlightedText: String, note: String?, color: AnnotationColor) -> Unit
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    var selectedText by remember(blockText, initialText) {
        mutableStateOf((initialText?.takeIf { it.isNotBlank() } ?: blockText).take(2000))
    }
    var noteText by remember(blockText, initialNote) { mutableStateOf(initialNote) }
    var selectedColor by remember(blockText, initialColor) { mutableStateOf(initialColor) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .imePadding()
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
            tintAlpha = 0.92f,
            blurRadius = 26.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = LocalAppStrings.current.highlightAndNote,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = glassColors.textPrimary,
                    unfocusedTextColor = glassColors.textPrimary,
                    cursorColor = glassColors.primaryAccent,
                    focusedBorderColor = glassColors.primaryAccent,
                    unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f),
                    focusedLabelColor = glassColors.primaryAccent,
                    unfocusedLabelColor = glassColors.textSecondary
                )

                OutlinedTextField(
                    value = selectedText,
                    onValueChange = { selectedText = it },
                    label = { Text("Highlighted text") },
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            OpenDocumentsManager.suppressNextLeaveHintGlobal()
                            ExternalLookupHelper.openTranslator(
                                context = context,
                                text = selectedText,
                                baseUrl = translatorBaseUrl
                            )
                        },
                        label = { Text("Translate") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    val clipboard = LocalClipboardManager.current
                    AssistChip(
                        onClick = {
                            val trimmed = selectedText.trim()
                            if (trimmed.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(trimmed))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            }
                        },
                        label = { Text("Copy") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            val wasBookmarked = isBookmarked
                            onToggleBookmark()
                            Toast.makeText(
                                context,
                                if (wasBookmarked) "Bookmark removed" else "Bookmark added",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        label = { Text(if (isBookmarked) "Bookmarked" else "Bookmark") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = if (isBookmarked) glassColors.primaryAccent else glassColors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            val trimmed = selectedText.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddToDictionary(trimmed)
                                if (useExternalDictionaryApp) {
                                    OpenDocumentsManager.suppressNextLeaveHintGlobal()
                                    ExternalLookupHelper.lookupInExternalDictionary(context, trimmed)
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Added \"$trimmed\" to Dictionary",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        label = { Text("Dictionary") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            OpenDocumentsManager.suppressNextLeaveHintGlobal()
                            ExternalLookupHelper.openWebSearch(context, selectedText)
                        },
                        label = { Text("Web Search") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { color ->
                        val isSelected = color == selectedColor
                        val colorLabel = "${color.name.lowercase().replaceFirstChar { it.uppercase() }} highlight"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = colorLabel
                                    role = Role.RadioButton
                                    selected = isSelected
                                }
                                .clickable { selectedColor = color },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(color.argbHex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, glassColors.textPrimary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note (optional)") },
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text(LocalAppStrings.current.cancel)
                    }
                    Spacer(modifier = Modifier.size(10.dp))
                    Button(
                        onClick = { onSave(selectedText, noteText, selectedColor) },
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text(LocalAppStrings.current.save)
                    }
                }
            }
        }
    }
}

internal fun parseAnnotationOffset(position: String): Long? {
    return if (position.startsWith("bookmark:")) {
        position.removePrefix("bookmark:").toLongOrNull()
    } else {
        position.substringBefore(":").toLongOrNull()
    }
}

@Composable
internal fun AnnotationsOverlay(
    visible: Boolean,
    annotations: List<Annotation>,
    onSelectAnnotation: (Annotation) -> Unit,
    onDeleteAnnotation: (Annotation) -> Unit,
    onUpdateAnnotationColor: (Annotation, AnnotationColor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val sortedAnnotations = remember(annotations) {
        annotations.sortedByDescending { it.timestamp }
    }
    val nestedGroupBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                var sheetDragY by remember(visible) { mutableFloatStateOf(0f) }
                LiquidGlassPanel(
                    modifier = Modifier
                        .offset { IntOffset(0, sheetDragY.roundToInt().coerceAtLeast(0)) }
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.70f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    tintAlpha = 0.92f,
                    blurRadius = 26.dp,
                    shadowElevation = 20.dp,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        sheetDragY = (sheetDragY + delta).coerceAtLeast(0f)
                                    },
                                    onDragStopped = {
                                        if (sheetDragY > 140f) {
                                            onDismiss()
                                        }
                                        sheetDragY = 0f
                                    }
                                )
                                .padding(top = 12.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (glassColors.isDark) Color.White.copy(alpha = 0.28f)
                                        else Color.Black.copy(alpha = 0.20f)
                                    )
                                    .border(
                                        width = 0.5.dp,
                                        color = if (glassColors.isDark) {
                                            Color.White.copy(alpha = 0.35f)
                                        } else {
                                            Color.Black.copy(alpha = 0.14f)
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 14.dp, start = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Notes & Highlights",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close Notes & Highlights",
                                onClick = onDismiss,
                                size = 44.dp
                            )
                        }

                        if (sortedAnnotations.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No notes, highlights, or bookmarks yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(nestedGroupBg),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(sortedAnnotations, key = { it.id }) { annotation ->
                                    val isBookmark = annotation.position.startsWith("bookmark:")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectAnnotation(annotation) }
                                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isBookmark) glassColors.secondaryTint
                                                            else Color(annotation.color.argbHex)
                                                        )
                                                )
                                                Text(
                                                    text = if (isBookmark) "Bookmark" else "Highlight",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = glassColors.primaryAccent
                                                )
                                            }
                                            Text(
                                                text = annotation.highlightedText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glassColors.textPrimary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!annotation.note.isNullOrBlank()) {
                                                Text(
                                                    text = annotation.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = glassColors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!isBookmark) {
                                                Row(
                                                    modifier = Modifier.padding(top = 2.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    AnnotationColor.entries.forEach { colorOption ->
                                                        val isCurrent = annotation.color == colorOption
                                                        val colorLabel = "${colorOption.name.lowercase().replaceFirstChar { it.uppercase() }} highlight"
                                                        Box(
                                                            modifier = Modifier
                                                                .size(44.dp)
                                                                .clip(CircleShape)
                                                                .semantics {
                                                                    contentDescription = colorLabel
                                                                    role = Role.RadioButton
                                                                    selected = isCurrent
                                                                }
                                                                .clickable {
                                                                    onUpdateAnnotationColor(annotation, colorOption)
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(if (isCurrent) 20.dp else 16.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(colorOption.argbHex))
                                                                    .then(
                                                                        if (isCurrent) {
                                                                            Modifier.border(2.dp, glassColors.textPrimary, CircleShape)
                                                                        } else {
                                                                            Modifier
                                                                        }
                                                                    )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteAnnotation(annotation) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete annotation",
                                                tint = glassColors.textSecondary
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = glassColors.textSecondary.copy(alpha = 0.12f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun sharePlainText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Share text")
    if (context !is Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}
