package com.cinestream.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.browse.CatalogBrowseScreen
import com.cinestream.app.ui.detail.DetailScreen
import com.cinestream.app.ui.detail.DetailViewModel
import com.cinestream.app.ui.home.HomeScreen
import com.cinestream.app.ui.home.HomeViewModel
import com.cinestream.app.ui.library.LibraryScreen
import com.cinestream.app.ui.player.PlayerActivity
import com.cinestream.app.ui.search.SearchScreen
import com.cinestream.app.ui.search.SearchViewModel
import com.cinestream.app.ui.settings.SettingsScreen
import com.cinestream.app.ui.settings.SettingsViewModel
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme

private sealed class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : TopTab("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home)
    data object Search : TopTab("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search)
    data object Library : TopTab("library", "Library", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary)
    data object Settings : TopTab("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private val TOP_TABS = listOf(TopTab.Home, TopTab.Search, TopTab.Library, TopTab.Settings)

class MainActivity : ComponentActivity() {
    private var requestedTab by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        Downloads.resumeServiceIfPending()
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        requestedTab = intent?.getStringExtra("open_tab")

        val app = application as CineStreamApp
        setContent {
            CineStreamTheme {
                CineStreamRoot(
                    container = app.container,
                    requestedTab = requestedTab,
                    onConsumedTabRequest = { requestedTab = null },
                    onLaunchPlayer = { payloadId ->
                        PlayerActivity.launch(this@MainActivity, payloadId)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("open_tab")?.let { requestedTab = it }
    }
}

@Composable
private fun CineStreamRoot(
    container: AppContainer,
    requestedTab: String?,
    onConsumedTabRequest: () -> Unit,
    onLaunchPlayer: (Long) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TOP_TABS.any { it.route == currentRoute }

    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val activeDownloadCount = remember(downloads) { downloads.count { it.isActive } }

    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    LaunchedEffect(requestedTab) {
        if (requestedTab == TopTab.Library.route) {
            navController.navigate(TopTab.Library.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onConsumedTabRequest()
        }
    }

    fun navigateToDetail(type: String, id: String, addonUrl: String? = null) {
        val encodedId = Uri.encode(id)
        val encodedAddon = Uri.encode(addonUrl.orEmpty())
        navController.navigate("detail/$type/$encodedId?addon=$encodedAddon")
    }

    fun resumeHistoryItem(item: WatchHistoryItem) {
        navigateToDetail(item.type, item.metaId, null)
    }

    Scaffold(
        containerColor = CineColors.ObsidianBg,
        bottomBar = {
            if (showBottomBar) {
                CinemaBottomBar(
                    currentRoute = currentRoute,
                    activeDownloadCount = activeDownloadCount,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
        ) {
            NavHost(
                navController = navController,
                startDestination = TopTab.Home.route
            ) {
                composable(TopTab.Home.route) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenDetail = { type, id, addonUrl -> navigateToDetail(type, id, addonUrl) },
                        onOpenCatalogBrowse = { addonUrl, type, catalogId, title, genre ->
                            val u = Uri.encode(addonUrl)
                            val t = Uri.encode(title)
                            val g = Uri.encode(genre.orEmpty())
                            navController.navigate("browse/$type/$catalogId?addon=$u&title=$t&genre=$g")
                        },
                        onResumeHistory = ::resumeHistoryItem
                    )
                }

                composable(TopTab.Search.route) {
                    SearchScreen(
                        viewModel = searchViewModel,
                        onOpenDetail = { type, id -> navigateToDetail(type, id, null) }
                    )
                }

                composable(TopTab.Library.route) {
                    LibraryScreen(
                        container = container,
                        onOpenDetail = { type, id -> navigateToDetail(type, id, null) },
                        onResumeHistory = ::resumeHistoryItem
                    )
                }

                composable(TopTab.Settings.route) {
                    SettingsScreen(viewModel = settingsViewModel)
                }

                composable(
                    route = "detail/{type}/{id}?addon={addon}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("id") { type = NavType.StringType },
                        navArgument("addon") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val type = entry.arguments?.getString("type") ?: "movie"
                    val id = entry.arguments?.getString("id") ?: ""
                    val addon = entry.arguments?.getString("addon")?.takeIf { it.isNotBlank() }
                    val detailViewModel: DetailViewModel = viewModel(
                        key = "detail_${type}_$id",
                        factory = DetailViewModel.Factory(container, type, id, addon)
                    )
                    DetailScreen(
                        viewModel = detailViewModel,
                        onBack = { navController.popBackStack() },
                        onLaunchPlayer = onLaunchPlayer
                    )
                }

                composable(
                    route = "browse/{type}/{catalogId}?addon={addon}&title={title}&genre={genre}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("catalogId") { type = NavType.StringType },
                        navArgument("addon") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = "Catalog"
                        },
                        navArgument("genre") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val type = entry.arguments?.getString("type") ?: "movie"
                    val catalogId = entry.arguments?.getString("catalogId") ?: "top"
                    val addonUrl = entry.arguments?.getString("addon") ?: ""
                    val title = entry.arguments?.getString("title") ?: "Catalog"
                    val genre = entry.arguments?.getString("genre")?.takeIf { it.isNotBlank() }
                    CatalogBrowseScreen(
                        container = container,
                        addonManifestUrl = addonUrl,
                        type = type,
                        catalogId = catalogId,
                        title = title,
                        initialGenre = genre,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { dType, dId, dAddon -> navigateToDetail(dType, dId, dAddon) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaBottomBar(
    currentRoute: String?,
    activeDownloadCount: Int,
    onSelectTab: (TopTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0D16).copy(alpha = 0.97f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(CineColors.GlassBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TOP_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint by animateColorAsState(
                    targetValue = if (selected) Color.White else CineColors.TextMuted,
                    label = "tabTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) CineColors.Accent.copy(alpha = 0.18f) else Color.Transparent,
                    label = "tabPill"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) CineColors.AccentBright else tint,
                            modifier = Modifier.size(22.dp)
                        )
                        if (tab == TopTab.Library && activeDownloadCount > 0) {
                            Surface(
                                color = CineColors.SkyAccent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-2).dp)
                                    .size(16.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (activeDownloadCount > 9) "9+" else activeDownloadCount.toString(),
                                        color = Color.Black,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
