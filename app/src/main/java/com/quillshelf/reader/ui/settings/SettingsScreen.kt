package com.quillshelf.reader.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.BackupFrequency
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.ThemeMode
import com.quillshelf.reader.ui.components.ComingSoonBadge
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.LiquidGlassSegmentedControl
import com.quillshelf.reader.ui.components.UpdateAvailableDialog
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.reader.getSystemScreenTimeoutMinutes
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

private const val GOOGLE_TRANSLATE_BASE_URL = "https://translate.google.com/?sl=auto&tl=en&text="
private const val DEEPL_BASE_URL = "https://www.deepl.com/translator#auto/en/"

private enum class TranslatorProvider(val label: String, val baseUrl: String?) {
    GOOGLE("Google", GOOGLE_TRANSLATE_BASE_URL),
    DEEPL("DeepL", DEEPL_BASE_URL),
    CUSTOM("Custom", null)
}

private enum class ScanScopeOption(val label: String) {
    FULL_DEVICE("Full Device"),
    PICKED_FOLDER("Picked Folder")
}

private val INTERFACE_LANGUAGES = listOf(
    "system" to "System",
    "en" to "English",
    "ar" to "العربية",
    "el" to "Ελληνικά",
    "la" to "Latina",
    "de" to "Deutsch",
    "fr" to "Français",
    "es" to "Español"
)

private val SCREEN_ON_EXTRA_OPTIONS = listOf(0, 5, 10, 15, 30)

