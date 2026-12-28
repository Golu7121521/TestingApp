package com.premiumott.app.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.premiumott.app.R

enum class BottomTab(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home),
    DISCOVER("discover", R.string.nav_discover, Icons.Rounded.Explore),
    SEARCH("search", R.string.nav_search, Icons.Rounded.Search),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.Bookmark),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

object Routes {
    const val ADDONS = "addons"
    const val DETAILS = "details/{type}/{id}?title={title}&poster={poster}"
    const val PLAYER = "player?id={id}&type={type}&title={title}&poster={poster}&backdrop={backdrop}&url={url}&epId={epId}&epTitle={epTitle}"

    fun details(type: String, id: String, title: String = "", poster: String? = null): String {
        return "details/${Uri.encode(type)}/${Uri.encode(id)}?title=${Uri.encode(title)}&poster=${Uri.encode(poster.orEmpty())}"
    }

    fun player(
        id: String,
        type: String,
        title: String,
        poster: String?,
        backdrop: String?,
        streamUrl: String,
        episodeId: String?,
        episodeTitle: String?
    ): String {
        return "player?id=${Uri.encode(id)}&type=${Uri.encode(type)}&title=${Uri.encode(title)}" +
            "&poster=${Uri.encode(poster.orEmpty())}&backdrop=${Uri.encode(backdrop.orEmpty())}" +
            "&url=${Uri.encode(streamUrl)}&epId=${Uri.encode(episodeId.orEmpty())}&epTitle=${Uri.encode(episodeTitle.orEmpty())}"
    }
}
