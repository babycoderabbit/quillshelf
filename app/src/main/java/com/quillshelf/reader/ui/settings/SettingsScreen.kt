package com.quillshelf.reader.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.ThemeMode
import com.quillshelf.reader.ui.components.ComingSoonBadge
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSegmentedControl
import com.quillshelf.reader.ui.components.UpdateAvailableDialog
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        viewModel.onFolderPicked(uri)
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (viewModel.isAllFilesAccessGranted()) {
            viewModel.enableFullDeviceScan()
        }
    }

    fun onScanEntirePhoneClick() {
        if (viewModel.isAllFilesAccessGranted()) {
            viewModel.enableFullDeviceScan()
        } else {
            allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
        }
    }

    LiquidGlassBackdrop(
        modifier = Modifier.statusBarsPadding()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isExpanded) 1040.dp else 760.dp),
            contentPadding = PaddingValues(
                start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                top = 16.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
            }

            if (isExpanded) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            TextSettingsPanel(uiState, viewModel)
                            ReadingFeaturesPanel()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AppearanceSettingsPanel(uiState, viewModel)
                            StorageSettingsPanel(
                                uiState = uiState,
                                onScanEntirePhone = ::onScanEntirePhoneClick,
                                onChangeFolder = { folderPickerLauncher.launch(null) },
                                onRescan = viewModel::onRescanRequested
                            )
                            AppUpdatesPanel(
                                uiState = uiState,
                                onCheckForUpdates = viewModel::checkForUpdates
                            )
                        }
                    }
                }
            } else {
                item { TextSettingsPanel(uiState, viewModel) }
                item { AppearanceSettingsPanel(uiState, viewModel) }
                item { ReadingFeaturesPanel() }
                item {
                    StorageSettingsPanel(
                        uiState = uiState,
                        onScanEntirePhone = ::onScanEntirePhoneClick,
                        onChangeFolder = { folderPickerLauncher.launch(null) },
                        onRescan = viewModel::onRescanRequested
                    )
                }
                item {
                    AppUpdatesPanel(
                        uiState = uiState,
                        onCheckForUpdates = viewModel::checkForUpdates
                    )
                }
            }
        }
    }

    uiState.availableUpdate?.let { updateInfo ->
        UpdateAvailableDialog(
            updateInfo = updateInfo,
            isDownloading = uiState.isDownloadingUpdate,
            downloadProgress = uiState.updateDownloadProgress,
            error = uiState.updateError,
            onDownloadAndInstall = viewModel::downloadAndInstallUpdate,
            onDismiss = viewModel::dismissUpdateDialog
        )
    }
    }
}

@Composable
private fun TextSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Text",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Font Size",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "${uiState.settings.fontSizeSp.toInt()} sp",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.primaryAccent
                    )
                }
                Slider(
                    value = uiState.settings.fontSizeSp,
                    onValueChange = viewModel::setFontSize,
                    valueRange = 12f..28f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reflow Text",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Adapt PDF & DOCX paragraphs to screen width",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Switch(
                    checked = uiState.settings.reflowEnabled,
                    onCheckedChange = viewModel::setReflowEnabled
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Font Family",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = ReaderFontFamily.entries,
                    selectedOption = uiState.settings.fontFamily,
                    labelProvider = { family ->
                        when (family) {
                            ReaderFontFamily.SERIF -> "Serif"
                            ReaderFontFamily.SANS_SERIF -> "Sans"
                            ReaderFontFamily.MONOSPACE -> "Mono"
                        }
                    },
                    onOptionSelected = viewModel::setFontFamily
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = ThemeMode.entries,
                    selectedOption = uiState.settings.themeMode,
                    labelProvider = { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                    },
                    onOptionSelected = viewModel::setThemeMode
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dark Mode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                Switch(
                    checked = glassColors.isDark,
                    onCheckedChange = { enabled ->
                        viewModel.setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val swatchColor = Color(
                            if (glassColors.isDark) preset.darkHex else preset.lightHex
                        )
                        val isSelected = uiState.settings.accentPreset == preset
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, glassColors.textPrimary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { viewModel.setAccentPreset(preset) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingFeaturesPanel() {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Reading",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Text-to-Speech (TTS)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Listen to books offline with voice controls",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ComingSoonBadge(text = "Coming in v2")
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OCR for Scanned PDFs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Extract reflowable text from image-only PDFs",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ComingSoonBadge(text = "Coming in v2")
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageSettingsPanel(
    uiState: SettingsUiState,
    onScanEntirePhone: () -> Unit,
    onChangeFolder: () -> Unit,
    onRescan: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val isFullDevice = uiState.libraryRootUri == SafLibraryManager.FULL_DEVICE_SCAN_URI
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Storage",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onScanEntirePhone)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFullDevice) "Entire Phone Storage" else "Library Folder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Permission: ${if (uiState.hasValidPermission) "Granted (${uiState.indexedBookCount} books)" else "Missing or revoked"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.hasValidPermission) glassColors.secondaryTint else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = if (isFullDevice) {
                            "Scanning all phone directories"
                        } else {
                            uiState.libraryRootUri ?: "No library folder selected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = glassColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Select folder",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onScanEntirePhone,
                    colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                ) {
                    Text(if (isFullDevice) "Full Phone Active" else "Scan Entire Phone")
                }
                OutlinedButton(onClick = onChangeFolder) {
                    Text("Pick Subfolder")
                }
            }

            OutlinedButton(
                onClick = onRescan,
                enabled = uiState.hasValidPermission && uiState.scanStatus !is ScanStatus.Scanning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Rescan Now")
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cloud Backup",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Sync reading progress & annotations",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ComingSoonBadge(text = "Coming in v1.1")
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppUpdatesPanel(
    uiState: SettingsUiState,
    onCheckForUpdates: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "App Updates",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !uiState.isCheckingUpdates, onClick = onCheckForUpdates)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Check for Updates",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = uiState.updateStatusMessage ?: "Current version: v${uiState.appVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Check for updates",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
