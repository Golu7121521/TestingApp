package com.offlinemusic.player.data

import android.content.Context

class FavoritesManager(context: Context) {
    private val prefs = context.getSharedPreferences("pulseplay_favorites", Context.MODE_PRIVATE)
    private val key = "favorite_song_ids"

    fun getFavoriteIds(): Set<Long> {
        val raw = prefs.getStringSet(key, emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun isFavorite(songId: Long): Boolean {
        return getFavoriteIds().contains(songId)
    }

    fun toggleFavorite(songId: Long): Boolean {
        val current = getFavoriteIds().toMutableSet()
        val added = if (current.contains(songId)) {
            current.remove(songId)
            false
        } else {
            current.add(songId)
            true
        }
        prefs.edit().putStringSet(key, current.map { it.toString() }.toSet()).apply()
        return added
    }
}
