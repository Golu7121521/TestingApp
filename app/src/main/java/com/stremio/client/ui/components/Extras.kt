package com.stremio.client.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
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

private fun image(path: String, size: String = "w342") = "https://image.tmdb.org/t/p/$size$path"

private fun JSONObject.name() = optString("title").ifBlank { optString("name") }

/** Finds the IMDb id so that addons can find links, then opens the title. */
private suspend fun openTmdb(m: JSONObject, kind: String, onOpen: (String, String) -> Unit) {
    val id = tmdb("$kind/${m.optInt("id")}/external_ids")?.optString("imdb_id").orEmpty()
    if (id.startsWith("tt")) onOpen(if (kind == "tv") "series" else "movie", id)
}

@Composable
private fun Shelf(title: String, path: String, kind: String, onOpen: (String, String) -> Unit, wide: Boolean = false, ranked: Boolean = false) {
    var list by remember(path) { mutableStateOf<List<JSONObject>>(emptyList()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(path) { list = tmdb(path).list("results").take(if (ranked) 10 else 20) }
    if (list.isEmpty()) return
    Column {
        SectionHeader(title, Modifier.padding(start = 16.dp, bottom = 10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list.size) { i ->
                val m = list[i]
                Row(Modifier.clickable { scope.launch { openTmdb(m, kind, onOpen) } }, verticalAlignment = Alignment.Bottom) {
                    if (ranked) Text("${i + 1}", fontSize = 80.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    Column(Modifier.width(if (wide) 240.dp else 116.dp)) {
                        AsyncImage(
                            image(m.optString(if (wide) "backdrop_path" else "poster_path")), m.name(),
                            Modifier.fillMaxWidth().aspectRatio(if (wide) 16f / 9f else 2f / 3f).clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        if (wide) Text(m.name(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeFeed(onOpen: (String, String) -> Unit, extra: LazyListScope.() -> Unit) {
    var kind by rememberSaveable { mutableStateOf("movie") }
    var hero by remember(kind) { mutableStateOf<List<JSONObject>>(emptyList()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(kind) { hero = tmdb("trending/$kind/week").list("results").take(6) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(520.dp)) {
                if (hero.isNotEmpty()) {
                    var index by remember(hero) { mutableIntStateOf(0) }
                    LaunchedEffect(hero, index) { delay(5000); index = (index + 1) % hero.size }
                    val m = hero[index]
                    Crossfade(m, label = "hero") {
                        AsyncImage(image(it.optString("poster_path"), "w780"), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.4f to Color.Transparent, 1f to MaterialTheme.colorScheme.background)))
                    Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(m.name(), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
                        Text("★ %.1f".format(m.optDouble("vote_average")), color = MaterialTheme.colorScheme.primary)
                        Button(onClick = { scope.launch { openTmdb(m, kind, onOpen) } }) { Text("▶  Watch") }
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            hero.forEachIndexed { i, h ->
                                AsyncImage(
                                    image(h.optString("poster_path")), h.name(),
                                    Modifier.size(width = 40.dp, height = 56.dp).clip(RoundedCornerShape(8.dp))
                                        .alpha(if (i == index) 1f else 0.4f).clickable { index = i },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
                Row(Modifier.statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("movie" to "Movies", "tv" to "Series").forEach { (k, label) ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(label) })
                    }
                }
            }
        }
        item {
            val recent = History.read(LocalContext.current, "recent")
            if (recent.isNotEmpty()) Column {
                SectionHeader("Continue watching", Modifier.padding(start = 16.dp, bottom = 10.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent) { e -> PosterCard(e[3], e[4], "", null, modifier = Modifier.width(100.dp)) { onOpen(e[1], e[2]) } }
                }
            }
        }
        val discover = "discover/$kind?sort_by=popularity.desc"
        item { Shelf("Top 10 today", "trending/$kind/day", kind, onOpen, ranked = true) }
        item { Shelf("Top rated", "$kind/top_rated", kind, onOpen, wide = true) }
        item { Shelf("Hindi", "$discover&with_original_language=hi", kind, onOpen) }
        item { Shelf("South Indian", "$discover&with_original_language=ta%7Cte%7Cml%7Ckn", kind, onOpen) }
        item { Shelf("Comedy", "$discover&with_genres=35", kind, onOpen, wide = true) }
        item { Shelf("Animation", "$discover&with_genres=16", kind, onOpen) }
        item { Shelf("Crime", "$discover&with_genres=80", kind, onOpen) }
        extra()
    }
}

@Composable
fun RelatedSection(id: String, type: String, onOpen: (String, String) -> Unit) {
    val kind = if (type == "series") "tv" else "movie"
    var tmdbId by remember(id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(id) {
        tmdbId = if (id.startsWith("tt")) tmdb("find/$id?external_source=imdb_id").list("${kind}_results").firstOrNull()?.optInt("id")
        else id.removePrefix("tmdb:").toIntOrNull()
    }
    tmdbId?.let {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Shelf("More like this", "$kind/$it/recommendations", kind, onOpen)
            Shelf("Similar", "$kind/$it/similar", kind, onOpen, wide = true)
        }
    }
}

/** Bouncing equaliser bars shown inside the Play button. */
@Composable
fun PlayLoading() {
    val t = rememberInfiniteTransition(label = "play")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { i ->
            val h by t.animateFloat(5f, 22f, infiniteRepeatable(tween(350 + i * 90), RepeatMode.Reverse), label = "bar")
            Box(Modifier.width(4.dp).height(h.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary))
        }
        Text("  Loading")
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
        val tagline = data.optString("tagline")
        if (tagline.isNotBlank()) Text("“$tagline”", Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.list("genres")) { AssistChip(onClick = {}, label = { Text(it.optString("name")) }) }
        }
        val more = listOf(
            "Rating" to "%.1f / 10".format(data.optDouble("vote_average")),
            "Released" to data.optString("release_date").ifBlank { data.optString("first_air_date") },
            "Language" to java.util.Locale(data.optString("original_language")).displayLanguage,
            "Studio" to data.list("production_companies").take(2).joinToString { it.optString("name") },
            "Seasons" to data.optString("number_of_seasons")
        )
        more.filter { it.second.isNotBlank() }.forEach { (k, v) -> Text("$k: $v", Modifier.padding(horizontal = 16.dp)) }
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
