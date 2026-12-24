package com.quillshelf.reader.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.window.Dialog
import com.quillshelf.reader.domain.model.DictionaryEntry
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalGlassColors

@Composable
fun ScanExclusionsDialog(
    exclusions: Set<String>,
    onAddExclusion: (String) -> Unit,
    onRemoveExclusion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var newPattern by remember { mutableStateOf("") }
    val sortedExclusions = remember(exclusions) { exclusions.sorted() }
    val presetFolders = remember { listOf("WhatsApp", "Telegram", "Screenshots", "Backups") }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.75f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Scan Exclusions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
                Text(
                    text = "Folder names or patterns skipped during library scans.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newPattern,
                        onValueChange = { newPattern = it },
                        placeholder = {
                            Text(
                                text = "e.g. WhatsApp, .thumbnails",
                                color = glassColors.textSecondary.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val trimmed = newPattern.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddExclusion(trimmed)
                                newPattern = ""
                            }
                        },
                        enabled = newPattern.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text("Add")
                    }
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetFolders.forEach { preset ->
                        val isExcluded = exclusions.any { it.equals(preset, ignoreCase = true) }
                        FilterChip(
                            selected = isExcluded,
                            onClick = {
                                if (isExcluded) {
                                    exclusions.filter { it.equals(preset, ignoreCase = true) }
                                        .forEach(onRemoveExclusion)
                                } else {
                                    onAddExclusion(preset)
                                }
                            },
                            label = {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                if (sortedExclusions.isEmpty()) {
                    Text(
                        text = "No exclusions configured.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sortedExclusions, key = { it }) { pattern ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (glassColors.isDark) Color.White.copy(alpha = 0.06f)
                                        else Color.Black.copy(alpha = 0.04f)
                                    )
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pattern,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onRemoveExclusion(pattern) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove $pattern",
                                        tint = glassColors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun DictionaryListDialog(
    words: List<DictionaryEntry>,
    onAddWord: (word: String, definition: String?) -> Unit,
    onDeleteWord: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var newWord by remember { mutableStateOf("") }
    var newDefinition by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.75f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "App Dictionary (${words.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newWord,
                        onValueChange = { newWord = it },
                        placeholder = {
                            Text(
                                text = "Word or phrase",
                                color = glassColors.textSecondary.copy(alpha = 0.7f)
                            )
                        },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newDefinition,
                            onValueChange = { newDefinition = it },
                            placeholder = {
                                Text(
                                    text = "Definition (optional)",
                                    color = glassColors.textSecondary.copy(alpha = 0.7f)
                                )
                            },
                            singleLine = true,
                            colors = glassTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = newWord.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddWord(trimmed, newDefinition.trim().takeIf { it.isNotEmpty() })
                                    newWord = ""
                                    newDefinition = ""
                                }
                            },
                            enabled = newWord.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                        ) {
                            Text("Add")
                        }
                    }
                }

                HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.14f))

                if (words.isEmpty()) {
                    Text(
                        text = "Your dictionary is empty. Add words above or save them while reading.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(words, key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (glassColors.isDark) Color.White.copy(alpha = 0.06f)
                                        else Color.Black.copy(alpha = 0.04f)
                                    )
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.word,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    if (!entry.definition.isNullOrBlank()) {
                                        Text(
                                            text = entry.definition,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glassColors.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteWord(entry.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${entry.word}",
                                        tint = glassColors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
fun AboutAppLicensesDialog(
    appVersion: String,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val scrollState = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.75f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Quillshelf",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
                Text(
                    text = "Version $appVersion",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.primaryAccent
                )
                Text(
                    text = "Offline-first Android e-reader with Liquid Glass design. Read reflowable PDF, EPUB, MOBI, Markdown, TXT, and DOCX books with per-book settings, Collections, highlights, and zero tracking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary
                )

                HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.14f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "App License",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                    LicenseRow("Quillshelf", "MIT License — Copyright (c) 2026 Quillshelf")

                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.10f))

                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "100% offline-first. Zero analytics, ads, or telemetry. All Files Access is used strictly to index your local books in place without copying them. Auto-backups store metadata only (progress, notes, bookmarks, Collections, and dictionary) in app-private storage. Network access is used only for optional GitHub update checks and user-initiated Translate or Web Search links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )

                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.10f))

                    Text(
                        text = "Terms of Use",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Provided \"AS IS\" under the MIT License without warranty. You are responsible for the files you open, share, or copy on your device. Moving a book to Trash retains it for 7 days before permanent removal; Delete Now removes it immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )

                    HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.10f))

                    Text(
                        text = "Open-Source Licenses",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                    LicenseRow("MuPDF (Artifex Software)", "GNU AGPLv3")
                    LicenseRow("Readium Kotlin Toolkit", "BSD 3-Clause License")
                    LicenseRow("Jetpack Compose & Material 3", "Apache License 2.0")
                    LicenseRow("AndroidX Room, DataStore, WorkManager & DocumentFile", "Apache License 2.0")
                    LicenseRow("Dagger / Hilt", "Apache License 2.0")
                    LicenseRow("Kotlin Coroutines", "Apache License 2.0")
                }

                Spacer(modifier = Modifier.size(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseRow(name: String, license: String) {
    val glassColors = LocalGlassColors.current
    Column {
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary
        )
        Text(
            text = license,
            style = MaterialTheme.typography.labelSmall,
            color = glassColors.textSecondary
        )
    }
}

@Composable
private fun glassTextFieldColors() = LocalGlassColors.current.let { glassColors ->
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = glassColors.textPrimary,
        unfocusedTextColor = glassColors.textPrimary,
        cursorColor = glassColors.primaryAccent,
        focusedBorderColor = glassColors.primaryAccent,
        unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f)
    )
}