@Composable
fun SettingsScreen(
    fromReader: Boolean = false,
    onBack: () -> Unit = {},
    onOpenDictionary: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    var resumeTick by remember { mutableStateOf(0) }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var showExclusionsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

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

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        viewModel.createBackupToUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.importBackupFromUri(uri)
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.setBackupFolderUri(uri)
        }
    }

    fun onScanEntirePhoneClick() {
        if (viewModel.isAllFilesAccessGranted()) {
            viewModel.enableFullDeviceScan()
        } else {
            allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var expandedSectionKey by rememberSaveable { mutableStateOf<String?>(null) }

    fun toggleSection(key: String) {
        expandedSectionKey = if (expandedSectionKey == key) null else key
    }

    val strings = LocalAppStrings.current

    LiquidGlassBackdrop {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = if (isExpanded) 1040.dp else 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                    end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
                    top = statusBarTop + 16.dp,
                    bottom = navBarBottom + 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (fromReader) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = strings.back,
                                    tint = glassColors.textPrimary
                                )
                            }
                        }
                        Text(
                            text = strings.settingsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = glassColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
                        )
                    }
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
                                AppearanceSettingsPanel(uiState, viewModel)
                                ReadingFeaturesPanel(uiState, viewModel)
                                FlippingAndIndicatorSettingsPanel(uiState, viewModel)
                                FullScreenSettingsPanel(uiState, viewModel)
                                MultiDocumentSettingsPanel(uiState, viewModel)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                FileScanSettingsPanel(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    resumeTick = resumeTick,
                                    onScanEntirePhone = ::onScanEntirePhoneClick,
                                    onAllowAllFilesAccess = {
                                        allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
                                    },
                                    onChangeFolder = { folderPickerLauncher.launch(null) },
                                    onRescan = viewModel::onRescanRequested,
                                    onOpenExclusions = { showExclusionsDialog = true }
                                )
                                BackupRestoreSettingsPanel(
                                    uiState = uiState,
                                    onToggleAutoBackup = viewModel::setAutoBackupEnabled,
                                    onPickBackupFolder = { backupFolderLauncher.launch(null) },
                                    onClearBackupFolder = { viewModel.setBackupFolderUri(null) },
                                    onSelectBackupFrequency = viewModel::setBackupFrequency,
                                    onCreateBackup = { createBackupLauncher.launch("quillshelf_backup.json") },
                                    onImportBackup = {
                                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                    }
                                )
                                TranslatorDictionarySettingsPanel(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenDictionary = onOpenDictionary
                                )
                                ScreenOnTimerSettingsPanel(uiState, viewModel)
                                OtherSettingsPanel(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenAbout = { showAboutDialog = true }
                                )
                                AppUpdatesPanel(
                                    uiState = uiState,
                                    onCheckForUpdates = viewModel::checkForUpdates
                                )
                            }
                        }
                    }
                } else {
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionText,
                            summary = "${uiState.settings.fontSizeSp.toInt()} sp • ${uiState.settings.fontFamily.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            expanded = expandedSectionKey == "text",
                            onToggle = { toggleSection("text") }
                        ) {
                            TextSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionAppearance,
                            summary = "${uiState.settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} • ${uiState.settings.accentPreset.label}",
                            expanded = expandedSectionKey == "appearance",
                            onToggle = { toggleSection("appearance") }
                        ) {
                            AppearanceSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionFileScan,
                            summary = "${uiState.indexedBookCount} books indexed",
                            expanded = expandedSectionKey == "scan",
                            onToggle = { toggleSection("scan") }
                        ) {
                            FileScanSettingsPanel(
                                uiState = uiState,
                                viewModel = viewModel,
                                resumeTick = resumeTick,
                                onScanEntirePhone = ::onScanEntirePhoneClick,
                                onAllowAllFilesAccess = {
                                    allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
                                },
                                onChangeFolder = { folderPickerLauncher.launch(null) },
                                onRescan = viewModel::onRescanRequested,
                                onOpenExclusions = { showExclusionsDialog = true }
                            )
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionBackupRestore,
                            summary = if (uiState.settings.autoBackupEnabled) {
                                "Auto-backup • ${uiState.settings.backupFrequency.label}"
                            } else {
                                "Manual backup"
                            },
                            expanded = expandedSectionKey == "backup",
                            onToggle = { toggleSection("backup") }
                        ) {
                            BackupRestoreSettingsPanel(
                                uiState = uiState,
                                onToggleAutoBackup = viewModel::setAutoBackupEnabled,
                                onPickBackupFolder = { backupFolderLauncher.launch(null) },
                                onClearBackupFolder = { viewModel.setBackupFolderUri(null) },
                                onSelectBackupFrequency = viewModel::setBackupFrequency,
                                onCreateBackup = { createBackupLauncher.launch("quillshelf_backup.json") },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            )
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionReading,
                            summary = if (uiState.settings.readBookOnStart) "Reopen last book on start" else "Open library on start",
                            expanded = expandedSectionKey == "reading",
                            onToggle = { toggleSection("reading") }
                        ) {
                            ReadingFeaturesPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionFlipping,
                            summary = "${if (uiState.settings.defaultVerticalFlip) "Vertical" else "Horizontal"} • ${uiState.settings.defaultProgressIndicatorMode.label}",
                            expanded = expandedSectionKey == "flipping",
                            onToggle = { toggleSection("flipping") }
                        ) {
                            FlippingAndIndicatorSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionLookup,
                            summary = "${uiState.dictionaryWordCount} saved words",
                            expanded = expandedSectionKey == "lookup",
                            onToggle = { toggleSection("lookup") }
                        ) {
                            TranslatorDictionarySettingsPanel(
                                uiState = uiState,
                                viewModel = viewModel,
                                onOpenDictionary = onOpenDictionary
                            )
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionFullScreen,
                            summary = if (uiState.settings.fullScreenReading) "System bars hidden while reading" else "Standard system bars",
                            expanded = expandedSectionKey == "fullscreen",
                            onToggle = { toggleSection("fullscreen") }
                        ) {
                            FullScreenSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionMultiDocument,
                            summary = if (uiState.settings.multiDocumentMode) "In-app switcher enabled" else "Off",
                            expanded = expandedSectionKey == "multidoc",
                            onToggle = { toggleSection("multidoc") }
                        ) {
                            MultiDocumentSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionScreenOn,
                            summary = "+${uiState.settings.screenOnExtraMinutes} min while reading",
                            expanded = expandedSectionKey == "screenon",
                            onToggle = { toggleSection("screenon") }
                        ) {
                            ScreenOnTimerSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionOther,
                            summary = "Language, stats, about",
                            expanded = expandedSectionKey == "other",
                            onToggle = { toggleSection("other") }
                        ) {
                            OtherSettingsPanel(
                                uiState = uiState,
                                viewModel = viewModel,
                                onOpenAbout = { showAboutDialog = true }
                            )
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.appUpdates,
                            summary = "v${uiState.appVersion}",
                            expanded = expandedSectionKey == "updates",
                            onToggle = { toggleSection("updates") }
                        ) {
                            AppUpdatesPanel(
                                uiState = uiState,
                                onCheckForUpdates = viewModel::checkForUpdates
                            )
                        }
                    }
                }
            }
        }

        if (showExclusionsDialog) {
            ScanExclusionsDialog(
                exclusions = uiState.settings.scanExclusions,
                onAddExclusion = viewModel::addScanExclusion,
                onRemoveExclusion = viewModel::removeScanExclusion,
                onDismiss = { showExclusionsDialog = false }
            )
        }

        if (showAboutDialog) {
            AboutAppLicensesDialog(
                appVersion = uiState.appVersion,
                onDismiss = { showAboutDialog = false }
            )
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
private fun CollapsibleSettingsSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onToggle),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (!expanded) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = glassColors.primaryAccent
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = glassColors.textPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null
        )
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
                text = LocalAppStrings.current.sectionText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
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

            SettingsSwitchRow(
                title = "Reflow PDF Text",
                subtitle = "Adapt PDF paragraphs to screen width (off = original pages; DOCX defaults to original layout)",
                checked = uiState.settings.reflowEnabled,
                onCheckedChange = viewModel::setReflowEnabled
            )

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
                text = LocalAppStrings.current.sectionAppearance,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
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

            @OptIn(ExperimentalLayoutApi::class)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val swatchColor = Color(
                            if (glassColors.isDark) preset.darkHex else preset.lightHex
                        )
                        val isSelected = uiState.settings.accentPreset == preset
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = preset.label
                                    role = Role.RadioButton
                                    selected = isSelected
                                }
                                .clickable { viewModel.setAccentPreset(preset) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, glassColors.textPrimary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (glassColors.isDark) Color(0xFF111317) else Color.White,
                                        modifier = Modifier.size(18.dp)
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

// Section 1: File Scan
@Composable
private fun FileScanSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    resumeTick: Int,
    onScanEntirePhone: () -> Unit,
    onAllowAllFilesAccess: () -> Unit,
    onChangeFolder: () -> Unit,
    onRescan: () -> Unit,
    onOpenExclusions: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val isFullDevice = uiState.libraryRootUri == null ||
        uiState.libraryRootUri == SafLibraryManager.FULL_DEVICE_SCAN_URI
    val selectedScope = if (isFullDevice) ScanScopeOption.FULL_DEVICE else ScanScopeOption.PICKED_FOLDER
    var showScopeSwitchConfirm by remember { mutableStateOf(false) }

    val folderDisplayLabel = remember(uiState.libraryRootUri, isFullDevice, context) {
        val raw = uiState.libraryRootUri
        when {
            isFullDevice -> "Scanning all document folders on device"
            raw.isNullOrBlank() -> "No library folder selected"
            else -> runCatching {
                val uri = Uri.parse(raw)
                DocumentFile.fromTreeUri(context, uri)?.name
                    ?: Uri.decode(uri.lastPathSegment ?: raw).substringAfterLast(':').substringAfterLast('/')
            }.getOrDefault("Selected folder")
        }
    }

    val lastScannedLabel = remember(uiState.lastScanTimestamp, resumeTick) {
        val ts = uiState.lastScanTimestamp ?: return@remember null
        val diffMinutes = ((System.currentTimeMillis() - ts) / 60_000L).coerceAtLeast(0L)
        when {
            diffMinutes < 1L -> "Just now"
            diffMinutes < 60L -> "${diffMinutes}m ago"
            diffMinutes < 24L * 60L -> "${diffMinutes / 60L}h ago"
            else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
        }
    }

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = LocalAppStrings.current.sectionFileScan,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            SettingsSwitchRow(
                title = "Allow auto-start scan",
                subtitle = "Automatically scan on app launch and every 6 hours in the background",
                checked = uiState.settings.autoStartScan,
                onCheckedChange = viewModel::setAutoStartScan
            )

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Scan Scope",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = ScanScopeOption.entries,
                    selectedOption = selectedScope,
                    labelProvider = { it.label },
                    onOptionSelected = { option ->
                        when (option) {
                            ScanScopeOption.FULL_DEVICE -> onScanEntirePhone()
                            ScanScopeOption.PICKED_FOLDER -> {
                                if (isFullDevice && uiState.indexedBookCount > 0) {
                                    showScopeSwitchConfirm = true
                                } else {
                                    onChangeFolder()
                                }
                            }
                        }
                    }
                )
                Text(
                    text = "Permission: ${if (uiState.hasValidPermission) "Granted (${uiState.indexedBookCount} books)" else "Missing or revoked"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.hasValidPermission) glassColors.secondaryTint else MaterialTheme.colorScheme.error
                )
                Text(
                    text = folderDisplayLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!uiState.hasValidPermission) {
                    OutlinedButton(
                        onClick = onAllowAllFilesAccess,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow All Files Access")
                    }
                }
            }

            if (uiState.scanStatus is ScanStatus.Scanning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = glassColors.primaryAccent,
                    trackColor = glassColors.primaryAccent.copy(alpha = 0.16f)
                )
            }

            Button(
                onClick = onRescan,
                enabled = uiState.hasValidPermission && uiState.scanStatus !is ScanStatus.Scanning,
                colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (uiState.scanStatus is ScanStatus.Scanning) "Scanning..." else "Scan Now"
                )
            }

            val scanStatusText = when (val status = uiState.scanStatus) {
                ScanStatus.Idle -> "Scan status: Idle"
                ScanStatus.Scanning -> "Scan status: Scanning library..."
                is ScanStatus.Success ->
                    "Last scan: ${status.totalCount} books (+${status.addedCount} added, ${status.updatedCount} updated, -${status.removedCount} removed)"
                is ScanStatus.Error -> "Scan error: ${status.message}"
            }
            Text(
                text = scanStatusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (uiState.scanStatus is ScanStatus.Error) {
                    MaterialTheme.colorScheme.error
                } else {
                    glassColors.textSecondary
                }
            )
            if (lastScannedLabel != null) {
                Text(
                    text = "Last scanned: $lastScannedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }

            if (showScopeSwitchConfirm) {
                AlertDialog(
                    onDismissRequest = { showScopeSwitchConfirm = false },
                    title = { Text("Switch to one folder?") },
                    text = {
                        Text(
                            "Books outside the folder you pick will be hidden from your Library list on the next scan. Your files on disk stay safe."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showScopeSwitchConfirm = false
                                onChangeFolder()
                            }
                        ) {
                            Text("Choose Folder")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showScopeSwitchConfirm = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenExclusions)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scan Exclusions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = if (uiState.settings.scanExclusions.isEmpty()) {
                            "No excluded folders or patterns"
                        } else {
                            "${uiState.settings.scanExclusions.size} excluded pattern(s)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Manage scan exclusions",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            SettingsSwitchRow(
                title = "Scan Hidden Files",
                subtitle = "Include dotfiles and hidden directories",
                checked = uiState.settings.scanHiddenFiles,
                onCheckedChange = viewModel::setScanHiddenFiles
            )
        }
    }
}

// Section 2: Backup & Restore
@Composable
private fun BackupRestoreSettingsPanel(
    uiState: SettingsUiState,
    onToggleAutoBackup: (Boolean) -> Unit,
    onPickBackupFolder: () -> Unit,
    onClearBackupFolder: () -> Unit,
    onSelectBackupFrequency: (BackupFrequency) -> Unit,
    onCreateBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val backupFolderLabel = remember(uiState.settings.backupFolderUri, context) {
        val raw = uiState.settings.backupFolderUri
        if (raw.isNullOrBlank()) {
            "App private storage"
        } else {
            runCatching {
                val uri = Uri.parse(raw)
                DocumentFile.fromTreeUri(context, uri)?.name
                    ?: uri.lastPathSegment?.substringAfterLast(':')
                    ?: "Selected folder"
            }.getOrDefault("Selected folder")
        }
    }

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = LocalAppStrings.current.sectionBackupRestore,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            SettingsSwitchRow(
                title = "Auto-Backup",
                subtitle = "Backs up reading progress, notes, bookmarks, Collections & dictionary only",
                checked = uiState.settings.autoBackupEnabled,
                onCheckedChange = onToggleAutoBackup
            )

            if (uiState.settings.autoBackupEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Auto-Backup Frequency",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    LiquidGlassSegmentedControl(
                        options = BackupFrequency.entries,
                        selectedOption = uiState.settings.backupFrequency,
                        labelProvider = { it.label },
                        onOptionSelected = onSelectBackupFrequency
                    )
                }
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPickBackupFolder)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Backup Folder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = backupFolderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!uiState.settings.backupFolderUri.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClearBackupFolder)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.primaryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Choose backup folder",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateBackup,
                    enabled = !uiState.isBackupInProgress,
                    colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Create a backup",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    enabled = !uiState.isBackupInProgress,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Import backup",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            uiState.backupStatusMessage?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.backupStatusIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        glassColors.secondaryTint
                    }
                )
            }
        }
    }
}

