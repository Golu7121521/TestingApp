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

