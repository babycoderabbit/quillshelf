package com.quillshelf.reader.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.BuildConfig
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.update.ApkUpdateDownloader
import com.quillshelf.reader.data.update.AppUpdateInfo
import com.quillshelf.reader.data.update.GitHubUpdateChecker
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: ReaderSettings = ReaderSettings(),
    val libraryRootUri: String? = null,
    val hasValidPermission: Boolean = false,
    val indexedBookCount: Int = 0,
    val scanStatus: ScanStatus = ScanStatus.Idle,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val isCheckingUpdates: Boolean = false,
    val updateStatusMessage: String? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateError: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val libraryRootRepository: LibraryRootRepository,
    private val updateChecker: GitHubUpdateChecker,
    private val updateDownloader: ApkUpdateDownloader,
    bookRepository: BookRepository
) : ViewModel() {

    private val isCheckingUpdates = MutableStateFlow(false)
    private val updateStatusMessage = MutableStateFlow<String?>(null)
    private val availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    private val isDownloadingUpdate = MutableStateFlow(false)
    private val updateDownloadProgress = MutableStateFlow(0f)
    private val updateError = MutableStateFlow<String?>(null)

    private val baseFlow = combine(
        readerPreferencesDataStore.settings,
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        bookRepository.observeBookCount(),
        libraryRootRepository.scanStatus
    ) { settings, rootUri, hasPermission, bookCount, scanStatus ->
        BaseSnapshot(settings, rootUri, hasPermission, bookCount, scanStatus)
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

    val uiState: StateFlow<SettingsUiState> = combine(
        baseFlow,
        updateFlow,
        updateError
    ) { base, upd, err ->
        SettingsUiState(
            settings = base.settings,
            libraryRootUri = base.rootUri,
            hasValidPermission = base.hasPermission,
            indexedBookCount = base.bookCount,
            scanStatus = base.scanStatus,
            appVersion = BuildConfig.VERSION_NAME,
            isCheckingUpdates = upd.checking,
            updateStatusMessage = upd.message,
            availableUpdate = upd.update,
            isDownloadingUpdate = upd.downloading,
            updateDownloadProgress = upd.progress,
            updateError = err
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

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            libraryRootRepository.setLibraryRoot(uri)
        }
    }

    fun onRescanRequested() {
        libraryRootRepository.triggerManualScan()
    }

    fun isAllFilesAccessGranted(): Boolean = libraryRootRepository.isAllFilesAccessGranted()

    fun enableFullDeviceScan() {
        viewModelScope.launch {
            libraryRootRepository.enableFullDeviceScan()
        }
    }

    fun checkForUpdates() {
        if (isCheckingUpdates.value) return
        viewModelScope.launch {
            isCheckingUpdates.value = true
            updateError.value = null
            updateStatusMessage.value = "Checking GitHub Releases..."
            val update = updateChecker.checkForUpdate()
            isCheckingUpdates.value = false
            if (update != null) {
                availableUpdate.value = update
                updateStatusMessage.value = "Update ${update.tagName} available"
            } else {
                updateStatusMessage.value = "You're on the latest version (v${BuildConfig.VERSION_NAME})"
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
            }.onSuccess {
                isDownloadingUpdate.value = false
                availableUpdate.value = null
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
}
