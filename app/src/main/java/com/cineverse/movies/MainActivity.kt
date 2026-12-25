package com.cineverse.movies

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cineverse.movies.di.AppContainer
import com.cineverse.movies.ui.components.CineVerseBottomNavBar
import com.cineverse.movies.ui.navigation.CineVerseNavHost
import com.cineverse.movies.ui.navigation.Screen
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineVerseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val appContainer = (application as CineVerseApplication).container
        setContent {
            CineVerseTheme {
                CineVerseRoot(appContainer = appContainer)
            }
        }
    }
}

@Composable
private fun CineVerseRoot(appContainer: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(
        Screen.Home.route,
        Screen.Movies.route,
        Screen.TvShows.route,
        Screen.Favorites.route
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CineBlack,
        bottomBar = {
            if (showBottomBar) {
                CineVerseBottomNavBar(
                    currentRoute = currentRoute ?: Screen.Home.route,
                    onSelectTab = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            CineVerseNavHost(
                navController = navController,
                appContainer = appContainer,
                bottomBarPadding = innerPadding.calculateBottomPadding()
            )
        }
    }
}
