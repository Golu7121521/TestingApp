package com.streambox.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Media
import com.streambox.app.data.Progress
import com.streambox.app.data.UserData
import com.streambox.app.ui.Message
import com.streambox.app.ui.PosterGrid
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(app: StreamBoxApp, data: UserData, open: (Media) -> Unit, play: (Progress) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Watchlist", "Favorites", "History").forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> if (data.watchlist.isEmpty()) Message("Your watchlist is empty.") else PosterGrid(data.watchlist, open)
            1 -> if (data.favorites.isEmpty()) Message("You have no favorites yet.") else PosterGrid(data.favorites, open)
            else -> if (data.history.isEmpty()) {
                Message("Videos you have not finished appear here.")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(data.history, key = { it.videoKey }) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.label) },
                            supportingContent = {
                                val fraction = if (entry.durationMs > 0) entry.positionMs.toFloat() / entry.durationMs else 0f
                                LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) })
                            },
                            modifier = Modifier.clickable { play(entry) }
                        )
                    }
                    item {
                        TextButton(onClick = { app.scope.launch { app.store.clearHistory() } }) { Text("Clear history") }
                    }
                }
            }
        }
    }
}
