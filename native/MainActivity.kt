package com.desiflix.hindi_movie_stream

import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File

class MainActivity : FlutterActivity() {
    private val channelName = "com.cineflix.app/storage"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                try {
                    when (call.method) {
                        "getDownloadDir" -> result.success(resolveDownloadDir())
                        "scanFile" -> {
                            val path = call.argument<String>("path")
                            if (path != null) {
                                MediaScannerConnection.scanFile(this, arrayOf(path), null, null)
                            }
                            result.success(true)
                        }
                        "storageInfo" -> {
                            val st = StatFs(Environment.getExternalStorageDirectory().path)
                            result.success(
                                mapOf("total" to st.totalBytes, "free" to st.availableBytes)
                            )
                        }
                        "startService" -> {
                            val i = Intent(this, DownloadService::class.java)
                            i.putExtra("text", call.argument<String>("text") ?: "Downloading movie...")
                            ContextCompat.startForegroundService(this, i)
                            result.success(true)
                        }
                        "stopService" -> {
                            stopService(Intent(this, DownloadService::class.java))
                            result.success(true)
                        }
                        else -> result.notImplemented()
                    }
                } catch (e: Exception) {
                    result.error("NATIVE_ERROR", e.message, null)
                }
            }
    }

    private fun resolveDownloadDir(): String {
        val pub = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "CineFlix"
        )
        if (canWrite(pub)) return pub.absolutePath
        val app = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "CineFlix")
        app.mkdirs()
        return app.absolutePath
    }

    private fun canWrite(dir: File): Boolean {
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            val probe = File(dir, ".probe_${System.nanoTime()}")
            val ok = probe.createNewFile()
            probe.delete()
            ok
        } catch (e: Exception) {
            false
        }
    }
}
