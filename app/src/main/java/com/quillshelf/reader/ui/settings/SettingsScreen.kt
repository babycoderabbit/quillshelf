package com.quillshelf.reader.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.UpdateAvailableDialog
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun SettingsScreen(
    fromReader: Boolean = false,
    onBack: () -> Unit = {},
    onOpenDictionary: () -> Unit = {},
    onOpenTtsVoices: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var resumeTick by remember { mutableStateOf(0) }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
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
                    bottom = navBarBottom + 112.dp + LocalExtraBottomBarPadding.current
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
                                ReadingFeaturesPanel(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenTtsVoices = onOpenTtsVoices
                                )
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
                            summary = if (uiState.settings.readBookOnStart) "Resume last book on launch" else "Open library on launch",
                            expanded = expandedSectionKey == "reading",
                            onToggle = { toggleSection("reading") }
                        ) {
                            ReadingFeaturesPanel(
                                uiState = uiState,
                                viewModel = viewModel,
                                onOpenTtsVoices = onOpenTtsVoices
                            )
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
                            summary = if (uiState.settings.multiDocumentMode) "Tab bar enabled" else "Off",
                            expanded = expandedSectionKey == "multidoc",
                            onToggle = { toggleSection("multidoc") }
                        ) {
                            MultiDocumentSettingsPanel(uiState, viewModel)
                        }
                    }
                    item {
                        CollapsibleSettingsSection(
                            title = strings.sectionScreenOn,
                            summary = "+${uiState.settings.screenOnExtraMinutes}m while reading",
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
