package com.localhost.server

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared state between the UI and the background server service. */
object ServerState {
    @Volatile var server: LocalServer? = null
    @Volatile var port: Int = 8080
    @Volatile var listener: (() -> Unit)? = null

    private val logs = mutableListOf<String>()

    fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        synchronized(logs) {
            logs.add("[$time] $message")
            if (logs.size > 300) logs.removeAt(0)
        }
        listener?.invoke()
    }

    fun logText(): String = synchronized(logs) { logs.joinToString("\n") }
}
