package com.offlinemusic.player.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.offlinemusic.player.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AlbumArtLoader {

    private val cache: LruCache<Long, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
        val cacheSize = (maxKb / 10).coerceAtLeast(4096)
        object : LruCache<Long, Bitmap>(cacheSize) {
            override fun sizeOf(key: Long, bitmap: Bitmap): Int {
                return bitmap.byteCount / 1024
            }
        }
    }

    fun getCached(songId: Long): Bitmap? = cache.get(songId)

    suspend fun loadArt(context: Context, song: Song, targetSize: Int = 320): Bitmap? {
        cache.get(song.id)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bitmap = decodeFromEmbedded(context, song.uri, targetSize)
                ?: decodeFromAlbumUri(context, song.albumId, targetSize)

            if (bitmap != null) {
                cache.put(song.id, bitmap)
            }
            bitmap
        }
    }

    private fun decodeFromEmbedded(context: Context, uri: Uri, targetSize: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            decodeSampledBytes(bytes, targetSize)
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeFromAlbumUri(context: Context, albumId: Long, targetSize: Int): Bitmap? {
        if (albumId <= 0L) return null
        return try {
            val artUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
            context.contentResolver.openInputStream(artUri)?.use { stream ->
                val bytes = stream.readBytes()
                decodeSampledBytes(bytes, targetSize)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqSize: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var inSampleSize = 1
        val maxDim = maxOf(opts.outWidth, opts.outHeight)
        while (maxDim / inSampleSize > reqSize * 2) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }
}
