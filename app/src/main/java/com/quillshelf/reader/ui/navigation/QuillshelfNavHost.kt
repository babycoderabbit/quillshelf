package com.quillshelf.reader.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quillshelf.reader.data.backup.QuillshelfBackupManager
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.CollectionRepository
import com.quillshelf.reader.data.repository.LibraryRootRepository
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.data.repository.TrashRepository
import com.quillshelf.reader.data.tts.TtsModelDownloadManager
import com.quillshelf.reader.data.tts.TtsModelDownloadState
import com.quillshelf.reader.data.tts.TtsPlaybackController
import com.quillshelf.reader.data.tts.TtsPlaybackState
import com.quillshelf.reader.data.tts.TtsVoiceCatalog
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.ui.collections.CollectionsScreen
import com.quillshelf.reader.ui.components.FloatingGlassTabBar
import com.quillshelf.reader.ui.components.FormatFilterSheet
import com.quillshelf.reader.ui.components.LibraryDrawerDestination
import com.quillshelf.reader.ui.components.LibraryNavigationDrawer
import com.quillshelf.reader.ui.components.LibraryNowPlayingBar
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.MultiSelectDockState
import com.quillshelf.reader.ui.components.TopLevelTab
import com.quillshelf.reader.ui.components.createAllFilesAccessIntent
import com.quillshelf.reader.ui.components.readingBackdropBlur
import com.quillshelf.reader.ui.folders.FoldersScreen
import com.quillshelf.reader.ui.library.BooksAndDocumentsScreen
import com.quillshelf.reader.ui.library.DownloadsScreen
import com.quillshelf.reader.ui.library.FavoritesScreen
import com.quillshelf.reader.ui.library.HaveReadScreen
import com.quillshelf.reader.ui.library.LibraryScreen
import com.quillshelf.reader.ui.library.LibrarySectionsViewModel
import com.quillshelf.reader.ui.library.ReadingNowScreen
import com.quillshelf.reader.ui.library.ToReadScreen
import com.quillshelf.reader.ui.reader.MultiDocumentSwitcherOverlay
import com.quillshelf.reader.ui.reader.OpenDocumentEntry
import com.quillshelf.reader.ui.reader.OpenDocumentsManager
import com.quillshelf.reader.ui.reader.ReaderScreen
import com.quillshelf.reader.ui.settings.DictionaryScreen
import com.quillshelf.reader.ui.settings.PIPER_GB_ALAN_ID
import com.quillshelf.reader.ui.settings.PIPER_GB_ALBA_ID
import com.quillshelf.reader.ui.settings.PIPER_GB_CORI_ID
import com.quillshelf.reader.ui.settings.PIPER_US_AMY_ID
import com.quillshelf.reader.ui.settings.PIPER_US_LESSAC_ID
import com.quillshelf.reader.ui.settings.PIPER_US_RYAN_ID
import com.quillshelf.reader.ui.settings.SettingsScreen
import com.quillshelf.reader.ui.settings.TtsVoiceManagerScreen
import com.quillshelf.reader.ui.settings.TtsVoiceManagerUiState
import com.quillshelf.reader.ui.settings.VoiceDownloadState
import com.quillshelf.reader.ui.settings.defaultPiperVoices
import com.quillshelf.reader.ui.stats.StatsScreen
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.trash.TrashScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class QuillshelfNavHostViewModel @Inject constructor(
    private val openDocumentsManager: OpenDocumentsManager,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val readingProgressRepository: ReadingProgressRepository,
    private val backupManager: QuillshelfBackupManager,
    collectionRepository: CollectionRepository,
    trashRepository: TrashRepository,
    private val libraryRootRepository: LibraryRootRepository,
    private val ttsPlaybackController: TtsPlaybackController,
    private val ttsModelDownloadManager: TtsModelDownloadManager
) : ViewModel() {

    val openDocuments: StateFlow<List<OpenDocumentEntry>> = openDocumentsManager.openDocuments
    val isSwitcherVisible: StateFlow<Boolean> = openDocumentsManager.isSwitcherVisible

    val ttsState: StateFlow<TtsPlaybackState> = ttsPlaybackController.state
    val ttsDownloads: StateFlow<Map<String, TtsModelDownloadState>> = ttsModelDownloadManager.downloadStates
    val ttsPreviewingVoiceId: StateFlow<String?> = ttsPlaybackController.previewingVoiceId
    val readerSettings: StateFlow<ReaderSettings> = readerPreferencesDataStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReaderSettings()
        )

    private val permissionRefreshTrigger = MutableStateFlow(0)

    val collectionsCount: StateFlow<Int> = collectionRepository.observeAllCollections()
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val trashCount: StateFlow<Int> = trashRepository.observeAllTrash()
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val hasStoragePermission: StateFlow<Boolean> = combine(
        libraryRootRepository.hasValidPermission,
        permissionRefreshTrigger
    ) { hasPermission, _ ->
        hasPermission || libraryRootRepository.isAllFilesAccessGranted()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = libraryRootRepository.isAllFilesAccessGranted()
    )

    private val _startupBookId = MutableStateFlow<Long?>(null)
    val startupBookId: StateFlow<Long?> = _startupBookId.asStateFlow()

    private val _showRestorePrompt = MutableStateFlow(false)
    val showRestorePrompt: StateFlow<Boolean> = _showRestorePrompt.asStateFlow()

    private val _isRestoringBackup = MutableStateFlow(false)
    val isRestoringBackup: StateFlow<Boolean> = _isRestoringBackup.asStateFlow()

    private val _restoreError = MutableStateFlow<String?>(null)
    val restoreError: StateFlow<String?> = _restoreError.asStateFlow()

    private val _restoreSuccessMessage = MutableStateFlow<String?>(null)
    val restoreSuccessMessage: StateFlow<String?> = _restoreSuccessMessage.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                val settings = readerPreferencesDataStore.settings.first()
                if (settings.readBookOnStart) {
                    val lastRead = readingProgressRepository.observeRecentlyRead(limit = 1)
                        .firstOrNull()
                        ?.firstOrNull()
                    if (lastRead != null) {
                        _startupBookId.value = lastRead.bookId
                    }
                }
            }
            runCatching {
                if (backupManager.shouldPromptRestoreOnLaunch()) {
                    _showRestorePrompt.value = true
                }
            }
        }
    }

    fun consumeStartupBookId() {
        _startupBookId.value = null
    }

    fun closeOpenDocument(bookId: Long) {
        openDocumentsManager.closeDocument(bookId)
    }

    fun closeSwitcher() {
        openDocumentsManager.closeSwitcher()
    }

    fun consumeRestoreSuccessMessage() {
        _restoreSuccessMessage.value = null
    }

    fun dismissRestorePrompt() {
        _showRestorePrompt.value = false
        _restoreError.value = null
        viewModelScope.launch {
            runCatching { backupManager.markAutoBackupPromptDismissed() }
        }
    }

    fun restoreAutoBackup() {
        if (_isRestoringBackup.value) return
        viewModelScope.launch {
            _isRestoringBackup.value = true
            _restoreError.value = null
            runCatching {
                backupManager.importAutoBackup()
            }.onSuccess {
                _showRestorePrompt.value = false
                _restoreSuccessMessage.value = "Backup restored successfully"
            }.onFailure { error ->
                _restoreError.value = "Restore failed: ${error.message ?: "Unknown error"}"
            }
            _isRestoringBackup.value = false
        }
    }

    fun onAllFilesAccessResult() {
        permissionRefreshTrigger.value++
        if (libraryRootRepository.isAllFilesAccessGranted()) {
            viewModelScope.launch {
                libraryRootRepository.enableFullDeviceScan()
            }
        }
    }

    fun refreshPermissionState() {
        permissionRefreshTrigger.value++
        if (libraryRootRepository.isAllFilesAccessGranted()) {
            viewModelScope.launch {
                val rootUri = libraryRootRepository.libraryRootUri.firstOrNull()
                val hasValid = libraryRootRepository.hasValidPermission.first()
                if (rootUri.isNullOrBlank() || !hasValid) {
                    libraryRootRepository.enableFullDeviceScan()
                }
            }
        }
    }

    fun toggleTtsPlayPause() {
        ttsPlaybackController.togglePlayPause()
    }

    fun stopTts() {
        ttsPlaybackController.stop()
    }

    fun downloadVoicePack(packId: String) {
        ttsModelDownloadManager.downloadPack(mapUiPackIdToCatalog(packId))
    }

    fun cancelVoiceDownload(packId: String) {
        ttsModelDownloadManager.cancelDownload(mapUiPackIdToCatalog(packId))
    }

    fun deleteVoicePack(packId: String) {
        val catalogPackId = mapUiPackIdToCatalog(packId)
        ttsPlaybackController.stopIfUsingPack(catalogPackId)
        viewModelScope.launch {
            ttsModelDownloadManager.deletePack(catalogPackId)
        }
    }

    fun clearTtsError() {
        ttsPlaybackController.clearError()
    }

    fun previewVoice(voiceId: String) {
        ttsPlaybackController.previewVoice(voiceId = voiceId, speed = readerSettings.value.ttsSpeed)
    }

    fun stopVoicePreview() {
        ttsPlaybackController.stopPreview()
    }

    fun computeTtsStorageBytes(): Long = ttsModelDownloadManager.computeTotalStorageBytes()

    fun setTtsVoice(voiceId: String) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsVoiceId(voiceId)
        }
        ttsPlaybackController.setVoice(voiceId)
    }

    fun setTtsSpeed(speed: Float) {
        viewModelScope.launch {
            readerPreferencesDataStore.setTtsSpeed(speed)
        }
        ttsPlaybackController.setSpeed(speed)
    }

    fun prewarmTtsVoice(voiceId: String) {
        ttsPlaybackController.prewarmVoice(voiceId)
    }

    private fun mapUiPackIdToCatalog(uiPackId: String): String = when (uiPackId) {
        PIPER_US_AMY_ID -> TtsVoiceCatalog.PIPER_US_AMY_PACK_ID
        PIPER_US_LESSAC_ID -> TtsVoiceCatalog.PIPER_US_LESSAC_PACK_ID
        PIPER_GB_CORI_ID -> TtsVoiceCatalog.PIPER_GB_CORI_PACK_ID
        PIPER_GB_ALBA_ID -> TtsVoiceCatalog.PIPER_GB_ALBA_PACK_ID
        PIPER_US_RYAN_ID -> TtsVoiceCatalog.PIPER_US_RYAN_PACK_ID
        PIPER_GB_ALAN_ID -> TtsVoiceCatalog.PIPER_GB_ALAN_PACK_ID
        else -> uiPackId
    }
}

