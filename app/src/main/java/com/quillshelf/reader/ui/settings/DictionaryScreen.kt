package com.quillshelf.reader.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.domain.model.DictionaryEntry
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.reader.ExternalLookupHelper
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import kotlinx.coroutines.launch

@Composable
fun DictionaryScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var newWord by rememberSaveable { mutableStateOf("") }
    var newDefinition by rememberSaveable { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<DictionaryEntry?>(null) }

    val filteredWords = remember(uiState.dictionaryWords, searchQuery) {
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            uiState.dictionaryWords
        } else {
            uiState.dictionaryWords.filter { entry ->
                entry.word.contains(query, ignoreCase = true) ||
                    entry.definition?.contains(query, ignoreCase = true) == true
            }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val horizontalPad = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = glassColors.textPrimary,
        unfocusedTextColor = glassColors.textPrimary,
        cursorColor = glassColors.primaryAccent,
        focusedBorderColor = glassColors.primaryAccent,
        unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.30f)
    )

    LiquidGlassBackdrop {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = statusBarTop + 12.dp,
                    bottom = navBarBottom + 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = glassColors.textPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dictionary",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "${uiState.dictionaryWordCount} saved word(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = glassColors.textSecondary
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search saved words or definitions",
                                color = glassColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = glassColors.textSecondary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = glassColors.textSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    LiquidGlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Add a word",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary
                            )
                            OutlinedTextField(
                                value = newWord,
                                onValueChange = { newWord = it },
                                label = { Text("Word or phrase") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newDefinition,
                                onValueChange = { newDefinition = it },
                                label = { Text("Definition (optional)") },
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.addDictionaryWord(newWord, newDefinition)
                                        newWord = ""
                                        newDefinition = ""
                                    },
                                    enabled = newWord.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Add word",
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredWords.isEmpty()) {
                    item {
                        LiquidGlassPanel(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = glassColors.textSecondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        "No matching words"
                                    } else {
                                        "Your dictionary is empty"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        "Try a different search term or add a new word above."
                                    } else {
                                        "Words you look up while reading are saved here automatically."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(items = filteredWords, key = { it.id }) { entry ->
                        DictionaryWordCard(
                            entry = entry,
                            onEdit = { editingEntry = entry },
                            onLookup = {
                                ExternalLookupHelper.lookupInExternalDictionary(context, entry.word)
                            },
                            onDelete = {
                                val deletedWord = entry.word
                                val deletedDefinition = entry.definition
                                viewModel.deleteDictionaryWord(entry.id)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Deleted \"$deletedWord\"",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.addDictionaryWord(deletedWord, deletedDefinition)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
            )
        }

        editingEntry?.let { entry ->
            EditDictionaryWordDialog(
                entry = entry,
                onSave = { updatedWord, updatedDefinition ->
                    viewModel.updateDictionaryWord(entry.id, updatedWord, updatedDefinition)
                    editingEntry = null
                },
                onDismiss = { editingEntry = null }
            )
        }
    }
}

@Composable
private fun EditDictionaryWordDialog(
    entry: DictionaryEntry,
    onSave: (word: String, definition: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var word by remember(entry.id) { mutableStateOf(entry.word) }
    var definition by remember(entry.id) { mutableStateOf(entry.definition.orEmpty()) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = glassColors.textPrimary,
        unfocusedTextColor = glassColors.textPrimary,
        cursorColor = glassColors.primaryAccent,
        focusedBorderColor = glassColors.primaryAccent,
        unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.30f)
    )

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            tintAlpha = 0.75f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Edit word",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    label = { Text("Word or phrase") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = definition,
                    onValueChange = { definition = it },
                    label = { Text("Definition (optional)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSave(word, definition) },
                        enabled = word.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun DictionaryWordCard(
    entry: DictionaryEntry,
    onEdit: () -> Unit,
    onLookup: () -> Unit,
    onDelete: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = entry.word,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
                if (!entry.definition.isNullOrBlank()) {
                    Text(
                        text = entry.definition,
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                } else {
                    Text(
                        text = "No definition saved yet",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${entry.word}",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onLookup) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Look up ${entry.word}",
                    tint = glassColors.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${entry.word}",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
