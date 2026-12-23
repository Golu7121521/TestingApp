package com.stremio.client.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.stremio.client.data.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

/** Ordered title lists. Entry: addonBaseUrl, type, id, name, poster */
object History {
    fun read(c: Context, key: String): List<List<String>> =
        c.getSharedPreferences("history", 0).getString(key, "").orEmpty().split("\n").map { it.split("\t") }.filter { it.size == 5 }

    fun add(c: Context, key: String, entry: List<String>) {
        val list = (listOf(entry) + read(c, key).filter { it[2] != entry[2] }).take(20)
        c.getSharedPreferences("history", 0).edit().putString(key, list.joinToString("\n") { it.joinToString("\t") }).apply()
    }
}

private suspend fun tmdb(path: String): JSONObject? = withContext(Dispatchers.IO) {
    runCatching {
        val join = if ('?' in path) "&" else "?"
        val url = "https://api.themoviedb.org/3/$path${join}api_key=bda15b72d8122a53b19ef34ab5f04523"
        NetworkModule.okHttpClient.newCall(Request.Builder().url(url).build()).execute().use { JSONObject(it.body!!.string()) }
    }.getOrNull()
}

private fun JSONObject?.list(name: String): List<JSONObject> {
    val a = this?.optJSONArray(name) ?: return emptyList()
    return List(a.length()) { a.getJSONObject(it) }
}

private fun image(path: String) = "https://image.tmdb.org/t/p/w342$path"

/** A TMDB movie list. Tapping resolves the IMDb id so that addons can find links. */
@Composable
fun TmdbShelf(title: String, path: String, ranked: Boolean, onOpen: (String) -> Unit) {
    var movies by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(path) { if (movies.isEmpty()) movies = tmdb(path).list("results").take(if (ranked) 10 else 20) }
    if (movies.isEmpty()) return
    Column {
        SectionHeader(title, Modifier.padding(start = 16.dp, bottom = 10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(movies.size) { i ->
                val m = movies[i]
                Row(verticalAlignment = Alignment.Bottom) {
                    if (ranked) Text("${i + 1}", fontSize = 76.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    PosterCard(m.optString("title"), image(m.optString("poster_path")), m.optString("release_date").take(4), null, modifier = Modifier.width(116.dp)) {
                        scope.launch {
                            val id = tmdb("movie/${m.optInt("id")}/external_ids")?.optString("imdb_id").orEmpty()
                            if (id.startsWith("tt")) onOpen(id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CastSection(id: String, type: String) {
    var info by remember(id) { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(id) {
        val kind = if (type == "series") "tv" else "movie"
        val tmdbId = if (id.startsWith("tt")) tmdb("find/$id?external_source=imdb_id").list("${kind}_results").firstOrNull()?.optInt("id")
        else id.removePrefix("tmdb:").toIntOrNull()
        if (tmdbId != null) info = tmdb("$kind/$tmdbId?append_to_response=credits")
    }
    val data = info ?: return
    val credits = data.optJSONObject("credits")
    Column(Modifier.padding(vertical = 8.dp)) {
        val facts = listOfNotNull(
            data.optInt("runtime").takeIf { it > 0 }?.let { "$it min" },
            data.optString("status").takeIf { it.isNotBlank() },
            credits.list("crew").firstOrNull { it.optString("job") == "Director" }?.let { "Director: ${it.optString("name")}" }
        )
        Text(facts.joinToString("  •  "), Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionHeader("Cast", Modifier.padding(16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(credits.list("cast").take(15)) { p ->
                Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(image(p.optString("profile_path")), null, Modifier.size(76.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text(p.optString("name"), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.optString("character"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