@Composable
fun QuillshelfNavHost(
    notificationBookId: Long? = null,
    onConsumeNotificationBookId: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var liveRoute by remember { mutableStateOf(navController.currentDestination?.route) }
    var liveBookId by remember { mutableStateOf<Long?>(null) }
    var liveFromReader by remember { mutableStateOf(false) }
    var pendingReaderNavigation by remember { mutableStateOf(false) }
    var searchTriggerCount by remember { mutableIntStateOf(0) }

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, arguments ->
            val route = destination.route
            liveRoute = route
            liveBookId = if (route?.startsWith("reader/") == true) {
                arguments?.getLong("bookId")
            } else {
                null
            }
            liveFromReader = arguments?.getBoolean("fromReader") == true
            pendingReaderNavigation = false
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    fun openReader(bookId: Long) {
        pendingReaderNavigation = true
        runCatching {
            navController.navigate("reader/$bookId") {
                launchSingleTop = true
            }
        }.onFailure {
            pendingReaderNavigation = false
        }
    }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var isFormatFilterOpen by remember { mutableStateOf(false) }
    var activeFormatFilter by remember { mutableStateOf<BookFormat?>(null) }
    var selectedDrawerDestination by remember {
        mutableStateOf<LibraryDrawerDestination?>(null)
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sectionsViewModel: LibrarySectionsViewModel = hiltViewModel()
    val navHostViewModel: QuillshelfNavHostViewModel = hiltViewModel()
    val sectionsUiState by sectionsViewModel.uiState.collectAsStateWithLifecycle()
    val openDocuments by navHostViewModel.openDocuments.collectAsStateWithLifecycle()
    val isSwitcherVisible by navHostViewModel.isSwitcherVisible.collectAsStateWithLifecycle()
    val startupBookId by navHostViewModel.startupBookId.collectAsStateWithLifecycle()
    val showRestorePrompt by navHostViewModel.showRestorePrompt.collectAsStateWithLifecycle()
    val isRestoringBackup by navHostViewModel.isRestoringBackup.collectAsStateWithLifecycle()
    val restoreError by navHostViewModel.restoreError.collectAsStateWithLifecycle()
    val restoreSuccessMessage by navHostViewModel.restoreSuccessMessage.collectAsStateWithLifecycle()
    val collectionsCount by navHostViewModel.collectionsCount.collectAsStateWithLifecycle()
    val trashCount by navHostViewModel.trashCount.collectAsStateWithLifecycle()
    val hasStoragePermission by navHostViewModel.hasStoragePermission.collectAsStateWithLifecycle()
    val ttsState by navHostViewModel.ttsState.collectAsStateWithLifecycle()
    val ttsDownloads by navHostViewModel.ttsDownloads.collectAsStateWithLifecycle()
    val ttsPreviewingVoiceId by navHostViewModel.ttsPreviewingVoiceId.collectAsStateWithLifecycle()
    val readerSettings by navHostViewModel.readerSettings.collectAsStateWithLifecycle()
    var hasHandledStartupBook by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(restoreSuccessMessage) {
        val msg = restoreSuccessMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        navHostViewModel.consumeRestoreSuccessMessage()
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        navHostViewModel.onAllFilesAccessResult()
    }

    fun launchAllFilesAccessSettings() {
        allFilesAccessLauncher.launch(createAllFilesAccessIntent(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                navHostViewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val formatCounts = remember(sectionsUiState.books) {
        sectionsUiState.books.groupingBy { it.book.format }.eachCount()
    }

    val drawerCounts = remember(sectionsUiState.books, collectionsCount, trashCount) {
        val books = sectionsUiState.books
        mapOf(
            LibraryDrawerDestination.READING_NOW to books.count { item ->
                val pct = item.progress?.percentageComplete ?: 0f
                !item.book.haveRead &&
                    pct < 0.995f &&
                    ((item.progress?.characterOffset ?: 0L) > 0L || pct > 0f)
            },
            LibraryDrawerDestination.BOOKS_AND_DOCUMENTS to books.size,
            LibraryDrawerDestination.FAVORITES to books.count { it.book.isFavorite },
            LibraryDrawerDestination.TO_READ to books.count { it.book.toRead },
            LibraryDrawerDestination.HAVE_READ to books.count { it.book.haveRead },
            LibraryDrawerDestination.COLLECTIONS to collectionsCount,
            LibraryDrawerDestination.FORMATS to books.map { it.book.format }.distinct().size,
            LibraryDrawerDestination.FOLDERS to books.map { folderKeyForPath(it.book.filePath) }.distinct().size,
            LibraryDrawerDestination.DOWNLOADS to books.count { isDownloadsPath(it.book.filePath) },
            LibraryDrawerDestination.TRASH to trashCount
        )
    }

    LaunchedEffect(startupBookId) {
        val targetId = startupBookId
        if (targetId != null && !hasHandledStartupBook) {
            hasHandledStartupBook = true
            navHostViewModel.consumeStartupBookId()
            openReader(targetId)
        }
    }

    LaunchedEffect(notificationBookId) {
        val targetId = notificationBookId ?: return@LaunchedEffect
        onConsumeNotificationBookId()
        openReader(targetId)
    }

    val activeRoute = liveRoute ?: currentRoute
    val currentReaderBookId = if (activeRoute?.startsWith("reader/") == true) {
        liveBookId ?: backStackEntry?.arguments?.getLong("bookId")
    } else {
        null
    }

    val drawerDestinationByRoute = remember {
        LibraryDrawerDestination.entries.associateBy { it.route }
    }
    LaunchedEffect(activeRoute) {
        selectedDrawerDestination = drawerDestinationByRoute[activeRoute]
    }

    val isReaderRoute = pendingReaderNavigation ||
        (activeRoute?.startsWith("reader/") == true) ||
        (currentRoute?.startsWith("reader/") == true)
    val isSettingsFromReader = (activeRoute?.startsWith(TopLevelTab.SETTINGS.route) == true && liveFromReader) ||
        (currentRoute?.startsWith(TopLevelTab.SETTINGS.route) == true &&
            backStackEntry?.arguments?.getBoolean("fromReader") == true)
    val showBottomTabBar = activeRoute != null &&
        !isReaderRoute &&
        activeRoute != "dictionary" &&
        currentRoute != "dictionary" &&
        activeRoute != "tts_voices" &&
        currentRoute != "tts_voices" &&
        !isSettingsFromReader
    val showNowPlayingBar = showBottomTabBar && !MultiSelectDockState.isActive

    fun navigateTopLevelOrDrawer(route: String) {
        if (currentRoute == route) return
        if (route == TopLevelTab.SETTINGS.route &&
            currentRoute?.startsWith("${TopLevelTab.SETTINGS.route}?") == true &&
            backStackEntry?.arguments?.getBoolean("fromReader") != true
        ) {
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDrawerSwipeAllowed = (activeRoute == TopLevelTab.LIBRARY.route ||
        activeRoute?.startsWith("drawer/") == true) &&
        !MultiSelectDockState.isActive &&
        !isFormatFilterOpen
    val drawerEdgeWidthPx = with(LocalDensity.current) { 40.dp.toPx() }
    val dragTriggerPx = with(LocalDensity.current) { 56.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isDrawerSwipeAllowed && !isDrawerOpen) {
                    Modifier.pointerInput(isRtl, drawerEdgeWidthPx, dragTriggerPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startY = down.position.y
                            val eligibleStart = if (isRtl) {
                                startX >= size.width - drawerEdgeWidthPx
                            } else {
                                startX <= drawerEdgeWidthPx
                            }
                            if (!eligibleStart) return@awaitEachGesture
                            var triggered = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed || change.isConsumed) break
                                val totalDragX = change.position.x - startX
                                val totalDragY = change.position.y - startY
                                val towardDrawerOpen = if (isRtl) -totalDragX else totalDragX
                                if (towardDrawerOpen >= dragTriggerPx &&
                                    kotlin.math.abs(totalDragX) > kotlin.math.abs(totalDragY) * 1.4f
                                ) {
                                    isDrawerOpen = true
                                    triggered = true
                                    change.consume()
                                    break
                                }
                                if (kotlin.math.abs(totalDragY) > dragTriggerPx * 0.75f &&
                                    kotlin.math.abs(totalDragY) >= kotlin.math.abs(totalDragX)
                                ) {
                                    break
                                }
                            }
                            if (triggered) {
                                do {
                                    val event = awaitPointerEvent()
                                } while (event.changes.any { it.pressed })
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val extraBottomBarPadding = if (showNowPlayingBar && ttsState.isVisible && ttsState.bookId != null) {
            60.dp
        } else {
            0.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .readingBackdropBlur(
                    enabled = isDrawerOpen || isFormatFilterOpen || isSwitcherVisible || showRestorePrompt
                )
        ) {
            CompositionLocalProvider(LocalExtraBottomBarPadding provides extraBottomBarPadding) {
            NavHost(
                navController = navController,
                startDestination = TopLevelTab.LIBRARY.route,
                exitTransition = {
                    if (targetState.destination.route?.startsWith("reader/") == true) {
                        ExitTransition.None
                    } else {
                        androidx.compose.animation.fadeOut()
                    }
                },
                popEnterTransition = {
                    if (initialState.destination.route?.startsWith("reader/") == true) {
                        EnterTransition.None
                    } else {
                        androidx.compose.animation.fadeIn()
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                composable(TopLevelTab.LIBRARY.route) {
                    LibraryScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true },
                        onOpenStats = { navigateTopLevelOrDrawer(TopLevelTab.STATS.route) },
                        onOpenCollections = {
                            selectedDrawerDestination = LibraryDrawerDestination.COLLECTIONS
                            navigateTopLevelOrDrawer(LibraryDrawerDestination.COLLECTIONS.route)
                        },
                        searchTriggerCount = searchTriggerCount,
                        onSearchTriggerConsumed = { searchTriggerCount = 0 }
                    )
                }

                composable(LibraryDrawerDestination.READING_NOW.route) {
                    ReadingNowScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.BOOKS_AND_DOCUMENTS.route) {
                    BooksAndDocumentsScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true },
                        activeFormatFilter = activeFormatFilter,
                        onClearFormatFilter = { activeFormatFilter = null },
                        hasStoragePermission = hasStoragePermission,
                        onGrantStoragePermission = ::launchAllFilesAccessSettings
                    )
                }

                composable(LibraryDrawerDestination.FAVORITES.route) {
                    FavoritesScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.TO_READ.route) {
                    ToReadScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.HAVE_READ.route) {
                    HaveReadScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.COLLECTIONS.route) {
                    CollectionsScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.FOLDERS.route) {
                    FoldersScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.DOWNLOADS.route) {
                    DownloadsScreen(
                        onOpenBook = ::openReader,
                        onOpenDrawer = { isDrawerOpen = true },
                        hasStoragePermission = hasStoragePermission,
                        onGrantStoragePermission = ::launchAllFilesAccessSettings
                    )
                }

                composable(LibraryDrawerDestination.TRASH.route) {
                    TrashScreen(
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(TopLevelTab.STATS.route) {
                    StatsScreen(
                        onOpenBook = ::openReader
                    )
                }

                composable(
                    route = "${TopLevelTab.SETTINGS.route}?fromReader={fromReader}",
                    arguments = listOf(
                        navArgument("fromReader") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) { entry ->
                    val fromReader = entry.arguments?.getBoolean("fromReader") == true
                    SettingsScreen(
                        fromReader = fromReader,
                        onBack = { navController.popBackStack() },
                        onOpenDictionary = {
                            navController.navigate("dictionary") {
                                launchSingleTop = true
                            }
                        },
                        onOpenTtsVoices = {
                            navController.navigate("tts_voices") {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable("dictionary") {
                    DictionaryScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("tts_voices") {
                    LaunchedEffect(readerSettings.ttsVoiceId) {
                        navHostViewModel.prewarmTtsVoice(readerSettings.ttsVoiceId)
                    }
                    val piperItems = defaultPiperVoices().map { item ->
                        val dl = when (item.id) {
                            PIPER_US_AMY_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_US_AMY_PACK_ID]
                            PIPER_US_LESSAC_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_US_LESSAC_PACK_ID]
                            PIPER_GB_CORI_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_GB_CORI_PACK_ID]
                            PIPER_GB_ALBA_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_GB_ALBA_PACK_ID]
                            PIPER_US_RYAN_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_US_RYAN_PACK_ID]
                            PIPER_GB_ALAN_ID -> ttsDownloads[TtsVoiceCatalog.PIPER_GB_ALAN_PACK_ID]
                            else -> null
                        }
                        item.withDownloadState(dl)
                    }
                    val storageUsedBytes = remember(ttsDownloads) {
                        navHostViewModel.computeTtsStorageBytes()
                    }
                    val storageUsedLabel = remember(storageUsedBytes) {
                        if (storageUsedBytes > 0L) {
                            val mb = storageUsedBytes.toDouble() / (1024.0 * 1024.0)
                            String.format(java.util.Locale.US, "%.1f MB", mb)
                        } else {
                            null
                        }
                    }
                    TtsVoiceManagerScreen(
                        uiState = TtsVoiceManagerUiState(
                            selectedVoiceId = readerSettings.ttsVoiceId,
                            speechSpeed = readerSettings.ttsSpeed,
                            isPreviewing = ttsPreviewingVoiceId != null,
                            previewingVoiceId = ttsPreviewingVoiceId,
                            piperVoices = piperItems,
                            storageUsedLabel = storageUsedLabel,
                            playbackError = ttsState.errorMessage
                        ),
                        onBack = { navController.popBackStack() },
                        onSelectVoice = navHostViewModel::setTtsVoice,
                        onPreviewVoice = navHostViewModel::previewVoice,
                        onStopPreview = navHostViewModel::stopVoicePreview,
                        onDownloadPack = navHostViewModel::downloadVoicePack,
                        onCancelDownload = navHostViewModel::cancelVoiceDownload,
                        onDeletePack = navHostViewModel::deleteVoicePack,
                        onDismissPlaybackError = navHostViewModel::clearTtsError
                    )
                }

                composable(
                    route = "reader/{bookId}",
                    arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    ReaderScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = {
                            navController.navigate("${TopLevelTab.SETTINGS.route}?fromReader=true") {
                                launchSingleTop = true
                            }
                        },
                        onOpenTtsVoices = {
                            navController.navigate("tts_voices") {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
            }

            if (showBottomTabBar && !MultiSelectDockState.isActive) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showNowPlayingBar && ttsState.isVisible && ttsState.bookId != null) {
                        val activeTtsBookId = ttsState.bookId?.toLongOrNull()
                        LibraryNowPlayingBar(
                            title = ttsState.bookTitle.ifBlank { "Now Playing" },
                            voiceLabel = ttsState.voiceLabel,
                            speed = ttsState.speed,
                            isPlaying = ttsState.isPlaying,
                            coverPath = ttsState.coverPath,
                            onClick = {
                                if (activeTtsBookId != null) {
                                    openReader(activeTtsBookId)
                                }
                            },
                            onTogglePlayPause = navHostViewModel::toggleTtsPlayPause,
                            onClose = navHostViewModel::stopTts
                        )
                    }
                    FloatingGlassTabBar(
                        currentRoute = activeRoute,
                        onTabSelected = { tab ->
                            navigateTopLevelOrDrawer(tab.route)
                        },
                        onSearchClick = {
                            if (activeRoute != TopLevelTab.LIBRARY.route) {
                                navigateTopLevelOrDrawer(TopLevelTab.LIBRARY.route)
                            }
                            searchTriggerCount++
                        }
                    )
                }
            }
        }

        LibraryNavigationDrawer(
            visible = isDrawerOpen,
            selectedDestination = selectedDrawerDestination,
            onSelectDestination = { destination ->
                isDrawerOpen = false
                if (destination == LibraryDrawerDestination.FORMATS) {
                    isFormatFilterOpen = true
                } else {
                    if (destination == LibraryDrawerDestination.BOOKS_AND_DOCUMENTS) {
                        activeFormatFilter = null
                    }
                    selectedDrawerDestination = destination
                    navigateTopLevelOrDrawer(destination.route)
                }
            },
            onDismiss = { isDrawerOpen = false },
            counts = drawerCounts
        )

        FormatFilterSheet(
            visible = isFormatFilterOpen,
            selectedFormat = activeFormatFilter,
            formatCounts = formatCounts,
            totalBookCount = sectionsUiState.books.size,
            onSelectFormat = { format ->
                activeFormatFilter = format
                isFormatFilterOpen = false
                selectedDrawerDestination = LibraryDrawerDestination.BOOKS_AND_DOCUMENTS
                navigateTopLevelOrDrawer(LibraryDrawerDestination.BOOKS_AND_DOCUMENTS.route)
            },
            onDismiss = { isFormatFilterOpen = false }
        )

        MultiDocumentSwitcherOverlay(
            visible = isSwitcherVisible,
            openDocuments = openDocuments,
            currentBookId = currentReaderBookId,
            onSelectDocument = { bookId ->
                navHostViewModel.closeSwitcher()
                if (currentReaderBookId != bookId) {
                    val activeReaderId = currentReaderBookId
                    navController.navigate("reader/$bookId") {
                        if (activeReaderId != null) {
                            popUpTo("reader/$activeReaderId") { inclusive = true }
                        }
                        launchSingleTop = true
                    }
                }
            },
            onCloseDocument = { bookId ->
                val remaining = openDocuments.filterNot { it.bookId == bookId }
                navHostViewModel.closeOpenDocument(bookId)
                if (currentReaderBookId == bookId) {
                    val nextBook = remaining.lastOrNull()
                    if (nextBook != null) {
                        navController.navigate("reader/${nextBook.bookId}") {
                            popUpTo("reader/$bookId") { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        navHostViewModel.closeSwitcher()
                        navController.popBackStack()
                    }
                }
            },
            onDismiss = navHostViewModel::closeSwitcher
        )

        if (showRestorePrompt) {
            RestoreBackupPromptDialog(
                isRestoring = isRestoringBackup,
                errorMessage = restoreError,
                onRestore = navHostViewModel::restoreAutoBackup,
                onDismiss = navHostViewModel::dismissRestorePrompt
            )
        }
    }
}

private fun com.quillshelf.reader.ui.settings.TtsVoicePackItem.withDownloadState(
    state: TtsModelDownloadState?
): com.quillshelf.reader.ui.settings.TtsVoicePackItem = when (state) {
    is TtsModelDownloadState.Downloading -> copy(
        downloadState = VoiceDownloadState.DOWNLOADING,
        progress = state.progress,
        errorMessage = null
    )
    is TtsModelDownloadState.Extracting -> copy(
        downloadState = VoiceDownloadState.DOWNLOADING,
        progress = 0.99f,
        errorMessage = null
    )
    is TtsModelDownloadState.Downloaded -> copy(
        downloadState = VoiceDownloadState.DOWNLOADED,
        progress = 1f,
        errorMessage = null
    )
    is TtsModelDownloadState.Error -> copy(
        downloadState = VoiceDownloadState.ERROR,
        errorMessage = state.message
    )
    is TtsModelDownloadState.Idle, null -> copy(
        downloadState = VoiceDownloadState.NOT_DOWNLOADED,
        progress = 0f,
        errorMessage = null
    )
}

private fun folderKeyForPath(filePath: String): String {
    if (filePath.startsWith("content://", ignoreCase = true)) {
        val decoded = runCatching { Uri.decode(filePath) }.getOrDefault(filePath)
        val afterDoc = decoded.substringAfterLast("/document/", missingDelimiterValue = decoded)
        val relative = afterDoc.substringAfter(':', missingDelimiterValue = afterDoc)
        return relative.substringBeforeLast('/', missingDelimiterValue = "").ifBlank { "Documents" }
    }
    return File(filePath).parent.orEmpty().ifBlank { "Documents" }
}

private fun isDownloadsPath(filePath: String): Boolean {
    val lower = filePath.lowercase()
    val decoded = runCatching { Uri.decode(lower) }.getOrDefault(lower)
    return decoded.contains("/download/") ||
        decoded.contains("/downloads/") ||
        decoded.contains(":download/") ||
        decoded.contains(":downloads/") ||
        lower.contains("%3adownload%2f") ||
        lower.contains("%3adownloads%2f")
}

@Composable
private fun RestoreBackupPromptDialog(
    isRestoring: Boolean,
    errorMessage: String?,
    onRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    Dialog(onDismissRequest = { if (!isRestoring) onDismiss() }) {
        LiquidGlassPanel(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.78f,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Restore from backup?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
                Text(
                    text = "An automatic Quillshelf metadata backup was found on this device. Would you like to restore your reading progress, highlights, collections, and dictionary?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textSecondary
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isRestoring
                    ) {
                        Text("Not now")
                    }
                    Button(
                        onClick = onRestore,
                        enabled = !isRestoring,
                        colors = ButtonDefaults.buttonColors(containerColor = glassColors.primaryAccent)
                    ) {
                        Text(
                            when {
                                isRestoring -> "Restoring..."
                                !errorMessage.isNullOrBlank() -> "Retry"
                                else -> "Restore"
                            }
                        )
                    }
                }
            }
        }
    }
}
