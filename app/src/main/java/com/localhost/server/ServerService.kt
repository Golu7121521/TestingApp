package com.localhost.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Foreground service that keeps the HTTP server alive in the background. */
class ServerService : Service() {

    companion object {
        const val CHANNEL_ID = "local_server_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.localhost.server.STOP"
        const val EXTRA_PORT = "port"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServer()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, 8080) ?: 8080
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification(port))
        startServer(port)
        return START_STICKY
    }

    private fun startServer(port: Int) {
        if (ServerState.server?.isRunning() == true) {
            ServerState.addLog("Server is already running")
            return
        }
        val server = LocalServer(port, wwwDirOf(this)) { ServerState.addLog(it) }
        try {
            server.start()
            ServerState.server = server
            ServerState.port = port
        } catch (e: Exception) {
            ServerState.addLog("Failed to start on port $port: ${e.message}")
            ServerState.server = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopServer() {
        ServerState.server?.stop()
        ServerState.server = null
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Local server",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(port: Int): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Local server running")
            .setContentText("http://localhost:$port")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }
}
