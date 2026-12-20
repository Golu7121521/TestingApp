package com.netspeed.tester.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.netspeed.tester.ui.screens.AboutScreen
import com.netspeed.tester.ui.screens.HistoryScreen
import com.netspeed.tester.ui.screens.HomeScreen
import com.netspeed.tester.ui.screens.IntroScreen
import com.netspeed.tester.ui.screens.SettingsScreen
import com.netspeed.tester.ui.viewmodel.HistoryViewModel
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

// Page order (left to right):  Home | History | Settings
// Home is the start page; History and Settings sit on its right side.
// Swipe from the right edge towards the left to open History, again for Settings. Swipe back to return.
private const val PAGE_HOME = 0
private const val PAGE_HISTORY = 1
private const val PAGE_SETTINGS = 2

@Composable
fun NetSpeedRoot(home: HomeViewModel, history: HistoryViewModel, settings: SettingsViewModel) {
    val nav = rememberNavController()
    val appSettings by settings.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val topGlow = if (isDark) Color(0xFF0E2257) else Color(0xFFD5E2FF)

    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(topGlow, cs.background, cs.background)))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(cs.primary.copy(alpha = if (isDark) 0.30f else 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.9f, 0f), radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f, center = Offset(size.width * 0.9f, 0f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(cs.secondary.copy(alpha = if (isDark) 0.14f else 0.10f), Color.Transparent),
                    center = Offset(0f, size.height * 0.85f), radius = size.width * 0.8f
                ),
                radius = size.width * 0.8f, center = Offset(0f, size.height * 0.85f)
            )
        }
    ) {
        if (!appSettings.loaded) {
            // wait for DataStore so the intro doesn't flash for returning users
        } else if (!appSettings.onboardingDone) {
            IntroScreen(onFinish = { settings.setOnboardingDone(true) })
        } else NavHost(
            navController = nav,
            startDestination = "main",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { slideInHorizontally(tween(300)) { it / 6 } + fadeIn(tween(300)) },
            exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(300)) },
            popExitTransition = { slideOutHorizontally(tween(250)) { it / 6 } + fadeOut(tween(200)) }
        ) {
            composable("main") {
                MainPager(home, history, settings, onOpenAbout = { nav.navigate("about") { launchSingleTop = true } })
            }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainPager(
    home: HomeViewModel, history: HistoryViewModel, settings: SettingsViewModel, onOpenAbout: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = PAGE_HOME) { 3 }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    fun goTo(page: Int) {
        scope.launch { pagerState.animateScrollToPage(page) }
    }

    BackHandler(enabled = pagerState.currentPage != PAGE_HOME) { goTo(PAGE_HOME) }

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            beyondBoundsPageCount = 2
        ) { page ->
            when (page) {
                PAGE_SETTINGS -> SettingsScreen(settings, onBack = { goTo(PAGE_HOME) }, onOpenAbout = onOpenAbout)
                PAGE_HISTORY -> HistoryScreen(history, onBack = { goTo(PAGE_HOME) })
                else -> HomeScreen(
                    home,
                    onOpenHistory = { goTo(PAGE_HISTORY) },
                    onOpenSettings = { goTo(PAGE_SETTINGS) }
                )
            }
        }
        // page indicator
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(3) { i ->
                val selected = pagerState.currentPage == i
                val w by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dot")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(CircleShape)
                        .background(if (selected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }
        }
    }
}
