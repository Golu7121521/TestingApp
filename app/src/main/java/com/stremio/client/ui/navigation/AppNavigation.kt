package com.stremio.client.ui.navigation

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import com.stremio.client.ui.components.History
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.stremio.client.ui.components.PosterCard
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stremio.client.ui.screens.AddonManagerScreen
import com.stremio.client.ui.screens.CatalogScreen
import com.stremio.client.ui.screens.DetailScreen
import com.stremio.client.ui.screens.HomeScreen
import com.stremio.client.ui.screens.PlayerScreen
import com.stremio.client.ui.screens.SettingsScreen
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun AppNavigation(viewModel: MainViewModel = viewModel()) {
    val navController = rememberNavController()

    val current = navController.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Triple("home", "Home", Icons.Default.Home),
        Triple("search", "Search", Icons.Default.Search),
        Triple("library", "Library", Icons.Default.VideoLibrary),
        Triple("settings", "Settings", Icons.Default.Settings)
    )
    fun openMeta(base: String, type: String, id: String) =
        navController.navigate("detail/${Uri.encode(base)}/${Uri.encode(type)}/${Uri.encode(id)}")

    Box(Modifier.fillMaxSize()) {
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onCatalogClick = { addonBaseUrl, type, catalogId, title ->
                    val route = "catalog/${Uri.encode(addonBaseUrl)}/${Uri.encode(type)}/${Uri.encode(catalogId)}/${Uri.encode(title)}"
                    navController.navigate(route)
                },
                onMetaClick = { addonBaseUrl, type, id ->
                    val route = "detail/${Uri.encode(addonBaseUrl)}/${Uri.encode(type)}/${Uri.encode(id)}"
                    navController.navigate(route)
                }
            )
        }

        composable("search") {
            HomeScreen(viewModel, onCatalogClick = { _, _, _, _ -> }, onMetaClick = { b, t, i -> openMeta(b, t, i) }, searchMode = true)
        }

        composable("library") {
            val saved by viewModel.library.collectAsState()
            val context = androidx.compose.ui.platform.LocalContext.current
            val sections = listOf(
                "Recently played" to History.read(context, "recent"),
                "Saved" to saved,
                "Downloaded" to History.read(context, "downloaded")
            )
            LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp)) {
                sections.forEach { (heading, list) ->
                    item {
                        Text(heading, Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
                        if (list.isEmpty()) Text("Nothing here yet.", Modifier.padding(horizontal = 16.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list) { e -> PosterCard(e[3], e[4], "", null, modifier = Modifier.width(110.dp)) { openMeta(e[0], e[1], e[2]) } }
                        }
                        if (heading == "Downloaded" && list.isNotEmpty()) androidx.compose.material3.TextButton(
                            onClick = { context.startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)) }
                        ) { Text("Open downloaded files") }
                    }
                }
            }
        }

        composable(
            route = "catalog/{addonBaseUrl}/{type}/{catalogId}/{title}",
            arguments = listOf(
                navArgument("addonBaseUrl") { type = NavType.StringType },
                navArgument("type") { type = NavType.StringType },
                navArgument("catalogId") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val addonBaseUrl = Uri.decode(backStackEntry.arguments?.getString("addonBaseUrl").orEmpty())
            val type = Uri.decode(backStackEntry.arguments?.getString("type").orEmpty())
            val catalogId = Uri.decode(backStackEntry.arguments?.getString("catalogId").orEmpty())
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())

            CatalogScreen(
                addonBaseUrl = addonBaseUrl,
                type = type,
                catalogId = catalogId,
                title = title,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onMetaClick = { baseUrl, metaType, metaId ->
                    val route = "detail/${Uri.encode(baseUrl)}/${Uri.encode(metaType)}/${Uri.encode(metaId)}"
                    navController.navigate(route)
                }
            )
        }

        composable(
            route = "detail/{addonBaseUrl}/{type}/{metaId}",
            arguments = listOf(
                navArgument("addonBaseUrl") { type = NavType.StringType },
                navArgument("type") { type = NavType.StringType },
                navArgument("metaId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val addonBaseUrl = Uri.decode(backStackEntry.arguments?.getString("addonBaseUrl").orEmpty())
            val type = Uri.decode(backStackEntry.arguments?.getString("type").orEmpty())
            val metaId = Uri.decode(backStackEntry.arguments?.getString("metaId").orEmpty())

            DetailScreen(
                onOpenMeta = { t, i -> openMeta("https://v3-cinemeta.strem.io", t, i) },
                addonBaseUrl = addonBaseUrl,
                type = type,
                metaId = metaId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onPlayStream = { streamUrl, title, fileIdx, headers ->
                    viewModel.setPlaybackRequest(
                        streamUrl = streamUrl,
                        title = title,
                        fileIdx = fileIdx,
                        headers = headers
                    )
                    navController.navigate("player")
                }
            )
        }

        composable("player") {
            val req by viewModel.playbackRequest.collectAsState()
            PlayerScreen(
                streamUrl = req.streamUrl,
                title = req.title,
                fileIdx = req.fileIdx,
                headers = req.headers,
                onBack = { navController.popBackStack() },
                viewModel = viewModel
            )
        }

        composable("addons") {
            AddonManagerScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable("settings") {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenAddons = { navController.navigate("addons") }
            )
        }
    }

    if (tabs.any { it.first == current }) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f), Color.Black)))
                .navigationBarsPadding().padding(top = 14.dp).height(52.dp)
        ) {
            tabs.forEach { (route, label, icon) ->
                val tint = if (route == current) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f)
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable {
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    Text(label, color = tint, fontSize = 11.sp)
                }
            }
        }
    }
    }
}
