package com.speedtester.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.min

class GaugeView(context: Context) : View(context) {

    var value: Float = 0f
        set(v) { field = v; invalidate() }
    var caption: String = "Ready"
        set(v) { field = v; invalidate() }

    private val steps = floatArrayOf(10f, 25f, 50f, 100f, 250f, 500f, 1000f, 5000f)
    private val startAngle = 150f
    private val totalSweep = 240f

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFF2D3B4E.toInt()
    }
    private val progress = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFF00E5A8.toInt()
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8CA0B8.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        val stroke = size * 0.07f
        track.strokeWidth = stroke
        progress.strokeWidth = stroke
        val left = (width - size) / 2f + stroke
        val top = (height - size) / 2f + stroke
        rect.set(left, top, left + size - 2 * stroke, top + size - 2 * stroke)

        val max = steps.firstOrNull { value <= it } ?: steps.last()
        val fraction = (value / max).coerceIn(0f, 1f)

        canvas.drawArc(rect, startAngle, totalSweep, false, track)
        if (fraction > 0f) canvas.drawArc(rect, startAngle, totalSweep * fraction, false, progress)

        val cx = width / 2f
        val cy = height / 2f
        valuePaint.textSize = size * 0.2f
        unitPaint.textSize = size * 0.06f
        canvas.drawText(formatValue(value), cx, cy + size * 0.04f, valuePaint)
        canvas.drawText("Mbps", cx, cy + size * 0.14f, unitPaint)
        unitPaint.textSize = size * 0.055f
        canvas.drawText(caption, cx, cy + size * 0.3f, unitPaint)
    }

    private fun formatValue(v: Float): String =
        if (v >= 100f) String.format("%.0f", v) else String.format("%.1f", v)
}
