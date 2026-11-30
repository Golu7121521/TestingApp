package com.advanced.filemanager.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.advanced.filemanager.filesystem.ConflictAction
import com.advanced.filemanager.filesystem.ConflictDecision
import com.advanced.filemanager.filesystem.Storage
import com.advanced.filemanager.presentation.archive.ArchiveScreen
import com.advanced.filemanager.presentation.archive.ArchiveViewModel
import com.advanced.filemanager.presentation.components.ConflictDialog
import com.advanced.filemanager.presentation.editor.EditorScreen
import com.advanced.filemanager.presentation.editor.EditorViewModel
import com.advanced.filemanager.presentation.home.FavoritesScreen
import com.advanced.filemanager.presentation.home.HomeScreen
import com.advanced.filemanager.presentation.home.RecentsScreen
import com.advanced.filemanager.presentation.operations.OperationsScreen
import com.advanced.filemanager.presentation.search.SearchScreen
import com.advanced.filemanager.presentation.settings.SettingsScreen
import com.advanced.filemanager.presentation.viewer.ViewerScreen
import java.io.File

@Composable
fun AppRoot(vm: MainViewModel, hasAccess: Boolean, onRequestAccess: () -> Unit) {
    val snack = remember { SnackbarHostState() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val conflict by vm.conflict.collectAsStateWithLifecycle()
    var skipPermission by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.events.collect { snack.showSnackbar(it) } }

    val route = vm.stack.last()
    BackHandler(enabled = vm.stack.size > 1) { vm.back() }

    Box(Modifier.fillMaxSize()) {
        when (route) {
            Route.Home ->
                if (!hasAccess && !skipPermission) PermissionScreen(onRequestAccess) { skipPermission = true }
                else HomeScreen(vm)
            Route.Settings -> SettingsScreen(vm)
            Route.Operations -> OperationsScreen(vm)
            Route.Recents -> RecentsScreen(vm)
            Route.Favorites -> FavoritesScreen(vm)
            is Route.Search -> SearchScreen(
                route = route,
                defaultRoot = vm.panels.value[vm.active.value].dir,
                onBack = { vm.back() },
                onOpen = { f ->
                    if (f.isDirectory) { vm.navigate(vm.active.value, f); vm.back() } else vm.openFile(f)
                },
                onShowInFolder = { f ->
                    val parent = f.absoluteFile.parentFile
                    if (parent != null) { vm.navigate(vm.active.value, parent); vm.back() }
                }
            )
            is Route.Editor -> {
                val evm: EditorViewModel = viewModel(key = "editor:${route.path}")
                EditorScreen(route.path, evm, settings) { vm.back() }
            }
            is Route.Viewer -> ViewerScreen(route.path, vm)
            is Route.Archive -> {
                val avm: ArchiveViewModel = viewModel(key = "archive:${route.path}")
                ArchiveScreen(route.path, vm, avm)
            }
        }
        SnackbarHost(
            snack,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp)
        )
    }

    conflict?.let { req ->
        ConflictDialog(req) { d: ConflictDecision -> req.deferred.complete(d) }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit, onSkip: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary)
        Text("Storage access required", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        Text(
            "To browse and manage files on your device, this app needs access to all files. " +
                "Tap the button below, then enable \"Allow access to manage all files\" for Advanced File Manager in Android settings. " +
                "Without it, Android only lets the app see its own private folders.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        Button(onClick = onGrant) { Text("Grant access") }
        TextButton(onClick = onSkip) { Text("Continue with limited access") }
    }
}
