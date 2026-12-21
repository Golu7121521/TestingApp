package com.premiumnotes.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.premiumnotes.app.R
import com.premiumnotes.app.screens.ArchiveScreen
import com.premiumnotes.app.screens.CalendarScreen
import com.premiumnotes.app.screens.CategoriesScreen
import com.premiumnotes.app.screens.HomeScreen
import com.premiumnotes.app.screens.NoteDetailsScreen
import com.premiumnotes.app.screens.NoteEditorScreen
import com.premiumnotes.app.screens.RemindersScreen
import com.premiumnotes.app.screens.SettingsScreen
import com.premiumnotes.app.screens.SplashScreen
import com.premiumnotes.app.screens.TrashScreen
import com.premiumnotes.app.viewmodels.NotesViewModel
import com.premiumnotes.app.viewmodels.RemindersViewModel
import com.premiumnotes.app.viewmodels.SettingsViewModel

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val REMINDERS = "reminders"
    const val CALENDAR = "calendar"
    const val CATEGORIES = "categories"
    const val CREATE_NOTE = "create_note"
    const val EDIT_NOTE = "edit_note/{noteId}"
    const val NOTE_DETAILS = "note_details/{noteId}"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val SETTINGS = "settings"

    fun editNote(noteId: Long) = "edit_note/$noteId"
    fun noteDetails(noteId: Long) = "note_details/$noteId"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val iconRes: Int
)

@Composable
fun PremiumNotesAppRoot(
    notesViewModel: NotesViewModel,
    remindersViewModel: RemindersViewModel,
    settingsViewModel: SettingsViewModel,
    initialNoteId: Long? = null
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val bottomItems = listOf(
        BottomNavItem(Routes.HOME, "Notes", R.drawable.ic_home),
        BottomNavItem(Routes.REMINDERS, "Reminders", R.drawable.ic_reminder),
        BottomNavItem(Routes.CALENDAR, "Calendar", R.drawable.ic_calendar),
        BottomNavItem(Routes.CATEGORIES, "Folders", R.drawable.ic_folder)
    )
    val showBottomBar = currentRoute in bottomItems.map { it.route }

    LaunchedEffect(initialNoteId) {
        if (initialNoteId != null && initialNoteId > 0L) {
            navController.navigate(Routes.noteDetails(initialNoteId))
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(item.iconRes),
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.SPLASH) {
                SplashScreen(
                    onFinished = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = notesViewModel,
                    onCreateNote = { navController.navigate(Routes.CREATE_NOTE) },
                    onOpenNote = { id -> navController.navigate(Routes.noteDetails(id)) },
                    onOpenArchive = { navController.navigate(Routes.ARCHIVE) },
                    onOpenTrash = { navController.navigate(Routes.TRASH) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.CREATE_NOTE) {
                NoteEditorScreen(
                    noteId = null,
                    notesViewModel = notesViewModel,
                    remindersViewModel = remindersViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.EDIT_NOTE,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("noteId") ?: 0L
                NoteEditorScreen(
                    noteId = id,
                    notesViewModel = notesViewModel,
                    remindersViewModel = remindersViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.NOTE_DETAILS,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("noteId") ?: 0L
                NoteDetailsScreen(
                    noteId = id,
                    notesViewModel = notesViewModel,
                    remindersViewModel = remindersViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onEditNote = { editId -> navController.navigate(Routes.editNote(editId)) }
                )
            }
            composable(Routes.REMINDERS) {
                RemindersScreen(
                    viewModel = remindersViewModel,
                    onOpenNote = { id -> navController.navigate(Routes.noteDetails(id)) }
                )
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(
                    viewModel = remindersViewModel,
                    onOpenNote = { id -> navController.navigate(Routes.noteDetails(id)) }
                )
            }
            composable(Routes.CATEGORIES) {
                CategoriesScreen(viewModel = notesViewModel)
            }
            composable(Routes.ARCHIVE) {
                ArchiveScreen(
                    viewModel = notesViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { id -> navController.navigate(Routes.noteDetails(id)) }
                )
            }
            composable(Routes.TRASH) {
                TrashScreen(
                    viewModel = notesViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
