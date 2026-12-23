package com.stremio.client.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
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
                },
                onOpenAddons = { navController.navigate("addons") },
                onOpenSettings = { navController.navigate("settings") }
            )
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
                addonBaseUrl = addonBaseUrl,
                type = type,
                metaId = metaId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onPlayStream = { streamUrl, title, fileIdx ->
                    val idx = fileIdx ?: -1
                    val route = "player/${Uri.encode(streamUrl)}/${Uri.encode(title)}/$idx"
                    navController.navigate(route)
                }
            )
        }

        composable(
            route = "player/{streamUrl}/{title}/{fileIdx}",
            arguments = listOf(
                navArgument("streamUrl") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType },
                navArgument("fileIdx") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val streamUrl = Uri.decode(backStackEntry.arguments?.getString("streamUrl").orEmpty())
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val rawIdx = backStackEntry.arguments?.getInt("fileIdx") ?: -1
            val fileIdx = if (rawIdx >= 0) rawIdx else null

            PlayerScreen(
                streamUrl = streamUrl,
                title = title,
                fileIdx = fileIdx,
                onBack = { navController.popBackStack() }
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
                onBack = { navController.popBackStack() }
            )
        }
    }
}
