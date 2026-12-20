package com.quillshelf.reader.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.domain.model.BookCollection
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Liquid Glass bottom sheet for single-book or bulk multi-select collection management:
 * 1. "Add to existing Collection" (multi-select)
 * 2. "Create new Collection" (name input, adds selected book(s))
 * 3. "Remove from Collection" (shown only for Collections the book(s) already belong to)
 */
@Composable
fun BookCollectionsBottomSheet(
    visible: Boolean,
    selectedBookCount: Int,
    allCollections: List<BookCollection>,
    memberCollectionIds: Set<Long>,
    onAddToCollections: (Set<Long>) -> Unit,
    onCreateAndAddCollection: (String) -> Unit,
    onRemoveFromCollection: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    var checkedCollectionIds by remember(visible) { mutableStateOf(emptySet<Long>()) }
    var newCollectionName by remember(visible) { mutableStateOf("") }

    val nestedGroupBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

    val memberCollections = remember(allCollections, memberCollectionIds) {
        allCollections.filter { it.id in memberCollectionIds }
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
                LiquidGlassPanel(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.75f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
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
                                .padding(top = 10.dp),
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
                                        color = Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 12.dp, start = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Collections",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = if (selectedBookCount <= 1) "Manage book collections"
                                    else "Applying to $selectedBookCount selected books",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                            }
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close Collections",
                                onClick = onDismiss,
                                size = 36.dp,
                                tint = glassColors.textPrimary
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            // 1. Add to existing Collection (multi-select)
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(nestedGroupBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Add to existing Collection",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    if (allCollections.isEmpty()) {
                                        Text(
                                            text = "No collections yet. Create one below.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glassColors.textSecondary
                                        )
                                    } else {
                                        allCollections.forEachIndexed { index, collection ->
                                            val isChecked = collection.id in checkedCollectionIds
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        checkedCollectionIds = if (isChecked) {
                                                            checkedCollectionIds - collection.id
                                                        } else {
                                                            checkedCollectionIds + collection.id
                                                        }
                                                    }
                                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        checkedCollectionIds = if (checked) {
                                                            checkedCollectionIds + collection.id
                                                        } else {
                                                            checkedCollectionIds - collection.id
                                                        }
                                                    },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = glassColors.primaryAccent
                                                    )
                                                )
                                                Text(
                                                    text = collection.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = glassColors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (collection.id in memberCollectionIds) {
                                                    Text(
                                                        text = "Added",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = glassColors.secondaryTint
                                                    )
                                                }
                                            }
                                            if (index < allCollections.lastIndex) {
                                                HorizontalDivider(
                                                    color = glassColors.textSecondary.copy(alpha = 0.10f)
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                onAddToCollections(checkedCollectionIds)
                                                onDismiss()
                                            },
                                            enabled = checkedCollectionIds.isNotEmpty(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = glassColors.primaryAccent
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Add to Selected (${checkedCollectionIds.size})")
                                        }
                                    }
                                }
                            }

                            // 2. Create new Collection
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(nestedGroupBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Create new Collection",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newCollectionName,
                                            onValueChange = { newCollectionName = it },
                                            singleLine = true,
                                            placeholder = {
                                                Text("Collection name", color = glassColors.textSecondary)
                                            },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = glassColors.textPrimary,
                                                unfocusedTextColor = glassColors.textPrimary,
                                                focusedBorderColor = glassColors.primaryAccent,
                                                unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val trimmed = newCollectionName.trim()
                                                if (trimmed.isNotEmpty()) {
                                                    onCreateAndAddCollection(trimmed)
                                                    onDismiss()
                                                }
                                            },
                                            enabled = newCollectionName.isNotBlank(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = glassColors.primaryAccent
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Create")
                                        }
                                    }
                                }
                            }

                            // 3. Remove from Collection (only shown for collections this book already belongs to)
                            if (memberCollections.isNotEmpty()) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(nestedGroupBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Remove from Collection",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = glassColors.textPrimary
                                        )
                                        memberCollections.forEachIndexed { index, collection ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = collection.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = glassColors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                                        .clickable { onRemoveFromCollection(collection.id) }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Remove from ${collection.name}",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Remove",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                            if (index < memberCollections.lastIndex) {
                                                HorizontalDivider(
                                                    color = glassColors.textSecondary.copy(alpha = 0.10f)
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
        }
    }
}
