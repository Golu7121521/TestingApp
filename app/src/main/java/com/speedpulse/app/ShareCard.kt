package com.speedpulse.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

data class ShareData(
    val connection: String,
    val download: Double,
    val upload: Double,
    val ping: Double,
    val loadedPing: Double,
    val bloatGrade: String,
    val rating: String,
    val unit: SpeedUnit
)

/** Draws a 4:5 result card (Instagram/WhatsApp friendly) and saves it to the app cache. */
object ShareCard {
    private const val W = 1080
    private const val H = 1350

    fun render(context: Context, data: ShareData): File {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val background = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                intArrayOf(
                    Color.parseColor("#070B1A"),
                    Color.parseColor("#16224D"),
                    Color.parseColor("#070B1A")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), background)

        val cx = W / 2f
        drawText(canvas, "SPEEDPULSE", cx, 140f, 64f, "#FFFFFF", bold = true)
        drawText(canvas, data.connection, cx, 200f, 36f, "#C5CEE8")

        drawText(canvas, "AVG DOWNLOAD", cx, 380f, 40f, "#00E5FF", bold = true)
        drawText(canvas, data.unit.fmt(data.download), cx, 540f, 170f, "#FFFFFF", bold = true)
        drawText(canvas, data.unit.label, cx, 610f, 44f, "#8E99C1")

        drawText(canvas, "AVG UPLOAD", cx, 760f, 40f, "#8C52FF", bold = true)
        drawText(canvas, data.unit.fmt(data.upload), cx, 920f, 170f, "#FFFFFF", bold = true)
        drawText(canvas, data.unit.label, cx, 990f, 44f, "#8E99C1")

        drawText(
            canvas,
            "PING %.1f ms   •   LOADED %.0f ms   •   GRADE %s".format(data.ping, data.loadedPing, data.bloatGrade),
            cx, 1090f, 38f, "#FFB74D", bold = true
        )
        drawText(canvas, data.rating, cx, 1170f, 40f, "#00E676", bold = true)

        drawText(canvas, "Test your internet free", cx, 1262f, 40f, "#FFFFFF")
        drawText(canvas, AppLinks.SHORT_LINK_TEXT, cx, 1312f, 34f, "#7B87B0")

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "speedpulse-result.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bitmap.recycle()
        return file
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        hexColor: String,
        bold: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(hexColor)
            textSize = size
            textAlign = Paint.Align.CENTER
            typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
        }
        canvas.drawText(text, x, y, paint)
    }
}
