package com.dualpane.filemanager

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.io.File

object Thumbs {
    private val cache = LruCache<String, ImageBitmap>(300)

    fun image(f: File): ImageBitmap? {
        val key = f.path + f.lastModified()
        cache.get(key)?.let { return it }
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            if (o.outWidth <= 0 || o.outHeight <= 0) return null
            var s = 1
            while (o.outWidth / (s * 2) >= 160 && o.outHeight / (s * 2) >= 160) s *= 2
            val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
            bmp.asImageBitmap().also { cache.put(key, it) }
        } catch (e: Throwable) { null }
    }

    fun apk(ctx: Context, f: File): ImageBitmap? {
        val key = f.path + f.lastModified()
        cache.get(key)?.let { return it }
        return try {
            val pm = ctx.packageManager
            val info = pm.getPackageArchiveInfo(f.path, 0) ?: return null
            val ai = info.applicationInfo ?: return null
            ai.sourceDir = f.path
            ai.publicSourceDir = f.path
            ai.loadIcon(pm).toBitmap(96, 96).asImageBitmap().also { cache.put(key, it) }
        } catch (e: Throwable) { null }
    }
}
