package com.quillshelf.reader.ui.navigation

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quillshelf.reader.data.backup.QuillshelfBackupManager
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.repository.ReadingProgressRepository
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.ui.collections.CollectionsScreen
import com.quillshelf.reader.ui.components.FloatingGlassTabBar
import com.quillshelf.reader.ui.components.FormatFilterSheet
import com.quillshelf.reader.ui.components.LibraryDrawerDestination
import com.quillshelf.reader.ui.components.LibraryNavigationDrawer
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.components.TopLevelTab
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
import com.quillshelf.reader.ui.settings.SettingsScreen
import com.quillshelf.reader.ui.stats.StatsScreen
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.trash.TrashScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QuillshelfNavHostViewModel @Inject constructor(
    private val openDocumentsManager: OpenDocumentsManager,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val readingProgressRepository: ReadingProgressRepository,
    private val backupManager: QuillshelfBackupManager
) : ViewModel() {

    val openDocuments: StateFlow<List<OpenDocumentEntry>> = openDocumentsManager.openDocuments
    val isSwitcherVisible: StateFlow<Boolean> = openDocumentsManager.isSwitcherVisible

    private val _startupBookId = MutableStateFlow<Long?>(null)
    val startupBookId: StateFlow<Long?> = _startupBookId.asStateFlow()

    private val _showRestorePrompt = MutableStateFlow(false)
    val showRestorePrompt: StateFlow<Boolean> = _showRestorePrompt.asStateFlow()

    private val _isRestoringBackup = MutableStateFlow(false)
    val isRestoringBackup: StateFlow<Boolean> = _isRestoringBackup.asStateFlow()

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

    fun dismissRestorePrompt() {
        _showRestorePrompt.value = false
    }

    fun restoreAutoBackup() {
        if (_isRestoringBackup.value) return
        viewModelScope.launch {
            _isRestoringBackup.value = true
            runCatching {
                backupManager.importAutoBackup()
            }
            _isRestoringBackup.value = false
            _showRestorePrompt.value = false
        }
    }
}

@Composable
fun QuillshelfNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var searchTriggerCount by remember { mutableIntStateOf(0) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var isFormatFilterOpen by remember { mutableStateOf(false) }
    var activeFormatFilter by remember { mutableStateOf<BookFormat?>(null) }
    var selectedDrawerDestination by remember {
        mutableStateOf(LibraryDrawerDestination.BOOKS_AND_DOCUMENTS)
    }

    val sectionsViewModel: LibrarySectionsViewModel = hiltViewModel()
    val navHostViewModel: QuillshelfNavHostViewModel = hiltViewModel()
    val sectionsUiState by sectionsViewModel.uiState.collectAsStateWithLifecycle()
    val openDocuments by navHostViewModel.openDocuments.collectAsStateWithLifecycle()
    val isSwitcherVisible by navHostViewModel.isSwitcherVisible.collectAsStateWithLifecycle()
    val startupBookId by navHostViewModel.startupBookId.collectAsStateWithLifecycle()
    val showRestorePrompt by navHostViewModel.showRestorePrompt.collectAsStateWithLifecycle()
    val isRestoringBackup by navHostViewModel.isRestoringBackup.collectAsStateWithLifecycle()
    var hasHandledStartupBook by rememberSaveable { mutableStateOf(false) }

    val formatCounts = remember(sectionsUiState.books) {
        sectionsUiState.books.groupingBy { it.book.format }.eachCount()
    }

    LaunchedEffect(startupBookId) {
        val targetId = startupBookId
        if (targetId != null && !hasHandledStartupBook) {
            hasHandledStartupBook = true
            navHostViewModel.consumeStartupBookId()
            navController.navigate("reader/$targetId") {
                launchSingleTop = true
            }
        }
    }

    val currentReaderBookId = if (currentRoute?.startsWith("reader/") == true) {
        backStackEntry?.arguments?.getLong("bookId")
    } else {
        null
    }

    val drawerDestinationByRoute = remember {
        LibraryDrawerDestination.entries.associateBy { it.route }
    }
    LaunchedEffect(currentRoute) {
        drawerDestinationByRoute[currentRoute]?.let { destination ->
            selectedDrawerDestination = destination
        }
    }

    BackHandler(enabled = isFormatFilterOpen) {
        isFormatFilterOpen = false
    }

    val showBottomTabBar = currentRoute != null && !currentRoute.startsWith("reader/")

    fun navigateTopLevelOrDrawer(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .readingBackdropBlur(
                    enabled = isDrawerOpen || isFormatFilterOpen || isSwitcherVisible || showRestorePrompt
                )
        ) {
            NavHost(
                navController = navController,
                startDestination = TopLevelTab.LIBRARY.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(TopLevelTab.LIBRARY.route) {
                    LibraryScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true },
                        searchTriggerCount = searchTriggerCount
                    )
                }

                composable(LibraryDrawerDestination.READING_NOW.route) {
                    ReadingNowScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.BOOKS_AND_DOCUMENTS.route) {
                    BooksAndDocumentsScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true },
                        activeFormatFilter = activeFormatFilter,
                        onClearFormatFilter = { activeFormatFilter = null }
                    )
                }

                composable(LibraryDrawerDestination.FAVORITES.route) {
                    FavoritesScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.TO_READ.route) {
                    ToReadScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.HAVE_READ.route) {
                    HaveReadScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.COLLECTIONS.route) {
                    CollectionsScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.FOLDERS.route) {
                    FoldersScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.DOWNLOADS.route) {
                    DownloadsScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        },
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(LibraryDrawerDestination.TRASH.route) {
                    TrashScreen(
                        onOpenDrawer = { isDrawerOpen = true }
                    )
                }

                composable(TopLevelTab.STATS.route) {
                    StatsScreen(
                        onOpenBook = { bookId ->
                            navController.navigate("reader/$bookId")
                        }
                    )
                }

                composable(TopLevelTab.SETTINGS.route) {
                    SettingsScreen()
                }

                composable(
                    route = "reader/{bookId}",
                    arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                ) {
                    ReaderScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = {
                            navController.navigate(TopLevelTab.SETTINGS.route) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            if (showBottomTabBar) {
                FloatingGlassTabBar(
                    currentRoute = currentRoute,
                    onTabSelected = { tab ->
                        navigateTopLevelOrDrawer(tab.route)
                    },
                    onSearchClick = {
                        if (currentRoute != TopLevelTab.LIBRARY.route) {
                            navigateTopLevelOrDrawer(TopLevelTab.LIBRARY.route)
                        }
                        searchTriggerCount++
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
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
                    selectedDrawerDestination = destination
                    navigateTopLevelOrDrawer(destination.route)
                }
            },
            onDismiss = { isDrawerOpen = false }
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
                    navController.navigate("reader/$bookId") {
                        launchSingleTop = true
                    }
                }
            },
            onCloseDocument = { bookId ->
                navHostViewModel.closeOpenDocument(bookId)
            },
            onDismiss = navHostViewModel::closeSwitcher
        )

        if (showRestorePrompt) {
            RestoreBackupPromptDialog(
                isRestoring = isRestoringBackup,
                onRestore = navHostViewModel::restoreAutoBackup,
                onDismiss = navHostViewModel::dismissRestorePrompt
            )
        }
    }
}

@Composable
private fun RestoreBackupPromptDialog(
    isRestoring: Boolean,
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
                        Text(if (isRestoring) "Restoring..." else "Restore")
                    }
                }
            }
        }
    }
}
