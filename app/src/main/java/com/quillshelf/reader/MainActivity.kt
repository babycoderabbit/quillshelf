package com.quillshelf.reader

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.tts.TtsPlaybackService
import com.quillshelf.reader.ui.components.UpdateAvailableDialog
import com.quillshelf.reader.ui.navigation.QuillshelfNavHost
import com.quillshelf.reader.ui.reader.OpenDocumentsManager
import com.quillshelf.reader.ui.reader.VolumeKeyPageTurnDispatcher
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import com.quillshelf.reader.ui.theme.QuillshelfTheme
import com.quillshelf.reader.ui.theme.stringsForLanguage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var openDocumentsManager: OpenDocumentsManager

    @Inject
    lateinit var readerPreferencesDataStore: ReaderPreferencesDataStore

    private val mainViewModel: MainViewModel by viewModels()
    private val pendingNotificationBookId = MutableStateFlow<Long?>(null)
    private val initialSystemLocale: Locale = Locale.getDefault()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingNotificationBookId.value = extractNotificationBookId(intent)
        }
        OpenDocumentsManager.suppressHook = { openDocumentsManager.suppressNextLeaveHint() }
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val settings by mainViewModel.readerSettings.collectAsStateWithLifecycle()
            val updateState by mainViewModel.updateState.collectAsStateWithLifecycle()
            val notificationBookId by pendingNotificationBookId.collectAsStateWithLifecycle()
            val systemLayoutDirection = LocalLayoutDirection.current
            val interfaceLayoutDirection = when (settings.interfaceLanguage) {
                "ar" -> LayoutDirection.Rtl
                "system" -> systemLayoutDirection
                else -> LayoutDirection.Ltr
            }

            LaunchedEffect(settings.interfaceLanguage) {
                if (settings.interfaceLanguage == "system") {
                    Locale.setDefault(initialSystemLocale)
                } else {
                    Locale.setDefault(Locale.forLanguageTag(settings.interfaceLanguage))
                }
            }

            val configuration = LocalConfiguration.current
            val systemLocale = configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
            val appStrings = stringsForLanguage(settings.interfaceLanguage, systemLocale)
            CompositionLocalProvider(
                LocalWindowWidthSizeClass provides windowSizeClass.widthSizeClass,
                LocalLayoutDirection provides interfaceLayoutDirection,
                LocalAppStrings provides appStrings
            ) {
                QuillshelfTheme(
                    themeMode = settings.themeMode,
                    accentPreset = settings.accentPreset
                ) {
                    QuillshelfNavHost(
                        notificationBookId = notificationBookId,
                        onConsumeNotificationBookId = { pendingNotificationBookId.value = null }
                    )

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationBookId(intent)?.let { pendingNotificationBookId.value = it }
    }

    private fun extractNotificationBookId(intent: Intent?): Long? =
        intent?.getLongExtra(TtsPlaybackService.EXTRA_TTS_BOOK_ID, -1L)
            ?.takeIf { it > 0L }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Users open the Multi-Document Switcher explicitly via the Reader switcher button.
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val handler = VolumeKeyPageTurnDispatcher.onVolumePageTurn
        if (handler != null) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> if (handler(1)) return true
                KeyEvent.KEYCODE_VOLUME_UP -> if (handler(-1)) return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
