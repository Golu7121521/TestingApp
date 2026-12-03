@file:OptIn(UnstableApi::class)

package com.example.videoeditor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object Exporter {

    private fun renderOverlay(items: List<Overlay>, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (o in items) {
            val cx = o.x * w
            val cy = o.y * h
            if (o.kind == Kind.IMAGE) {
                val b = BitmapFactory.decodeFile(o.content) ?: continue
                val bh = o.size * h
                val bw = bh * b.width / b.height
                c.drawBitmap(b, null, RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2), bp)
                b.recycle()
            } else {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = o.size * h
                    color = o.color
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                    if (o.kind == Kind.TEXT) setShadowLayer(6f, 0f, 0f, android.graphics.Color.BLACK)
                }
                val fm = p.fontMetrics
                c.drawText(o.content, cx, cy - (fm.ascent + fm.descent) / 2f, p)
            }
        }
        return bmp
    }

    suspend fun run(ctx: Context, s: EditorState, onProgress: (Float) -> Unit): Uri {
        val src = s.uri ?: error("No video selected")
        val startMs = (s.trimStart * s.durationMs).toLong()
        val endMs = (s.trimEnd * s.durationMs).toLong()
        if (endMs - startMs < 300) error("Selected range is too short")
        val outMs = ((endMs - startMs) / s.speed).toLong()

        val dW = s.dispW
        val dH = s.dispH
        val outH = (minOf(dH, 1080) / 2) * 2
        val outW = ((dW.toLong() * outH / dH).toInt() / 2) * 2

        val overlayItems = s.overlays.toList()
        val overlayBmp = if (overlayItems.isNotEmpty())
            withContext(Dispatchers.Default) { renderOverlay(overlayItems, outW, outH) } else null

        val musicItem: EditedMediaItem? = withContext(Dispatchers.IO) {
            val t = s.track
            val mu = s.musicUri
            when {
                t != null -> {
                    val f = File(ctx.cacheDir, "music_export.wav")
                    MusicGen.write(f, t, outMs + 1000)
                    EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(f))).setRemoveVideo(true).build()
                }
                mu != null -> {
                    val mi = MediaItem.Builder().setUri(mu)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(0).setEndPositionMs(outMs).build()
                        ).build()
                    EditedMediaItem.Builder(mi).setRemoveVideo(true).build()
                }
                else -> null
            }
        }

        val vEffects = mutableListOf<Effect>()
        if (s.speed != 1f) vEffects += SpeedChangeEffect(s.speed)
        vEffects += s.rotationEffects()
        vEffects += Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT)
        vEffects += s.filter.effects()
        if (overlayBmp != null) {
            vEffects += OverlayEffect(
                ImmutableList.of<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(overlayBmp))
            )
        }
        val aProcs: List<AudioProcessor> = if (s.speed != 1f)
            listOf(SonicAudioProcessor().apply { setSpeed(s.speed); setPitch(1f) }) else emptyList()

        val videoMi = MediaItem.Builder().setUri(src)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build()
            ).build()
        val videoItem = EditedMediaItem.Builder(videoMi)
            .setRemoveAudio(s.muteOriginal)
            .setEffects(Effects(aProcs, vEffects))
            .build()

        val sequences = mutableListOf(EditedMediaItemSequence(listOf(videoItem)))
        if (musicItem != null) sequences += EditedMediaItemSequence(listOf(musicItem))
        val composition = Composition.Builder(sequences).build()

        val out = File(ctx.cacheDir, "export_${System.currentTimeMillis()}.mp4")

        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val handler = Handler(Looper.getMainLooper())
                val holder = ProgressHolder()
                lateinit var transformer: Transformer
                val poll = object : Runnable {
                    override fun run() {
                        if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(holder.progress / 100f)
                        }
                        handler.postDelayed(this, 300)
                    }
                }
                transformer = Transformer.Builder(ctx)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            handler.removeCallbacks(poll)
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition, exportResult: ExportResult, exportException: ExportException
                        ) {
                            handler.removeCallbacks(poll)
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()
                cont.invokeOnCancellation { handler.removeCallbacks(poll); transformer.cancel() }
                transformer.start(composition, out.path)
                handler.post(poll)
            }
        }

        return withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "VideoEditor_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoEditor")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not save the video")
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> out.inputStream().use { it.copyTo(o) } }
            out.delete()
            uri
        }
    }
}
