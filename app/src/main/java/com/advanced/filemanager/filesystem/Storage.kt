package com.advanced.filemanager.filesystem

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File

data class StorageVolumeInfo(val label: String, val root: File)
data class StorageStats(val total: Long, val free: Long) {
    val used: Long get() = total - free
    val fraction: Float get() = if (total <= 0) 0f else (used.toFloat() / total).coerceIn(0f, 1f)
}

object Storage {
    @Suppress("DEPRECATION")
    fun primaryRoot(): File = Environment.getExternalStorageDirectory()

    @Suppress("DEPRECATION")
    fun publicDir(type: String): File = Environment.getExternalStoragePublicDirectory(type)

    fun androidMedia(): File = File(primaryRoot(), "Android/media")

    fun volumes(context: Context): List<StorageVolumeInfo> {
        val primary = primaryRoot()
        val list = mutableListOf(StorageVolumeInfo("Internal storage", primary))
        try {
            context.getExternalFilesDirs(null).filterNotNull().forEach { dir ->
                val p = dir.absolutePath
                val idx = p.indexOf("/Android/data")
                if (idx > 0) {
                    val root = File(p.substring(0, idx))
                    if (root.absolutePath != primary.absolutePath && root.exists() && list.none { it.root == root }) {
                        list.add(StorageVolumeInfo("SD card (${root.name})", root))
                    }
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun stats(path: File): StorageStats? = try {
        val s = StatFs(path.absolutePath)
        StorageStats(s.totalBytes, s.availableBytes)
    } catch (e: Exception) {
        null
    }
}