// Section 3: Reading
@Composable
private fun ReadingFeaturesPanel(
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
                text = LocalAppStrings.current.sectionReading,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            SettingsSwitchRow(
                title = "Read book on start",
                subtitle = "Automatically open your last read book when launching Quillshelf",
                checked = uiState.settings.readBookOnStart,
                onCheckedChange = viewModel::setReadBookOnStart
            )

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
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
                ComingSoonBadge(text = "Coming in v2")
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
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
                ComingSoonBadge(text = "Coming in v2")
            }
        }
    }
}

// Section 4: Flipping & Indicator of Pages
@Composable
private fun FlippingAndIndicatorSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val selectedFlipStyle = if (uiState.settings.defaultVerticalFlip) {
        PageFlipStyle.VERTICAL
    } else {
        PageFlipStyle.HORIZONTAL
    }

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    text = LocalAppStrings.current.sectionFlipping,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "App-wide defaults for new books",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }

            SettingsSwitchRow(
                title = "Flipping animation",
                checked = uiState.settings.defaultFlipAnimation,
                onCheckedChange = viewModel::setDefaultFlipAnimation
            )

            SettingsSwitchRow(
                title = "Volume buttons flip pages",
                checked = uiState.settings.defaultVolumeButtonsFlip,
                onCheckedChange = viewModel::setDefaultVolumeButtonsFlip
            )

            SettingsSwitchRow(
                title = "Tap edges to turn pages",
                subtitle = "Tap extreme left/right in horizontal mode",
                checked = uiState.settings.tapToTurnPages,
                onCheckedChange = viewModel::setTapToTurnPages
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Page Flipping",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = PageFlipStyle.entries,
                    selectedOption = selectedFlipStyle,
                    labelProvider = { it.label },
                    onOptionSelected = { style ->
                        viewModel.setDefaultVerticalFlip(style == PageFlipStyle.VERTICAL)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Indicator style",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = ProgressIndicatorMode.entries,
                    selectedOption = uiState.settings.defaultProgressIndicatorMode,
                    labelProvider = { it.label },
                    onOptionSelected = viewModel::setDefaultProgressIndicatorMode
                )
            }

            OutlinedButton(
                onClick = { viewModel.applyFlippingDefaultsToAllBooks() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Apply defaults to all existing books",
                    color = glassColors.primaryAccent,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// Section 5: Translator, Dictionary & Web Search
@Composable
private fun TranslatorDictionarySettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenDictionary: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val currentUrl = uiState.settings.translatorBaseUrl
    val activeProvider = when (currentUrl) {
        GOOGLE_TRANSLATE_BASE_URL -> TranslatorProvider.GOOGLE
        DEEPL_BASE_URL -> TranslatorProvider.DEEPL
        else -> TranslatorProvider.CUSTOM
    }
    var customSelected by remember(currentUrl) {
        mutableStateOf(activeProvider == TranslatorProvider.CUSTOM)
    }
    var customUrlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    val displayProvider = if (customSelected) TranslatorProvider.CUSTOM else activeProvider

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = LocalAppStrings.current.sectionLookup,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Translator Provider",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                LiquidGlassSegmentedControl(
                    options = TranslatorProvider.entries,
                    selectedOption = displayProvider,
                    labelProvider = { it.label },
                    onOptionSelected = { provider ->
                        if (provider.baseUrl != null) {
                            customSelected = false
                            viewModel.setTranslatorBaseUrl(provider.baseUrl)
                        } else {
                            customSelected = true
                        }
                    }
                )
                if (displayProvider == TranslatorProvider.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customUrlInput,
                            onValueChange = {
                                customUrlInput = it
                                viewModel.clearTranslatorUrlError()
                            },
                            placeholder = {
                                Text(
                                    text = "https://translate.example/?q=",
                                    color = glassColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = glassColors.textPrimary,
                                unfocusedTextColor = glassColors.textPrimary,
                                cursorColor = glassColors.primaryAccent,
                                focusedBorderColor = glassColors.primaryAccent,
                                unfocusedBorderColor = glassColors.textSecondary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.setTranslatorBaseUrl(customUrlInput) },
                            enabled = customUrlInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                        ) {
                            Text("Save")
                        }
                    }
                    uiState.translatorUrlError?.let { errorMsg ->
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            SettingsSwitchRow(
                title = "Use external dictionary app",
                subtitle = "Look up selected words in installed dictionary apps",
                checked = uiState.settings.useExternalDictionaryApp,
                onCheckedChange = viewModel::setUseExternalDictionaryApp
            )

            if (uiState.settings.useExternalDictionaryApp) {
                val context = LocalContext.current
                val discoveredApps = remember(context) {
                    runCatching {
                        val pm = context.packageManager
                        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
                            type = "text/plain"
                        }
                        pm.queryIntentActivities(processTextIntent, 0)
                            .mapNotNull { info ->
                                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                                if (pkg == context.packageName) return@mapNotNull null
                                info.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                            }
                            .distinct()
                            .take(5)
                    }.getOrDefault(emptyList())
                }
                Text(
                    text = if (discoveredApps.isNotEmpty()) {
                        "Available lookup apps: ${discoveredApps.joinToString(", ")}"
                    } else {
                        "No external text-lookup apps detected — built-in App Dictionary will be used as fallback"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary
                )
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenDictionary)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App Dictionary (${uiState.dictionaryWordCount} words)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "View, add, or remove saved vocabulary",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open App Dictionary",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Section 6: Full-Screen Mode
@Composable
private fun FullScreenSettingsPanel(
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
                text = LocalAppStrings.current.sectionFullScreen,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )
            SettingsSwitchRow(
                title = "Hide status & navigation bars while reading",
                checked = uiState.settings.fullScreenReading,
                onCheckedChange = viewModel::setFullScreenReading
            )
        }
    }
}

