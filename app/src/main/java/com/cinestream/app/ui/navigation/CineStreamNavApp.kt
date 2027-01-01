package com.cinestream.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.StremioCatalog
import com.cinestream.app.ui.components.CinemaBottomBar
import com.cinestream.app.ui.components.MainTab
import com.cinestream.app.ui.screens.CatalogBrowseScreen
import com.cinestream.app.ui.screens.DetailScreen
import com.cinestream.app.ui.screens.HomeScreen
import com.cinestream.app.ui.screens.LibraryScreen
import com.cinestream.app.ui.screens.SearchScreen
import com.cinestream.app.ui.screens.SettingsScreen
import com.cinestream.app.ui.theme.CineColors

sealed interface AppRoute {
    data object MainShell : AppRoute
    data class CatalogBrowse(
        val addonId: String,
        val addonName: String,
        val catalog: StremioCatalog,
        val initialGenre: String?
    ) : AppRoute

    data class Detail(
        val type: String,
        val id: String,
        val autoOpenSources: Boolean = false
    ) : AppRoute
}

@Composable
fun CineStreamNavApp(repository: CineStreamRepository) {
    val downloads by repository.downloads.collectAsState()
    val activeDownloadCount = remember(downloads) { downloads.count { it.isActive } }

    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.MainShell) }

    val currentRoute = backStack.last()

    BackHandler(enabled = backStack.size > 1 || selectedTab != MainTab.HOME) {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        } else {
            selectedTab = MainTab.HOME
        }
    }

    when (currentRoute) {
        is AppRoute.MainShell -> {
            Scaffold(
                containerColor = CineColors.ObsidianBg,
                bottomBar = {
                    CinemaBottomBar(
                        selectedTab = selectedTab,
                        activeDownloadCount = activeDownloadCount,
                        onSelectTab = { selectedTab = it }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    when (selectedTab) {
                        MainTab.HOME -> HomeScreen(
                            repository = repository,
                            onOpenDetail = { type, id, autoWatch ->
                                backStack.add(AppRoute.Detail(type, id, autoWatch))
                            },
                            onResumeHistory = { hist ->
                                backStack.add(AppRoute.Detail(hist.type, hist.metaId, autoOpenSources = true))
                            },
                            onOpenCatalogBrowse = { addonId, addonName, catalog, genre ->
                                backStack.add(AppRoute.CatalogBrowse(addonId, addonName, catalog, genre))
                            }
                        )
                        MainTab.SEARCH -> SearchScreen(
                            repository = repository,
                            onOpenDetail = { type, id ->
                                backStack.add(AppRoute.Detail(type, id))
                            },
                            onOpenGenreBrowse = { addonId, addonName, catalog, genre ->
                                backStack.add(AppRoute.CatalogBrowse(addonId, addonName, catalog, genre))
                            }
                        )
                        MainTab.LIBRARY -> LibraryScreen(
                            repository = repository,
                            onOpenDetail = { type, id ->
                                backStack.add(AppRoute.Detail(type, id))
                            }
                        )
                        MainTab.SETTINGS -> SettingsScreen(repository = repository)
                    }
                }
            }
        }

        is AppRoute.CatalogBrowse -> {
            CatalogBrowseScreen(
                repository = repository,
                addonId = currentRoute.addonId,
                addonName = currentRoute.addonName,
                catalog = currentRoute.catalog,
                initialGenre = currentRoute.initialGenre,
                onBack = { backStack.removeAt(backStack.lastIndex) },
                onOpenDetail = { type, id ->
                    backStack.add(AppRoute.Detail(type, id))
                }
            )
        }

        is AppRoute.Detail -> {
            DetailScreen(
                repository = repository,
                type = currentRoute.type,
                metaId = currentRoute.id,
                autoOpenSources = currentRoute.autoOpenSources,
                onBack = { backStack.removeAt(backStack.lastIndex) }
            )
        }
    }
}
