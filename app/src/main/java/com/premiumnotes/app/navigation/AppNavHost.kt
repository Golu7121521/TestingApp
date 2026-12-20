package com.premiumnotes.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.premiumnotes.app.ui.screens.ArchiveScreen
import com.premiumnotes.app.ui.screens.CalendarScreen
import com.premiumnotes.app.ui.screens.CategoriesScreen
import com.premiumnotes.app.ui.screens.CategoryNotesScreen
import com.premiumnotes.app.ui.screens.HomeScreen
import com.premiumnotes.app.ui.screens.NoteDetailsScreen
import com.premiumnotes.app.ui.screens.NoteEditorScreen
import com.premiumnotes.app.ui.screens.RemindersScreen
import com.premiumnotes.app.ui.screens.SettingsScreen
import com.premiumnotes.app.ui.screens.SplashScreen
import com.premiumnotes.app.ui.screens.TrashScreen

@Composable
fun AppNavHost(initialNoteId: Long?) {
    val nav = rememberNavController()
    // Notification tap opens the note directly; otherwise show the splash first.
    val start = if (initialNoteId != null) Route.note(initialNoteId) else Route.SPLASH

    NavHost(navController = nav, startDestination = start) {
        composable(Route.SPLASH) {
            SplashScreen(onFinished = {
                nav.navigate(Route.HOME) { popUpTo(Route.SPLASH) { inclusive = true } }
            })
        }
        composable(Route.HOME) { HomeScreen(nav) }
        composable(Route.ARCHIVE) { ArchiveScreen(nav) }
        composable(Route.TRASH) { TrashScreen(nav) }
        composable(Route.REMINDERS) { RemindersScreen(nav) }
        composable(Route.CALENDAR) { CalendarScreen(nav) }
        composable(Route.CATEGORIES) { CategoriesScreen(nav) }
        composable(Route.SETTINGS) { SettingsScreen(nav) }
        composable(
            route = Route.EDITOR_TEMPLATE,
            arguments = listOf(navArgument("noteId") {
                type = NavType.LongType
                defaultValue = -1L
            })
        ) { entry ->
            val id = entry.arguments?.getLong("noteId")?.takeIf { it > 0 }
            NoteEditorScreen(nav, noteId = id)
        }
        composable(
            route = Route.CATEGORY_TEMPLATE,
            arguments = listOf(navArgument("categoryId") { type = NavType.LongType })
        ) { entry ->
            CategoryNotesScreen(nav, entry.arguments?.getLong("categoryId") ?: -1L)
        }
        composable(
            route = Route.NOTE_TEMPLATE,
            arguments = listOf(navArgument("noteId") { type = NavType.LongType })
        ) { entry ->
            NoteDetailsScreen(nav, entry.arguments?.getLong("noteId") ?: -1L)
        }
    }
}
