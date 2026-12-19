package com.netpulse.speedtester

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HistoryRepository(context: Context) {
    private val prefs = context.getSharedPreferences("netpulse_history", Context.MODE_PRIVATE)
    private val key = "speed_test_results"

    fun loadHistory(): List<SpeedTestResult> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<SpeedTestResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    SpeedTestResult(
                        id = obj.optLong("id", System.currentTimeMillis()),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        networkType = obj.optString("networkType", "Unknown"),
                        downloadMbps = obj.optDouble("downloadMbps", 0.0),
                        uploadMbps = obj.optDouble("uploadMbps", 0.0),
                        pingMs = obj.optDouble("pingMs", 0.0),
                        jitterMs = obj.optDouble("jitterMs", 0.0),
                        serverName = obj.optString("serverName", "Cloudflare Edge")
                    )
                )
            }
            list.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveResult(result: SpeedTestResult): List<SpeedTestResult> {
        val updated = (listOf(result) + loadHistory()).take(50)
        persist(updated)
        return updated
    }

    fun deleteResult(id: Long): List<SpeedTestResult> {
        val updated = loadHistory().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun clearAll(): List<SpeedTestResult> {
        prefs.edit().remove(key).apply()
        return emptyList()
    }

    private fun persist(list: List<SpeedTestResult>) {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("timestamp", item.timestamp)
                put("networkType", item.networkType)
                put("downloadMbps", item.downloadMbps)
                put("uploadMbps", item.uploadMbps)
                put("pingMs", item.pingMs)
                put("jitterMs", item.jitterMs)
                put("serverName", item.serverName)
            }
            arr.put(obj)
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
