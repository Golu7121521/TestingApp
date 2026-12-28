package com.premiumott.app.core

object Constants {
    const val DEFAULT_CATALOG_ADDON_URL = "https://catalog.nuvio.tv/manifest.json"
    const val DEFAULT_STREAMING_ADDON_URL =
        "https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json"

    const val NETWORK_TIMEOUT_MS = 20_000L
    const val CONNECT_TIMEOUT_MS = 12_000L

    val POPULAR_GENRES = listOf(
        "Action",
        "Adventure",
        "Animation",
        "Comedy",
        "Crime",
        "Documentary",
        "Drama",
        "Fantasy",
        "Horror",
        "Mystery",
        "Romance",
        "Sci-Fi",
        "Thriller"
    )
}
