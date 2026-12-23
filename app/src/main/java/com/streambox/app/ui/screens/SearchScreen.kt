package com.streambox.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Media
import com.streambox.app.ui.Loader
import com.streambox.app.ui.Message
import com.streambox.app.ui.PosterGrid
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(app: StreamBoxApp, open: (Media) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search movies and TV shows") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        val term = query.trim()
        if (term.length < 2) {
            Message("Type at least two characters to search.")
        } else {
            Loader(key = term, block = {
                delay(350) // debounce while typing
                app.tmdb.search(term).results
                    .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                    .map { it.toMedia("movie") }
                    .distinctBy { it.key }
            }) { results ->
                if (results.isEmpty()) Message("No results for \"$term\".") else PosterGrid(results, open)
            }
        }
    }
}
