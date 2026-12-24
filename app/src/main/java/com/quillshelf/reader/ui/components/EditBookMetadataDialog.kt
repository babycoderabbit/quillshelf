package com.quillshelf.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Liquid Glass modal form to edit a book's Title override, Author, and Series.
 * Saved values take precedence over embedded file metadata via Book.displayTitle.
 */
@Composable
fun EditBookMetadataDialog(
    book: Book,
    onSave: (titleOverride: String?, author: String?, series: String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    var titleInput by remember(book.id) { mutableStateOf(book.titleOverride ?: book.title) }
    var authorInput by remember(book.id) { mutableStateOf(book.author.orEmpty()) }
    var seriesInput by remember(book.id) { mutableStateOf(book.series.orEmpty()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassPanel(
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                tintAlpha = 0.75f,
                blurRadius = 26.dp,
                shadowElevation = 20.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Text(
                    text = "Edit Book Details",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = glassColors.textPrimary,
                    unfocusedTextColor = glassColors.textPrimary,
                    focusedBorderColor = glassColors.primaryAccent,
                    unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f)
                )

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Title", color = glassColors.textSecondary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = authorInput,
                    onValueChange = { authorInput = it },
                    label = { Text("Author", color = glassColors.textSecondary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = seriesInput,
                    onValueChange = { seriesInput = it },
                    label = { Text("Series", color = glassColors.textSecondary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val trimmedTitle = titleInput.trim()
                            val titleOverride = if (trimmedTitle.isEmpty() || trimmedTitle == book.title) {
                                null
                            } else {
                                trimmedTitle
                            }
                            val author = authorInput.trim().takeIf { it.isNotEmpty() }
                            val series = seriesInput.trim().takeIf { it.isNotEmpty() }
                            onSave(titleOverride, author, series)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glassColors.primaryAccent
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
    }
}
