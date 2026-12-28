package com.audiostudio.pro.utils

import android.content.Context
import java.io.File

data class StorageStats(
    val projectsBytes: Long,
    val recordingsBytes: Long,
    val exportsBytes: Long,
    val cacheBytes: Long
) {
    val totalBytes: Long get() = projectsBytes + recordingsBytes + exportsBytes + cacheBytes
}

object StorageUtils {
    fun getWorkspaceDir(context: Context, subDir: String): File {
        return File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
    }

    fun calculateStorageStats(context: Context): StorageStats {
        return StorageStats(
            projectsBytes = dirSize(File(context.filesDir, "projects")),
            recordingsBytes = dirSize(File(context.filesDir, "recordings")),
            exportsBytes = dirSize(File(context.filesDir, "exports")),
            cacheBytes = dirSize(context.cacheDir)
        )
    }

    fun clearTemporaryCache(context: Context): Long {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }
}
