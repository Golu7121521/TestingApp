package com.premiumnotes.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.grid.StaggeredGridCells
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.premiumnotes.app.R
import com.premiumnotes.app.ui.components.EmptyState
import com.premiumnotes.app.domain.model.LayoutMode
import com.premiumnotes.app.domain.model.Note
import com.premiumnotes.app.domain.model.SortOrder
import com.premiumnotes.app.navigation.Route
import com.premiumnotes.app.ui.components.NoteCard
import com.premiumnotes.app.viewmodels.NotesViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(nav: NavHostController, vm: NotesViewModel = viewModel()) {
    val notes by vm.activeNotes.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val layout by vm.layoutMode.collectAsStateWithLifecycle()
    val query by vm.searchQuery.collectAsStateWithLifecycle()

    var searching by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val pinned = notes.filter { it.isPinned }
    val recent = notes.filterNot { it.isPinned }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerItem(R.string.nav_home, Icons.Filled.Menu, selected = true) { scope.launch { drawerState.close() } }
                DrawerItem(R.string.nav_reminders, Icons.Filled.NotificationsActive) {
                    nav.navigate(Route.REMINDERS)
                }
                DrawerItem(R.string.nav_calendar, Icons.Filled.DateRange) { nav.navigate(Route.CALENDAR) }
                DrawerItem(R.string.nav_categories, Icons.Filled.Category) { nav.navigate(Route.CATEGORIES) }
                DrawerItem(R.string.nav_archive, Icons.Filled.Archive) { nav.navigate(Route.ARCHIVE) }
                DrawerItem(R.string.nav_trash, Icons.Filled.DeleteOutline) { nav.navigate(Route.TRASH) }
                DrawerItem(R.string.nav_settings, Icons.Filled.Settings) { nav.navigate(Route.SETTINGS) }
            }
        }
    ) {
        Scaffold(
            topBar = {
                if (searching) {
                    TextField(
                        value = query,
                        onValueChange = vm::onSearchChange,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        shape = MaterialTheme.shapes.large
                    )
                } else {
                    TopAppBar(
                        title = { Text(stringResource(R.string.home_title)) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                            }
                        },
                        actions = {
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                            }
                            IconButton(onClick = { vm.setLayoutMode(if (layout == LayoutMode.GRID) LayoutMode.LIST else LayoutMode.GRID) }) {
                                Icon(
                                    imageVector = if (layout == LayoutMode.GRID) Icons.Filled.ViewModule else Icons.AutoMirrored.Filled.ViewList,
                                    contentDescription = stringResource(R.string.action_layout_toggle)
                                )
                            }
                            IconButton(onClick = { sortMenuOpen = true }) {
                                Icon(Icons.Filled.Sort, contentDescription = stringResource(R.string.action_sort))
                            }
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.sort_newest)) }, onClick = {
                                    vm.setSortOrder(SortOrder.NEWEST); sortMenuOpen = false
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.sort_oldest)) }, onClick = {
                                    vm.setSortOrder(SortOrder.OLDEST); sortMenuOpen = false
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.sort_alphabetical)) }, onClick = {
                                    vm.setSortOrder(SortOrder.ALPHABETICAL); sortMenuOpen = false
                                })
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                }
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { nav.navigate(Route.editor()) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.fab_new_note_description))
                }
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (categories.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories, key = { it.id }) { category ->
                            FilterChip(
                                selected = false,
                                onClick = { nav.navigate(Route.category(category.id)) },
                                label = { Text(category.name) }
                            )
                        }
                    }
                }

                if (notes.isEmpty()) {
                    EmptyState(
                        title = stringResource(if (query.isBlank()) R.string.empty_notes_title else R.string.empty_search_title),
                        body = stringResource(if (query.isBlank()) R.string.empty_notes_body else R.string.empty_search_body)
                    )
                } else if (layout == LayoutMode.GRID) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(160.dp),
                        contentPadding = PaddingValues(12.dp),
                        verticalItemSpacing = 12.dp,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (pinned.isNotEmpty()) {
                            item(span = { StaggeredGridItemSpan.FullLine }) {
                                SectionHeader(R.string.section_pinned)
                            }
                            gridItems(pinned, key = { it.id }) { note -> NoteItem(note, nav, vm) }
                        }
                        if (recent.isNotEmpty()) {
                            item(span = { StaggeredGridItemSpan.FullLine }) {
                                SectionHeader(R.string.section_recent)
                            }
                            gridItems(recent, key = { it.id }) { note -> NoteItem(note, nav, vm) }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (pinned.isNotEmpty()) {
                            item { SectionHeader(R.string.section_pinned) }
                            items(pinned, key = { it.id }) { note -> NoteItem(note, nav, vm) }
                        }
                        if (recent.isNotEmpty()) {
                            item { SectionHeader(R.string.section_recent) }
                            items(recent, key = { it.id }) { note -> NoteItem(note, nav, vm) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun NoteItem(note: Note, nav: NavHostController, vm: NotesViewModel) {
    NoteCard(
        note = note,
        onClick = { nav.navigate(Route.note(note.id)) },
        onLongClick = { vm.togglePinned(note) }
    )
}

@Composable
private fun DrawerItem(
    labelRes: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(stringResource(labelRes)) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
