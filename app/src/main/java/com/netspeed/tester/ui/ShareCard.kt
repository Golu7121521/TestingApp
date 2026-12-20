package com.netspeed.tester.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.netspeed.tester.data.Quality
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.ui.components.gaugeFraction
import com.netspeed.tester.ui.viewmodel.HomeUiState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val BLUE = 0xFF3D7BFF.toInt()
private const val CYAN = 0xFF22D3EE.toInt()
private const val VIOLET = 0xFF8B5CF6.toInt()
private const val GREEN = 0xFF22C55E.toInt()
private const val AMBER = 0xFFFFB020.toInt()
private const val MUTED = 0xFF93A5CB.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/** Renders the result as a picture card and opens the system share sheet. */
fun shareResultCard(context: Context, s: HomeUiState, unit: SpeedUnit, quality: Quality?) {
    val summary = buildString {
        append("NetSpeed result")
        s.downloadBps?.let { append("\nDownload (avg): ${unit.format(it)} ${unit.label}") }
        s.uploadBps?.let { append("\nUpload (avg): ${unit.format(it)} ${unit.label}") }
        s.pingMs?.let { append("\nPing (HTTP avg): ${String.format(Locale.US, "%.0f", it)} ms") }
    }
    try {
        val file = renderCard(context, s, unit, quality)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, summary)
            clipData = ClipData.newRawUri("NetSpeed result", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share result"))
    } catch (e: Exception) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        context.startActivity(Intent.createChooser(intent, "Share result"))
    }
}