// Section 7: Multi-Document Mode
@Composable
private fun MultiDocumentSettingsPanel(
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
                text = LocalAppStrings.current.sectionMultiDocument,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )
            SettingsSwitchRow(
                title = "In-app multi-document switcher",
                subtitle = "Keep multiple open books in a quick-switch tab bar",
                checked = uiState.settings.multiDocumentMode,
                onCheckedChange = viewModel::setMultiDocumentMode
            )
        }
    }
}

// Section 8: Screen-On Timer
@Composable
private fun ScreenOnTimerSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val systemMinutes = remember(context) { getSystemScreenTimeoutMinutes(context) }
    val extraMinutes = uiState.settings.screenOnExtraMinutes
    val readoutText = if (extraMinutes == 0) {
        "Device default (${systemMinutes}m)"
    } else {
        "Device sleep (${systemMinutes}m) + ${extraMinutes}m = ${systemMinutes + extraMinutes}m while reading"
    }

    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = LocalAppStrings.current.sectionScreenOn,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Extra screen-on duration added on top of the device's system screen timeout while reading. Resets whenever you touch the page.",
                style = MaterialTheme.typography.labelSmall,
                color = glassColors.textSecondary
            )
            Text(
                text = readoutText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.primaryAccent
            )
            LiquidGlassSegmentedControl(
                options = SCREEN_ON_EXTRA_OPTIONS,
                selectedOption = extraMinutes,
                labelProvider = { "${it}m" },
                onOptionSelected = viewModel::setScreenOnExtraMinutes
            )
        }
    }
}

