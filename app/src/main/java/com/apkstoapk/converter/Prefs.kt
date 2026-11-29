package com.apkstoapk.converter

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(c: Context) {
        sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    private fun b(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun setB(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()

    var signEnabled: Boolean get() = b("sign", true); set(v) = setB("sign", v)
    var showSystem: Boolean get() = b("system", false); set(v) = setB("system", v)
    var verboseLogs: Boolean get() = b("verbose", false); set(v) = setB("verbose", v)
    var deviceAbiOnly: Boolean get() = b("abi_only", false); set(v) = setB("abi_only", v)
    var autoInstall: Boolean get() = b("auto_install", false); set(v) = setB("auto_install", v)
    var deleteTemp: Boolean get() = b("delete_temp", true); set(v) = setB("delete_temp", v)
    var dynamicColors: Boolean get() = b("dynamic", false); set(v) = setB("dynamic", v)
    var theme: Int get() = sp.getInt("theme", 0); set(v) = sp.edit().putInt("theme", v).apply()
    var sort: Int get() = sp.getInt("sort", 0); set(v) = sp.edit().putInt("sort", v).apply()
    var outputUri: String?
        get() = sp.getString("output_uri", null)
        set(v) = sp.edit().putString("output_uri", v).apply()

    fun outputLabel(): String {
        val s = outputUri ?: return "Download/ApksToApk (default)"
        return try {
            val id = DocumentsContract.getTreeDocumentId(Uri.parse(s))
            val parts = id.split(":", limit = 2)
            val root = if (parts[0] == "primary") "Internal storage" else parts[0]
            "$root/${parts.getOrElse(1) { "" }}"
        } catch (e: Exception) { s }
    }

    fun addHistory(e: JSONObject) {
        val old = JSONArray(sp.getString("history", "[]"))
        val n = JSONArray().put(e)
        for (i in 0 until minOf(old.length(), 199)) n.put(old.get(i))
        sp.edit().putString("history", n.toString()).apply()
    }

    fun history(): List<JSONObject> {
        val a = JSONArray(sp.getString("history", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    fun clearHistory() = sp.edit().putString("history", "[]").apply()
}
