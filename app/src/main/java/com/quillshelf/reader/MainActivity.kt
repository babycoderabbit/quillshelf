package com.quillshelf.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.ui.components.UpdateAvailableDialog
import com.quillshelf.reader.ui.navigation.QuillshelfNavHost
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import com.quillshelf.reader.ui.theme.QuillshelfTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val settings by mainViewModel.readerSettings.collectAsStateWithLifecycle()
            val updateState by mainViewModel.updateState.collectAsStateWithLifecycle()

            CompositionLocalProvider(
                LocalWindowWidthSizeClass provides windowSizeClass.widthSizeClass
            ) {
                QuillshelfTheme(
                    themeMode = settings.themeMode,
                    accentPreset = settings.accentPreset
                ) {
                    QuillshelfNavHost()

                    updateState.availableUpdate?.let { updateInfo ->
                        UpdateAvailableDialog(
                            updateInfo = updateInfo,
                            isDownloading = updateState.isDownloading,
                            downloadProgress = updateState.downloadProgress,
                            error = updateState.error,
                            onDownloadAndInstall = mainViewModel::downloadAndInstallUpdate,
                            onDismiss = mainViewModel::dismissUpdateDialog
                        )
                    }
                }
            }
        }
    }
}
