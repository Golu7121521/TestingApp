package com.personal.moviebox.model

import java.io.Serializable

data class StreamSource(
    val name: String,
    val title: String,
    val url: String = "",
    val addonName: String = "",
    val headers: HashMap<String, String> = hashMapOf(),
    val quality: String = "HD",
    val language: String = "English",
    val infoHash: String = "",
    val magnetUrl: String = "",
    val fileIdx: Int = -1,
    val seeders: Int = 0,
    val isP2p: Boolean = false
) : Serializable
