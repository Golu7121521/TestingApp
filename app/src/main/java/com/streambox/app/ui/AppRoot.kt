package com.streambox.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.streambox.app.BuildConfig
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Media
import com.streambox.app.data.Progress
import com.streambox.app.ui.screens.AddonsScreen
import com.streambox.app.ui.screens.BrowseScreen
import com.streambox.app.ui.screens.DetailsScreen
import com.streambox.app.ui.screens.HomeScreen
import com.streambox.app.ui.screens.LibraryScreen
import com.streambox.app.ui.screens.PlayerScreen
import com.streambox.app.ui.screens.SearchScreen
import com.streambox.app.ui.screens.SettingsScreen
import com.streambox.app.ui.screens.SourcesScreen

/** What the user chose to watch. [videoKey] identifies it for resume playback. */
data class SourceRequest(
    val media: Media,
    val label: String,
    val videoKey: String,
    val type: String,
    val ids: List<String>
)

private val tabs = listOf(
    Triple("home", "Home", Icons.Filled.Home),
    Triple("search", "Search", Icons.Filled.Search),
    Triple("browse", "Browse", Icons.Filled.Category),
    Triple("library", "Library", Icons.Filled.Bookmarks),
    Triple("settings", "Settings", Icons.Filled.Settings)
)

@Composable
fun AppRoot(app: StreamBoxApp) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val data by app.userData.collectAsStateWithLifecycle()
    var request by remember { mutableStateOf<SourceRequest?>(null) }
    var playing by remember { mutableStateOf<Progress?>(null) }

    val open: (Media) -> Unit = { nav.navigate("details/${it.type}/${it.id}") }
    val play: (Progress) -> Unit = { playing = it; nav.navigate("player") }
    // A function, so each destination reads the latest state when it recomposes.
    fun hasKey() = data.apiKey.isNotBlank() || BuildConfig.TMDB_API_KEY.isNotBlank()

    Scaffold(
        bottomBar = {
            if (tabs.any { it.first == route }) {
                NavigationBar {
                    tabs.forEach { (target, label, icon) ->
                        NavigationBarItem(
                            selected = route == target,
                            onClick = {
                                nav.navigate(target) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        // The player draws edge to edge; every other screen stays inside the system bars.
        val frame = if (route == "player") Modifier.fillMaxSize()
        else Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        Box(frame) {
            NavHost(nav, startDestination = "home") {
                composable("home") {
                    if (hasKey()) HomeScreen(app, data.history, open, play) else MissingKey { nav.navigate("settings") }
                }
                composable("search") {
                    if (hasKey()) SearchScreen(app, open) else MissingKey { nav.navigate("settings") }
                }
                composable("browse") {
                    if (hasKey()) BrowseScreen(app, open) else MissingKey { nav.navigate("settings") }
                }
                composable("library") { LibraryScreen(app, data, open, play) }
                composable("settings") { SettingsScreen(app, data) { nav.navigate("addons") } }
                composable("addons") { AddonsScreen(app, data) { nav.popBackStack() } }
                composable(
                    "details/{type}/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.IntType })
                ) { back ->
                    DetailsScreen(
                        app = app,
                        data = data,
                        type = back.arguments?.getString("type") ?: "movie",
                        id = back.arguments?.getInt("id") ?: 0,
                        onBack = { nav.popBackStack() },
                        onWatch = { request = it; nav.navigate("sources") }
                    )
                }
                composable("sources") {
                    val current = request
                    if (current == null) {
                        Message("Nothing selected.", action = "Go back") { nav.popBackStack() }
                    } else {
                        SourcesScreen(app, data, current, { nav.popBackStack() }, { nav.navigate("addons") }, play)
                    }
                }
                composable("player") {
                    val current = playing
                    if (current == null) {
                        Message("Nothing to play.", action = "Go back") { nav.popBackStack() }
                    } else {
                        PlayerScreen(app, current) { nav.popBackStack() }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingKey(onOpenSettings: () -> Unit) {
    Message("Add your TMDB API key to load movies and TV shows.", action = "Open Settings", onAction = onOpenSettings)
}