// Section 9: Other
@Composable
private fun OtherSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenAbout: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = LocalAppStrings.current.sectionOther,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = LocalAppStrings.current.interfaceLanguage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                INTERFACE_LANGUAGES.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (code, label) ->
                            val isSelected = uiState.settings.interfaceLanguage == code
                            val pillColor = if (isSelected) {
                                if (glassColors.isDark) Color.White.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.85f)
                            } else {
                                if (glassColors.isDark) Color.White.copy(alpha = 0.05f)
                                else Color.Black.copy(alpha = 0.04f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillColor)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                1.dp,
                                                glassColors.primaryAccent.copy(alpha = 0.65f),
                                                RoundedCornerShape(999.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { viewModel.setInterfaceLanguage(code) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) glassColors.primaryAccent else glassColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Usage Statistics",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary
                )
                Text(
                    text = "${uiState.readingStats.streakDays}d streak • ${uiState.readingStats.weeklyReadingMinutes}m this week • ${uiState.completedBooksCount} completed",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.primaryAccent,
                    fontWeight = FontWeight.Medium
                )
            }

            HorizontalDivider(color = glassColors.textSecondary.copy(alpha = 0.12f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenAbout)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = LocalAppStrings.current.aboutApp,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "Quillshelf v${uiState.appVersion} • Open-source licenses",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "About the app",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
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
                text = LocalAppStrings.current.appUpdates,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !uiState.isCheckingUpdates, onClick = onCheckForUpdates)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = LocalAppStrings.current.checkForUpdates,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = uiState.updateStatusMessage ?: "Current version: v${uiState.appVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.updateError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            glassColors.textSecondary
                        }
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Check for updates",
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
