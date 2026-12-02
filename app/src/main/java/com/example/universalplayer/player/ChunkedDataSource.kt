@file:OptIn(UnstableApi::class)

package com.example.universalplayer.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener

/**
 * Reads a file in small Range requests instead of one endless request.
 * YouTube's servers throttle or cut off un-ranged downloads after a few seconds (and a lot of data is wasted);
 * yt-dlp itself downloads YouTube in 10 MB chunks for the same reason.
 */
class ChunkedDataSource(
    private val upstreamFactory: DataSource.Factory,
    private val chunkSize: Long = 4L * 1024 * 1024
) : DataSource {
    private val listeners = ArrayList<TransferListener>()
    private var upstream: DataSource? = null
    private var spec: DataSpec? = null
    private var pos = 0L
    private var remaining = C.LENGTH_UNSET.toLong() // bytes still wanted, UNSET = until end of file
    private var chunkLeft = 0L
    private var atEnd = false

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        pos = dataSpec.position
        remaining = dataSpec.length
        atEnd = false
        openChunk(first = true)
        return remaining
    }

    private fun openChunk(first: Boolean) {
        val s = spec ?: return
        val want = if (remaining == C.LENGTH_UNSET.toLong()) chunkSize else minOf(chunkSize, remaining)
        val up = upstreamFactory.createDataSource()
        listeners.forEach { up.addTransferListener(it) }
        val len = up.open(s.buildUpon().setPosition(pos).setLength(want).build())
        upstream = up
        chunkLeft = if (len == C.LENGTH_UNSET.toLong()) Long.MAX_VALUE else len
        atEnd = len != C.LENGTH_UNSET.toLong() && len < want
        if (first && remaining == C.LENGTH_UNSET.toLong()) {
            // "Content-Range: bytes 0-4194303/12345678" tells the whole size
            val total = up.responseHeaders.entries
                .firstOrNull { it.key != null && it.key.equals("Content-Range", true) }
                ?.value?.firstOrNull()?.substringAfterLast('/')?.trim()?.toLongOrNull()
            if (total != null && total > pos) remaining = total - pos
        }
    }

    private fun closeUpstream() {
        runCatching { upstream?.close() }
        upstream = null
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (true) {
            if (remaining == 0L) return C.RESULT_END_OF_INPUT
            val up = upstream ?: return C.RESULT_END_OF_INPUT
            if (chunkLeft > 0) {
                var want = minOf(length.toLong(), chunkLeft)
                if (remaining != C.LENGTH_UNSET.toLong()) want = minOf(want, remaining)
                val n = up.read(buffer, offset, want.toInt())
                if (n == C.RESULT_END_OF_INPUT) {
                    if (chunkLeft == Long.MAX_VALUE) atEnd = true
                    chunkLeft = 0
                } else {
                    pos += n
                    if (chunkLeft != Long.MAX_VALUE) chunkLeft -= n
                    if (remaining != C.LENGTH_UNSET.toLong()) remaining -= n
                    return n
                }
            }
            if (atEnd) return C.RESULT_END_OF_INPUT
            closeUpstream()
            try {
                openChunk(first = false)
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                if (e.responseCode == 416) return C.RESULT_END_OF_INPUT // asked past the end of the file
                throw e
            }
        }
    }

    override fun getUri(): Uri? = upstream?.uri ?: spec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream?.responseHeaders ?: emptyMap()

    override fun close() {
        closeUpstream()
        spec = null
    }
}
