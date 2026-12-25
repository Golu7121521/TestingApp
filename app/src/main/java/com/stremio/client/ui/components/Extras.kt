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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
            val h by t.animateFloat(
                initialValue = 6f,
                targetValue = 20f,
                animationSpec = infiniteRepeatable(tween(340 + i * 85), RepeatMode.Reverse),
                label = "bar$i"
            )
            Box(
                Modifier
                    .width(3.5.dp)
                    .height(h.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimary)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Finding stream…",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}
