package com.example.speedtester;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.Locale;

/**
 * Line chart of the last GRAPH_MAX_SAMPLES speed samples.
 * Draws grid, axis labels and a polyline. The Y axis scales automatically.
 */
public class SpeedGraphView extends View {

    private static final int COLOR_BG = 0xFF111A2E;
    private static final int COLOR_GRID = 0x3394A3B8;
    private static final int COLOR_LINE = 0xFF00E5FF;
    private static final int COLOR_FILL = 0x3300E5FF;
    private static final int COLOR_MUTED = 0xFF94A3B8;
    private static final int GRID_LINES = 4;

    private final float[] samples = new float[AppConfig.GRAPH_MAX_SAMPLES];
    private int count = 0;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private float density = 1f;

    public SpeedGraphView(Context context) {
        super(context);
        init(context);
    }

    public SpeedGraphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        float scaled = context.getResources().getDisplayMetrics().scaledDensity;

        bgPaint.setColor(COLOR_BG);
        bgPaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(COLOR_GRID);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1 * density);

        linePaint.setColor(COLOR_LINE);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.5f * density);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        fillPaint.setColor(COLOR_FILL);
        fillPaint.setStyle(Paint.Style.FILL);

        labelPaint.setColor(COLOR_MUTED);
        labelPaint.setTextSize(10 * scaled);
        labelPaint.setTextAlign(Paint.Align.RIGHT);

        emptyPaint.setColor(COLOR_MUTED);
        emptyPaint.setTextSize(13 * scaled);
        emptyPaint.setTextAlign(Paint.Align.CENTER);

        setContentDescription("Speed graph of the last 60 samples");
    }

    /** Adds a sample. Keeps only the newest GRAPH_MAX_SAMPLES values. */
    public void addSample(float mbps) {
        if (count < samples.length) {
            samples[count++] = mbps;
        } else {
            System.arraycopy(samples, 1, samples, 0, samples.length - 1);
            samples[samples.length - 1] = mbps;
        }
        invalidate();
    }

    public void clear() {
        count = 0;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float radius = 16 * density;
        bounds.set(0, 0, w, h);
        canvas.drawRoundRect(bounds, radius, radius, bgPaint);

        float left = 44 * density;
        float top = 14 * density;
        float right = w - 14 * density;
        float bottom = h - 22 * density;
        float plotW = right - left;
        float plotH = bottom - top;
        if (plotW <= 0 || plotH <= 0) return;

        if (count == 0) {
            canvas.drawText("Speed graph appears during the test", w / 2f, h / 2f, emptyPaint);
            return;
        }

        // Auto-scale: highest sample + 20% headroom, at least 1 Mbps
        float maxSample = 0f;
        for (int i = 0; i < count; i++) maxSample = Math.max(maxSample, samples[i]);
        float yMax = Math.max(1f, maxSample * 1.2f);

        // Grid lines and Y labels
        for (int i = 0; i <= GRID_LINES; i++) {
            float y = bottom - plotH * i / GRID_LINES;
            canvas.drawLine(left, y, right, y, gridPaint);
            float value = yMax * i / GRID_LINES;
            canvas.drawText(String.format(Locale.ENGLISH, "%.0f", value),
                    left - 6 * density, y + 4 * density, labelPaint);
        }

        // Build line and fill paths. The newest sample is on the right.
        float stepX = plotW / (AppConfig.GRAPH_MAX_SAMPLES - 1);
        linePath.reset();
        fillPath.reset();
        float lastX = 0, lastY = 0;
        for (int i = 0; i < count; i++) {
            float x = right - (count - 1 - i) * stepX;
            float y = bottom - (samples[i] / yMax) * plotH;
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, bottom);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            lastX = x;
            lastY = y;
        }
        fillPath.lineTo(lastX, bottom);
        fillPath.close();

        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);
        canvas.drawCircle(lastX, lastY, 4 * density, linePaint);
    }
}
