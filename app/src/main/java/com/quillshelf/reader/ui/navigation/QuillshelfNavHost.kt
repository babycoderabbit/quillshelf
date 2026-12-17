package com.quillshelf.reader.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quillshelf.reader.ui.components.FloatingGlassTabBar
import com.quillshelf.reader.ui.components.LibraryDrawerDestination
import com.quillshelf.reader.ui.components.LibraryNavigationDrawer
import com.quillshelf.reader.ui.components.TopLevelTab
import com.quillshelf.reader.ui.components.readingBackdropBlur
import com.quillshelf.reader.ui.library.LibraryScreen
import com.quillshelf.reader.ui.reader.ReaderScreen
import com.quillshelf.reader.ui.settings.SettingsScreen
import com.quillshelf.reader.ui.stats.StatsScreen

@Composable
fun QuillshelfNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var searchTriggerCount by remember { mutableIntStateOf(0) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var selectedDrawerDestination by remember {
        mutableStateOf(LibraryDrawerDestination.BOOKS_AND_DOCUMENTS)
    }

    val showBottomTabBar = currentRoute in TopLevelTab.entries.map { it.route }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .readingBackdropBlur(enabled = isDrawerOpen)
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
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onSearchClick = {
                        if (currentRoute != TopLevelTab.LIBRARY.route) {
                            navController.navigate(TopLevelTab.LIBRARY.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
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
                selectedDrawerDestination = destination
                isDrawerOpen = false
                if (currentRoute != TopLevelTab.LIBRARY.route) {
                    navController.navigate(TopLevelTab.LIBRARY.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onDismiss = { isDrawerOpen = false }
        )
    }
}
