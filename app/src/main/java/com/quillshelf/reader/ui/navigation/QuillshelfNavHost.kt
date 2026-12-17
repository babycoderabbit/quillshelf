package com.quillshelf.reader.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.ui.collections.CollectionsScreen
import com.quillshelf.reader.ui.components.FloatingGlassTabBar
import com.quillshelf.reader.ui.components.FormatFilterSheet
import com.quillshelf.reader.ui.components.LibraryDrawerDestination
import com.quillshelf.reader.ui.components.LibraryNavigationDrawer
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
import com.quillshelf.reader.ui.reader.ReaderScreen
import com.quillshelf.reader.ui.settings.SettingsScreen
import com.quillshelf.reader.ui.stats.StatsScreen
import com.quillshelf.reader.ui.trash.TrashScreen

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
    val sectionsUiState by sectionsViewModel.uiState.collectAsStateWithLifecycle()
    val formatCounts = remember(sectionsUiState.books) {
        sectionsUiState.books.groupingBy { it.book.format }.eachCount()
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
                .readingBackdropBlur(enabled = isDrawerOpen || isFormatFilterOpen)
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
    }
}
