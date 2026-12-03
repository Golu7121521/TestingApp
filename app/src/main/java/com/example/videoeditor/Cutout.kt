package com.example.videoeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.File

object Cutout {
    fun dir(ctx: Context) = File(ctx.filesDir, "cutouts").apply { mkdirs() }

    fun remove(ctx: Context, uri: Uri, done: (File?, String?) -> Unit) {
        try {
            val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val m = maxOf(info.size.width, info.size.height)
                dec.setTargetSampleSize(maxOf(1, m / 1280))
            }
            val opts = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build()
            val seg = Segmentation.getClient(opts)
            seg.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { mask ->
                    try {
                        val w = mask.width
                        val h = mask.height
                        val src = if (bmp.width != w || bmp.height != h) Bitmap.createScaledBitmap(bmp, w, h, true) else bmp
                        val px = IntArray(w * h)
                        src.getPixels(px, 0, w, 0, 0, w, h)
                        val buf = mask.buffer
                        buf.rewind()
                        for (i in px.indices) {
                            val c = buf.get()
                            val a = ((c - 0.4f) / 0.3f).coerceIn(0f, 1f)
                            px[i] = ((a * 255).toInt() shl 24) or (px[i] and 0xFFFFFF)
                        }
                        val out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
                        val f = File(dir(ctx), "cut_${System.currentTimeMillis()}.png")
                        f.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        done(f, null)
                    } catch (e: Exception) { done(null, e.message) }
                }
                .addOnFailureListener { done(null, it.message) }
        } catch (e: Exception) { done(null, e.message) }
    }
}
