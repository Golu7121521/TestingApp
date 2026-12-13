package com.offlinemusic.player.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val size: Long,
    val dateAdded: Long,
    val folder: String,
    val path: String,
    val uri: Uri
)

data class CategoryItem(
    val name: String,
    val subtitle: String,
    val songCount: Int,
    val representativeSong: Song,
    val songs: List<Song>
)

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class SortOrder(val label: String) {
    TITLE("Title (A-Z)"),
    ARTIST("Artist (A-Z)"),
    DATE_ADDED("Recently Added"),
    DURATION("Duration (Longest)")
}
