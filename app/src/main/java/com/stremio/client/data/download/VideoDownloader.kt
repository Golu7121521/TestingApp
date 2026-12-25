package com.stremio.client.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.stremio.client.data.torrent.TorrentStreamEngine

object VideoDownloader {

    fun downloadDirectVideo(context: Context, url: String, title: String, headers: Map<String, String> = emptyMap()) {
        if (".m3u8" in url || ".mpd" in url) {
            Toast.makeText(context, "This is a streaming playlist and can't be downloaded. Pick another link.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val safeName = title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").take(60).ifBlank { "video" }
            val ext = Uri.parse(url).lastPathSegment?.substringAfterLast('.', "")
                ?.takeIf { it.length in 2..4 && it.all { c -> c.isLetterOrDigit() } }
                ?: "mp4"
            val fileName = "$safeName.$ext"

            val request = DownloadManager.Request(Uri.parse(url))
                .apply {
                    headers.forEach { (k, v) -> addRequestHeader(k, v) }
                    if (headers.keys.none { it.equals("User-Agent", true) }) addRequestHeader("User-Agent", com.stremio.client.data.network.NetworkModule.DEFAULT_USER_AGENT)
                }
                .setTitle(title)
                .setDescription("Downloading video...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Download started: $fileName", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun downloadTorrentVideo(context: Context, magnetUri: String, fileIdx: Int?) {
        val mainHandler = Handler(Looper.getMainLooper())
        TorrentStreamEngine.startBackgroundDownload(
            context = context,
            magnetUri = magnetUri,
            preferredFileIdx = fileIdx
        ) { status ->
            mainHandler.post {
                Toast.makeText(context, status, Toast.LENGTH_LONG).show()
            }
        }
    }
}
