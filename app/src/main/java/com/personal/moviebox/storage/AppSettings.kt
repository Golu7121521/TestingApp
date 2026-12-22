package com.personal.moviebox.storage

import android.content.Context

object AppSettings {
    private const val PREF_NAME = "moviebox_app_settings"
    private const val KEY_ALLOW_P2P = "allow_p2p_torrent_stream"
    private const val KEY_REPO_URL = "plugin_repository_url"

    fun isP2pEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ALLOW_P2P, false)
    }

    fun setP2pEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALLOW_P2P, enabled)
            .apply()
    }

    fun getRepoUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_REPO_URL, "") ?: ""
    }

    fun setRepoUrl(context: Context, url: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REPO_URL, url.trim())
            .apply()
    }
}
