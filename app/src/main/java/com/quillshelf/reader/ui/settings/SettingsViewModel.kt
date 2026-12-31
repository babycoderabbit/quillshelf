package com.quillshelf.reader.ui.settings

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import com.quillshelf.reader.BuildConfig
import com.quillshelf.reader.data.backup.QuillshelfBackupManager
import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.DictionaryRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.data.update.ApkUpdateDownloader
import com.quillshelf.reader.data.update.AppUpdateInfo
import com.quillshelf.reader.data.update.GitHubUpdateChecker
import com.quillshelf.reader.data.update.UpdateCheckResult
import com.quillshelf.reader.data.worker.AutoBackupWorker
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.BackupFrequency
import com.quillshelf.reader.domain.model.DictionaryEntry
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val settings: ReaderSettings = ReaderSettings(),
    val libraryRootUri: String? = null,
    val hasValidPermission: Boolean = false,
    val indexedBookCount: Int = 0,
    val lastScanTimestamp: Long? = null,
    val scanStatus: ScanStatus = ScanStatus.Idle,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val isCheckingUpdates: Boolean = false,
    val updateStatusMessage: String? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateError: String? = null,
    val dictionaryWords: List<DictionaryEntry> = emptyList(),
    val dictionaryWordCount: Int = 0,
    val isBackupInProgress: Boolean = false,
    val backupStatusMessage: String? = null,
    val backupStatusIsError: Boolean = false,
    val translatorUrlError: String? = null,
    val readingStats: ReadingStats = ReadingStats(),
    val completedBooksCount: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val libraryRootRepository: LibraryRootRepository,
    private val updateChecker: GitHubUpdateChecker,
    private val updateDownloader: ApkUpdateDownloader,
    private val dictionaryRepository: DictionaryRepository,
    private val backupManager: QuillshelfBackupManager,
    bookRepository: BookRepository,
    private val bookReaderSettingsDao: BookReaderSettingsDao
) : ViewModel() {

    private val isCheckingUpdates = MutableStateFlow(false)
    private val updateStatusMessage = MutableStateFlow<String?>(null)
    private val availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    private val isDownloadingUpdate = MutableStateFlow(false)
    private val updateDownloadProgress = MutableStateFlow(0f)
    private val updateError = MutableStateFlow<String?>(null)
    private val isBackupInProgress = MutableStateFlow(false)
    private val backupStatusMessage = MutableStateFlow<String?>(null)
    private val backupStatusIsError = MutableStateFlow(false)
    private val translatorUrlError = MutableStateFlow<String?>(null)
    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val _uiEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val uiEvents: SharedFlow<String> = _uiEvents.asSharedFlow()

    private val effectivePermissionFlow = combine(
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        permissionRefreshTrigger
    ) { rootUri, hasPermission, _ ->
        hasPermission ||
            (rootUri == SafLibraryManager.FULL_DEVICE_SCAN_URI &&
                libraryRootRepository.isAllFilesAccessGranted()) ||
            (rootUri == null && libraryRootRepository.isAllFilesAccessGranted())
    }

    private val baseFlow = combine(
        readerPreferencesDataStore.settings,
        libraryRootRepository.libraryRootUri,
        effectivePermissionFlow,
        bookRepository.observeBookCount(),
        libraryRootRepository.scanStatus
    ) { settings, rootUri, hasPermission, bookCount, scanStatus ->
        BaseSnapshot(settings, rootUri, hasPermission, bookCount, scanStatus)
    }

    private val baseWithScanTsFlow = combine(
        baseFlow,
        libraryRootRepository.lastScanTimestamp
    ) { base, lastScanTs ->
        base to lastScanTs
    }

    private val updateFlow = combine(
        isCheckingUpdates,
        updateStatusMessage,
        availableUpdate,
        isDownloadingUpdate,
        updateDownloadProgress
    ) { checking, message, update, downloading, progress ->
        UpdateSnapshot(checking, message, update, downloading, progress)
    }

    private val dictionaryAndStatsFlow = combine(
        dictionaryRepository.observeAllWords(),
        dictionaryRepository.observeWordCount(),
        readerPreferencesDataStore.readingStats,
        bookRepository.observeAllBooks().map { books -> books.count { it.haveRead } }
    ) { words, wordCount, stats, completedCount ->
        DictionaryAndStatsSnapshot(words, wordCount, stats, completedCount)
    }

    private val backupAndErrorFlow = combine(
        isBackupInProgress,
        backupStatusMessage,
        backupStatusIsError,
        updateError,
        translatorUrlError
    ) { backupBusy, backupMsg, backupIsErr, err, urlErr ->
        BackupAndErrorSnapshot(backupBusy, backupMsg, backupIsErr, err, urlErr)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        baseWithScanTsFlow,
        updateFlow,
        dictionaryAndStatsFlow,
        backupAndErrorFlow
    ) { (base, lastScanTs), upd, dictStats, backupErr ->
        SettingsUiState(
            settings = base.settings,
            libraryRootUri = base.rootUri,
            hasValidPermission = base.hasPermission,
            indexedBookCount = base.bookCount,
            lastScanTimestamp = lastScanTs,
            scanStatus = base.scanStatus,
            appVersion = BuildConfig.VERSION_NAME,
            isCheckingUpdates = upd.checking,
            updateStatusMessage = upd.message,
            availableUpdate = upd.update,
            isDownloadingUpdate = upd.downloading,
            updateDownloadProgress = upd.progress,
            updateError = backupErr.updateError,
            dictionaryWords = dictStats.words,
            dictionaryWordCount = dictStats.wordCount,
            isBackupInProgress = backupErr.isBackupInProgress,
            backupStatusMessage = backupErr.backupStatusMessage,
            backupStatusIsError = backupErr.backupStatusIsError,
            translatorUrlError = backupErr.translatorUrlError,
            readingStats = dictStats.readingStats,
            completedBooksCount = dictStats.completedBooksCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch {
            readerPreferencesDataStore.setFontSize(sizeSp)
        }
    }

    fun setReflowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setReflowEnabled(enabled)
        }
    }

    fun setFontFamily(family: ReaderFontFamily) {
        viewModelScope.launch {
            readerPreferencesDataStore.setFontFamily(family)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            readerPreferencesDataStore.setThemeMode(mode)
        }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch {
            readerPreferencesDataStore.setAccentPreset(preset)
        }
    }

    // Section 1: File Scan
    fun setAutoStartScan(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setAutoStartScan(enabled)
            libraryRootRepository.startObservingFolderChanges()
        }
    }

    fun setScanHiddenFiles(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setScanHiddenFiles(enabled)
            if (uiState.value.hasValidPermission) {
                libraryRootRepository.triggerManualScan()
            }
        }
    }

    fun addScanExclusion(pattern: String) {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val current = readerPreferencesDataStore.settings.first()
            val updated = current.scanExclusions + trimmed
            readerPreferencesDataStore.setScanExclusions(updated)
            if (uiState.value.hasValidPermission) {
                libraryRootRepository.triggerManualScan()
            }
        }
    }

    fun removeScanExclusion(pattern: String) {
        viewModelScope.launch {
            val current = readerPreferencesDataStore.settings.first()
            val updated = current.scanExclusions - pattern
            readerPreferencesDataStore.setScanExclusions(updated)
            if (uiState.value.hasValidPermission) {
                libraryRootRepository.triggerManualScan()
            }
        }
    }

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            backupBeforeScopeSwitchIfNeeded()
            libraryRootRepository.setLibraryRoot(uri)
        }
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
    }

    fun isAllFilesAccessGranted(): Boolean = libraryRootRepository.isAllFilesAccessGranted()

    fun refreshPermissionState() {
        permissionRefreshTrigger.value++
    }

    fun enableFullDeviceScan() {
        viewModelScope.launch {
            backupBeforeScopeSwitchIfNeeded()
            libraryRootRepository.enableFullDeviceScan()
        }
    }

    private suspend fun backupBeforeScopeSwitchIfNeeded() {
        val autoBackupEnabled = runCatching {
            readerPreferencesDataStore.settings.first().autoBackupEnabled
        }.getOrDefault(false)
        if (!autoBackupEnabled) return
        val hasData = runCatching { backupManager.hasRestorableData() }.getOrDefault(false)
        if (hasData) {
            runCatching { backupManager.createAutoBackup(skipIfEmpty = true) }
        }
    }

    // Section 2: Backup & Restore
    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val currentFrequency = readerPreferencesDataStore.settings.first().backupFrequency
            readerPreferencesDataStore.setAutoBackupEnabled(enabled)
            if (enabled) {
                AutoBackupWorker.schedule(
                    context = context,
                    frequency = currentFrequency,
                    policy = ExistingPeriodicWorkPolicy.UPDATE
                )
            } else {
                AutoBackupWorker.cancel(context)
            }
        }
    }

    fun setBackupFolderUri(uri: Uri?) {
        viewModelScope.launch {
            val previousUriRaw = readerPreferencesDataStore.settings.first().backupFolderUri
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            if (uri != null) {
                val taken = runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                }
                if (taken.isFailure) {
                    backupStatusIsError.value = true
                    backupStatusMessage.value =
                        "Could not persist backup folder permission: ${taken.exceptionOrNull()?.message ?: "Permission denied"}"
                    return@launch
                }
                if (!previousUriRaw.isNullOrBlank() && previousUriRaw != uri.toString()) {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(previousUriRaw),
                            flags
                        )
                    }
                }
                readerPreferencesDataStore.setBackupFolderUri(uri.toString())
                backupStatusIsError.value = false
                backupStatusMessage.value = "Backup folder updated"
            } else {
                if (!previousUriRaw.isNullOrBlank()) {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(previousUriRaw),
                            flags
                        )
                    }
                }
                readerPreferencesDataStore.setBackupFolderUri(null)
                backupStatusIsError.value = false
                backupStatusMessage.value = "Using app private storage for backups"
            }
        }
    }

    fun setBackupFrequency(frequency: BackupFrequency) {
        viewModelScope.launch {
            val autoBackupEnabled = readerPreferencesDataStore.settings.first().autoBackupEnabled
            readerPreferencesDataStore.setBackupFrequency(frequency)
            if (autoBackupEnabled) {
                AutoBackupWorker.schedule(
                    context = context,
                    frequency = frequency,
                    policy = ExistingPeriodicWorkPolicy.UPDATE
                )
            }
        }
    }

    fun createBackupToUri(uri: Uri?) {
        if (uri == null || isBackupInProgress.value) return
        viewModelScope.launch {
            isBackupInProgress.value = true
            backupStatusIsError.value = false
            backupStatusMessage.value = "Creating backup..."
            val exported = runCatching {
                backupManager.exportBackupToUri(uri)
            }.getOrElse { throwable ->
                backupStatusIsError.value = true
                backupStatusMessage.value = "Backup failed: ${throwable.message ?: "Unknown error"}"
                isBackupInProgress.value = false
                return@launch
            }
            if (!exported) {
                backupStatusIsError.value = true
                backupStatusMessage.value = "Failed to export backup to selected file"
                isBackupInProgress.value = false
                return@launch
            }
            val autoBackupResult = runCatching { backupManager.createAutoBackup() }
            if (autoBackupResult.isFailure) {
                backupStatusIsError.value = true
                backupStatusMessage.value = autoBackupResult.exceptionOrNull()?.message
                    ?: "Backup exported, but auto-backup folder update failed"
            } else {
                backupStatusIsError.value = false
                backupStatusMessage.value = "Backup saved successfully"
            }
            isBackupInProgress.value = false
        }
    }

    fun importBackupFromUri(uri: Uri?) {
        if (uri == null || isBackupInProgress.value) return
        viewModelScope.launch {
            isBackupInProgress.value = true
            backupStatusIsError.value = false
            backupStatusMessage.value = "Importing backup..."
            runCatching {
                backupManager.importBackupFromUri(uri)
            }.onSuccess { restoredCount ->
                if (restoredCount < 0) {
                    backupStatusIsError.value = true
                    backupStatusMessage.value = "Invalid or unreadable backup file"
                } else {
                    backupStatusIsError.value = false
                    backupStatusMessage.value = "Restored $restoredCount item(s) from backup"
                }
            }.onFailure { throwable ->
                backupStatusIsError.value = true
                backupStatusMessage.value = "Import failed: ${throwable.message ?: "Unknown error"}"
            }
            isBackupInProgress.value = false
        }
    }

    // Section 3: Reading
    fun setReadBookOnStart(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setReadBookOnStart(enabled)
        }
    }

    fun setTtsVoiceId(voiceId: String) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsVoiceId(voiceId)
        }
    }

    fun setTtsSpeed(speed: Float) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsSpeed(speed)
        }
    }

    fun setTtsSleepTimerMinutes(minutes: Int) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsSleepTimerMinutes(minutes)
        }
    }

    fun setTtsAutoTurnPages(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsAutoTurnPages(enabled)
        }
    }

    fun setTtsHighlightSentence(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsHighlightSentence(enabled)
        }
    }

    // Section 4: Flipping & Indicator of Pages
    fun setDefaultFlipAnimation(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setDefaultFlipAnimation(enabled)
        }
    }

    fun setDefaultVolumeButtonsFlip(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setDefaultVolumeButtonsFlip(enabled)
        }
    }

    fun setDefaultVerticalFlip(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setDefaultVerticalFlip(enabled)
        }
    }

    fun setTapToTurnPages(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTapToTurnPages(enabled)
        }
    }

    fun setDefaultProgressIndicatorMode(mode: ProgressIndicatorMode) {
        viewModelScope.launch {
            readerPreferencesDataStore.setDefaultProgressIndicatorMode(mode)
        }
    }

    fun applyFlippingDefaultsToAllBooks() {
        viewModelScope.launch {
            val current = readerPreferencesDataStore.settings.first()
            val flipStyle = if (current.defaultVerticalFlip) {
                PageFlipStyle.VERTICAL.name
            } else {
                PageFlipStyle.HORIZONTAL.name
            }
            runCatching {
                bookReaderSettingsDao.applyFlippingDefaultsToAll(
                    pageFlipStyle = flipStyle,
                    volumeButtonsFlip = current.defaultVolumeButtonsFlip,
                    progressIndicatorMode = current.defaultProgressIndicatorMode.name
                )
            }.onSuccess {
                _uiEvents.tryEmit("Applied flipping & indicator defaults to all books")
            }.onFailure { throwable ->
                _uiEvents.tryEmit("Failed to apply defaults: ${throwable.message ?: "Unknown error"}")
            }
        }
    }

    // Section 5: Translator, Dictionary & Web Search
    fun setTranslatorBaseUrl(url: String) {
        val trimmed = url.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            translatorUrlError.value = "Translator URL must start with http:// or https://"
            return
        }
        translatorUrlError.value = null
        viewModelScope.launch {
            readerPreferencesDataStore.setTranslatorBaseUrl(trimmed)
        }
    }

    fun clearTranslatorUrlError() {
        translatorUrlError.value = null
    }

    fun setUseExternalDictionaryApp(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setUseExternalDictionaryApp(enabled)
        }
    }

    fun addDictionaryWord(word: String, definition: String?) {
        val trimmedWord = word.trim()
        if (trimmedWord.isEmpty()) return
        val cleanDefinition = definition?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            dictionaryRepository.addWord(trimmedWord, cleanDefinition)
        }
    }

    fun updateDictionaryWord(id: Long, word: String, definition: String?) {
        val trimmedWord = word.trim()
        if (trimmedWord.isEmpty()) return
        val cleanDefinition = definition?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            dictionaryRepository.updateWord(id, trimmedWord, cleanDefinition)
        }
    }

    fun deleteDictionaryWord(id: Long) {
        viewModelScope.launch {
            dictionaryRepository.deleteWord(id)
        }
    }

    // Section 6: Full-Screen Mode
    fun setFullScreenReading(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setFullScreenReading(enabled)
        }
    }

    // Section 7: Multi-Document Mode
    fun setMultiDocumentMode(enabled: Boolean) {
        viewModelScope.launch {
            readerPreferencesDataStore.setMultiDocumentMode(enabled)
        }
    }

    // Section 8: Screen-On Timer
    fun setScreenOnExtraMinutes(minutes: Int) {
        viewModelScope.launch {
            readerPreferencesDataStore.setScreenOnExtraMinutes(minutes)
        }
    }

    // Section 9: Other
    fun setInterfaceLanguage(languageCode: String) {
        viewModelScope.launch {
            readerPreferencesDataStore.setInterfaceLanguage(languageCode)
            if (languageCode == "system") {
                val systemLocale = Resources.getSystem().configuration.locales
                    .takeIf { !it.isEmpty }
                    ?.get(0)
                    ?: Locale.getDefault()
                Locale.setDefault(systemLocale)
            } else {
                Locale.setDefault(Locale.forLanguageTag(languageCode))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                    if (languageCode == "system") {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(languageCode)
                    }
            }
        }
    }

    // App Updates
    fun checkForUpdates() {
        if (isCheckingUpdates.value) return
        viewModelScope.launch {
            isCheckingUpdates.value = true
            updateError.value = null
            updateStatusMessage.value = "Checking GitHub Releases..."
            val result = updateChecker.checkForUpdateResult()
            isCheckingUpdates.value = false
            when (result) {
                is UpdateCheckResult.Available -> {
                    availableUpdate.value = result.info
                    updateStatusMessage.value = "Update ${result.info.tagName} available"
                }
                UpdateCheckResult.UpToDate -> {
                    updateStatusMessage.value = "You're on the latest version (v${BuildConfig.VERSION_NAME})"
                }
                is UpdateCheckResult.Error -> {
                    updateError.value = result.message
                    updateStatusMessage.value = result.message
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        availableUpdate.value = null
        updateError.value = null
    }

    fun downloadAndInstallUpdate() {
        val update = availableUpdate.value ?: return
        viewModelScope.launch {
            isDownloadingUpdate.value = true
            updateDownloadProgress.value = 0f
            updateError.value = null
            runCatching {
                updateDownloader.downloadAndInstall(update.apkDownloadUrl) { progress ->
                    updateDownloadProgress.value = progress
                }
            }.onSuccess { started ->
                if (started) {
                    isDownloadingUpdate.value = false
                    availableUpdate.value = null
                }
            }.onFailure { throwable ->
                isDownloadingUpdate.value = false
                updateError.value = throwable.message ?: "Download failed"
            }
        }
    }

    private data class BaseSnapshot(
        val settings: ReaderSettings,
        val rootUri: String?,
        val hasPermission: Boolean,
        val bookCount: Int,
        val scanStatus: ScanStatus
    )

    private data class UpdateSnapshot(
        val checking: Boolean,
        val message: String?,
        val update: AppUpdateInfo?,
        val downloading: Boolean,
        val progress: Float
    )

    private data class DictionaryAndStatsSnapshot(
        val words: List<DictionaryEntry>,
        val wordCount: Int,
        val readingStats: ReadingStats,
        val completedBooksCount: Int
    )

    private data class BackupAndErrorSnapshot(
        val isBackupInProgress: Boolean,
        val backupStatusMessage: String?,
        val backupStatusIsError: Boolean,
        val updateError: String?,
        val translatorUrlError: String?
    )
}
