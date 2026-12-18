package com.speedpulse.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SpeedTestRecord(
    val timestamp: String,
    val connectionType: String,
    val pingMs: Double,
    val jitterMs: Double,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val loadedPingMs: Double = 0.0
)

object HistoryStorage {
    private const val PREF_NAME = "speedpulse_history"
    private const val KEY_RECORDS = "records"
    private const val MAX_RECORDS = 20

    fun saveRecord(context: Context, record: SpeedTestRecord) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val currentList = loadRecords(context).toMutableList()
        currentList.add(0, record)
        val trimmed = currentList.take(MAX_RECORDS)

        val jsonArray = JSONArray()
        trimmed.forEach { item ->
            val obj = JSONObject().apply {
                put("timestamp", item.timestamp)
                put("connectionType", item.connectionType)
                put("pingMs", item.pingMs)
                put("jitterMs", item.jitterMs)
                put("downloadMbps", item.downloadMbps)
                put("uploadMbps", item.uploadMbps)
                put("loadedPingMs", item.loadedPingMs)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_RECORDS, jsonArray.toString()).apply()
    }

    fun loadRecords(context: Context): List<SpeedTestRecord> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(raw)
            buildList {
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    add(
                        SpeedTestRecord(
                            timestamp = obj.optString("timestamp", "--"),
                            connectionType = obj.optString("connectionType", "Unknown"),
                            pingMs = obj.optDouble("pingMs", 0.0),
                            jitterMs = obj.optDouble("jitterMs", 0.0),
                            downloadMbps = obj.optDouble("downloadMbps", 0.0),
                            uploadMbps = obj.optDouble("uploadMbps", 0.0),
                            loadedPingMs = obj.optDouble("loadedPingMs", 0.0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_RECORDS)
            .apply()
    }

    fun currentTimestamp(): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        return sdf.format(Date())
    }
}
