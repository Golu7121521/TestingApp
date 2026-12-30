package com.stremio.client.ui.components

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Ordered title lists & recent search queries. Entry: addonBaseUrl, type, id, name, poster */
object History {
    fun read(c: Context, key: String): List<List<String>> =
        c.getSharedPreferences("history", 0)
            .getString(key, "").orEmpty()
            .split("\n")
            .map { it.split("\t") }
            .filter { it.size == 5 && it[2].isNotBlank() }

    fun add(c: Context, key: String, entry: List<String>) {
        if (entry.size < 5 || entry[2].isBlank()) return
        val list = (listOf(entry) + read(c, key).filter { it[2] != entry[2] }).take(20)
        c.getSharedPreferences("history", 0)
            .edit()
            .putString(key, list.joinToString("\n") { it.joinToString("\t") })
            .apply()
    }

    fun readStrings(c: Context, key: String): List<String> =
        c.getSharedPreferences("history", 0)
            .getString(key, "").orEmpty()
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

    fun addString(c: Context, key: String, value: String, maxItems: Int = 12) {
        val cleaned = value.trim()
        if (cleaned.isBlank()) return
        val updated = (listOf(cleaned) + readStrings(c, key).filterNot { it.equals(cleaned, ignoreCase = true) }).take(maxItems)
        c.getSharedPreferences("history", 0)
            .edit()
            .putString(key, updated.joinToString("\n"))
            .apply()
    }

    fun removeString(c: Context, key: String, value: String) {
        val updated = readStrings(c, key).filterNot { it.equals(value, ignoreCase = true) }
        c.getSharedPreferences("history", 0)
            .edit()
            .putString(key, updated.joinToString("\n"))
            .apply()
    }

    fun clear(c: Context, key: String) {
        c.getSharedPreferences("history", 0).edit().remove(key).apply()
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
