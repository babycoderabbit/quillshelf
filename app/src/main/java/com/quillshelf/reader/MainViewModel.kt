package com.quillshelf.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.update.ApkUpdateDownloader
import com.quillshelf.reader.data.update.AppUpdateInfo
import com.quillshelf.reader.data.update.GitHubUpdateChecker
import com.quillshelf.reader.domain.model.ReaderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateDialogUiState(
    val availableUpdate: AppUpdateInfo? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val error: String? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val updateChecker: GitHubUpdateChecker,
    private val updateDownloader: ApkUpdateDownloader
) : ViewModel() {

    val readerSettings: StateFlow<ReaderSettings> = readerPreferencesDataStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReaderSettings()
        )

    private val _updateState = MutableStateFlow(UpdateDialogUiState())
    val updateState: StateFlow<UpdateDialogUiState> = _updateState.asStateFlow()

    init {
        viewModelScope.launch {
            updateDownloader.cleanupCachedUpdateApks()
        }
        checkForUpdatesSilently()
    }

    private fun checkForUpdatesSilently() {
        viewModelScope.launch {
            val update = updateChecker.checkForUpdate()
            if (update != null) {
                _updateState.update { it.copy(availableUpdate = update) }
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateState.update { it.copy(availableUpdate = null, error = null) }
    }

    fun downloadAndInstallUpdate() {
        val update = _updateState.value.availableUpdate ?: return
        viewModelScope.launch {
            _updateState.update { it.copy(isDownloading = true, downloadProgress = 0f, error = null) }
            runCatching {
                updateDownloader.downloadAndInstall(update.apkDownloadUrl) { progress ->
                    _updateState.update { it.copy(downloadProgress = progress) }
                }
            }.onSuccess { started ->
                if (started) {
                    _updateState.update { it.copy(isDownloading = false, availableUpdate = null) }
                }
            }.onFailure { throwable ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        error = throwable.message ?: "Download failed"
                    )
                }
            }
        }
    }
}
