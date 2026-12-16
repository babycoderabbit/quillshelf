package com.quillshelf.reader.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.BookRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ScanStatus
import com.quillshelf.reader.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val scanStatus: ScanStatus = ScanStatus.Idle
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val libraryRootRepository: LibraryRootRepository,
    bookRepository: BookRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        readerPreferencesDataStore.settings,
        libraryRootRepository.libraryRootUri,
        libraryRootRepository.hasValidPermission,
        bookRepository.observeBookCount(),
        libraryRootRepository.scanStatus
    ) { settings, rootUri, hasPermission, bookCount, scanStatus ->
        SettingsUiState(
            settings = settings,
            libraryRootUri = rootUri,
            hasValidPermission = hasPermission,
            indexedBookCount = bookCount,
            scanStatus = scanStatus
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
}