private fun renderCard(context: Context, s: HomeUiState, unit: SpeedUnit, quality: Quality?): File {
    val w = 1080
    val h = 1500
    val wf = w.toFloat()
    val hf = h.toFloat()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun fill(color: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = color }
    fun text(str: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) {
        fill(color)
        p.textSize = size
        p.isFakeBoldText = bold
        p.textAlign = align
        c.drawText(str, x, y, p)
        p.isFakeBoldText = false
    }

    // background
    p.shader = LinearGradient(
        0f, 0f, 0f, hf, intArrayOf(0xFF0E2257.toInt(), 0xFF060B1B.toInt(), 0xFF060B1B.toInt()),
        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
    )
    c.drawRect(0f, 0f, wf, hf, p)
    p.shader = RadialGradient(wf * 0.9f, 0f, wf * 0.9f, intArrayOf(0x553D7BFF, 0x00000000), null, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, wf, hf, p)
    p.shader = RadialGradient(0f, hf * 0.85f, wf * 0.8f, intArrayOf(0x3322D3EE, 0x00000000), null, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, wf, hf, p)
    p.shader = null

    // header
    p.shader = LinearGradient(60f, 60f, 156f, 156f, BLUE, CYAN, Shader.TileMode.CLAMP)
    c.drawRoundRect(RectF(60f, 60f, 156f, 156f), 30f, 30f, p)
    p.shader = null
    p.style = Paint.Style.STROKE; p.strokeWidth = 9f; p.strokeCap = Paint.Cap.ROUND; p.color = WHITE
    c.drawArc(RectF(84f, 86f, 132f, 134f), 150f, 240f, false, p)
    c.drawLine(108f, 110f, 124f, 94f, p)
    p.style = Paint.Style.FILL
    text("NetSpeed", 184f, 118f, 58f, WHITE, bold = true)
    text("Internet speed test result", 184f, 156f, 30f, MUTED)
    val dateStr = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
        .format(Date(s.timestamp ?: System.currentTimeMillis()))
    text(dateStr, wf - 60f, 118f, 30f, MUTED, align = Paint.Align.RIGHT)

    // gauge
    val cx = 540f
    val cy = 570f
    val r = 270f
    val rect = RectF(cx - r, cy - r, cx + r, cy + r)
    val primaryBps = s.downloadBps ?: s.uploadBps
    val frac = if (primaryBps != null) gaugeFraction(primaryBps) else 0f
    p.shader = null
    p.style = Paint.Style.STROKE; p.strokeWidth = 46f; p.strokeCap = Paint.Cap.ROUND
    p.color = 0x33FFFFFF
    c.drawArc(rect, 135f, 270f, false, p)
    if (frac > 0.005f) {
        c.save()
        c.rotate(135f, cx, cy)
        p.shader = SweepGradient(cx, cy, intArrayOf(BLUE, CYAN, VIOLET), floatArrayOf(0f, 0.375f, 0.75f))
        c.drawArc(rect, 0f, 270f * frac, false, p)
        c.restore()
        p.shader = null
    }
    p.style = Paint.Style.FILL

    val pingOnly = s.downloadBps == null && s.uploadBps == null
    val gaugeLabel = when {
        pingOnly -> "AVG PING"
        s.downloadBps != null -> "AVG DOWNLOAD"
        else -> "AVG UPLOAD"
    }
    val bigValue = when {
        pingOnly -> s.pingMs?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
        else -> primaryBps?.let { unit.format(it) } ?: "—"
    }
    val bigUnit = if (pingOnly) "ms" else unit.label
    text(gaugeLabel, cx, cy - 55f, 34f, CYAN, bold = true, align = Paint.Align.CENTER)
    text(bigValue, cx, cy + 75f, 150f, WHITE, bold = true, align = Paint.Align.CENTER)
    text(bigUnit, cx, cy + 140f, 54f, MUTED, align = Paint.Align.CENTER)

    // download / upload panels
    fun panel(left: Float, title: String, avg: Double?, peak: Double?, accent: Int) {
        val rr = RectF(left, 930f, left + 470f, 1190f)
        fill(0x22FFFFFF); c.drawRoundRect(rr, 40f, 40f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = accent and 0x00FFFFFF or 0x66000000
        c.drawRoundRect(rr, 40f, 40f, p)
        p.style = Paint.Style.FILL
        text(title, left + 36f, 996f, 30f, accent, bold = true)
        text("AVG", left + 434f, 996f, 26f, MUTED, align = Paint.Align.RIGHT)
        text(avg?.let { unit.format(it) } ?: "—", left + 36f, 1100f, 96f, WHITE, bold = true)
        text(unit.label, left + 36f, 1142f, 34f, MUTED)
        text("Peak ${peak?.let { unit.format(it) } ?: "—"}", left + 434f, 1142f, 30f, AMBER, align = Paint.Align.RIGHT)
    }
    panel(60f, "DOWNLOAD", s.downloadBps, s.downloadPeakBps, CYAN)
    panel(550f, "UPLOAD", s.uploadBps, s.uploadPeakBps, VIOLET)

    // stats row
    fun tile(left: Float, label: String, value: String, sub: String, accent: Int) {
        val rr = RectF(left, 1220f, left + 306f, 1380f)
        fill(0x22FFFFFF); c.drawRoundRect(rr, 34f, 34f, p)
        text(label, left + 28f, 1268f, 26f, MUTED, bold = true)
        text(value, left + 28f, 1336f, 56f, accent, bold = true)
        text(sub, left + 28f, 1368f, 24f, MUTED)
    }
    tile(60f, "AVG PING", s.pingMs?.let { String.format(Locale.US, "%.0f", it) } ?: "—", "ms (HTTP)", GREEN)
    tile(387f, "JITTER", s.jitterMs?.let { String.format(Locale.US, "%.1f", it) } ?: "—", "ms", CYAN)
    tile(714f, "QUALITY", quality?.let { "${it.score}" } ?: "—", quality?.label ?: "", if ((quality?.score ?: 0) >= 65) GREEN else AMBER)

    // footer
    val footer = "${s.networkType ?: "—"} · ${s.server ?: "—"}"
    val ell = TextUtils.ellipsize(footer, p.also { it.textSize = 28f }, wf - 120f, TextUtils.TruncateAt.END)
    text(ell.toString(), cx, 1445f, 28f, MUTED, align = Paint.Align.CENTER)

    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "netspeed_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    return file
}
