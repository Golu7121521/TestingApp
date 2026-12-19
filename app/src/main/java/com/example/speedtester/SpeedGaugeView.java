package com.example.speedtester;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.Locale;

/**
 * Semicircular speed gauge drawn with Canvas.
 * Range 0-100 Mbps for the arc. The text shows the real value with an auto unit.
 */
public class SpeedGaugeView extends View {

    public static final float MAX_MBPS = 100f;
    private static final float START_ANGLE = 135f;   // bottom-left
    private static final float SWEEP_ANGLE = 270f;   // clockwise to bottom-right
    private static final int COLOR_TRACK = 0xFF1E2A44;
    private static final int COLOR_ACCENT = 0xFF00E5FF;
    private static final int COLOR_TEXT = 0xFFE5E7EB;
    private static final int COLOR_MUTED = 0xFF94A3B8;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private float density = 1f;
    private float strokeWidth;
    private float cx, cy, radius;
    private float displayMbps = 0f;
    private String label = "";
    private ValueAnimator animator;

    public SpeedGaugeView(Context context) {
        super(context);
        init(context);
    }

    public SpeedGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        float scaled = context.getResources().getDisplayMetrics().scaledDensity;
        strokeWidth = 14 * density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidth);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(COLOR_TRACK);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidth);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(COLOR_ACCENT);

        needlePaint.setStyle(Paint.Style.STROKE);
        needlePaint.setStrokeWidth(3 * density);
        needlePaint.setStrokeCap(Paint.Cap.ROUND);
        needlePaint.setColor(COLOR_TEXT);

        hubPaint.setStyle(Paint.Style.FILL);
        hubPaint.setColor(COLOR_TEXT);

        valuePaint.setColor(COLOR_TEXT);
        valuePaint.setTextSize(30 * scaled);
        valuePaint.setTypeface(Typeface.DEFAULT_BOLD);
        valuePaint.setTextAlign(Paint.Align.CENTER);

        labelPaint.setColor(COLOR_MUTED);
        labelPaint.setTextSize(15 * scaled);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        setContentDescription("Speed gauge");
    }

    /** Formats a speed. Values below 1 Mbps use Kbps, everything else uses Mbps. */
    public static String formatSpeed(double mbps) {
        if (mbps > 0 && mbps < 1.0) {
            return String.format(Locale.ENGLISH, "%.0f Kbps", mbps * 1000.0);
        }
        return String.format(Locale.ENGLISH, "%.2f Mbps", mbps);
    }

    /** Animates the needle and the value to the new speed. */
    public void setSpeed(float mbps) {
        float target = Math.max(0f, mbps);
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(displayMbps, target);
        animator.setDuration(250);
        animator.addUpdateListener(a -> {
            displayMbps = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void setLabel(String text) {
        label = text == null ? "" : text;
        invalidate();
    }

    public void reset() {
        if (animator != null) animator.cancel();
        displayMbps = 0f;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        cx = w / 2f;
        cy = h / 2f;
        radius = Math.min(w, h) / 2f - strokeWidth;
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (radius <= 0) return;

        // Background arc
        canvas.drawArc(arcRect, START_ANGLE, SWEEP_ANGLE, false, trackPaint);

        // Progress arc
        float fraction = clamp(displayMbps / MAX_MBPS, 0f, 1f);
        if (fraction > 0f) {
            canvas.drawArc(arcRect, START_ANGLE, SWEEP_ANGLE * fraction, false, progressPaint);
        }

        // Needle
        double angle = Math.toRadians(START_ANGLE + SWEEP_ANGLE * fraction);
        float needleLength = radius - strokeWidth;
        float nx = cx + (float) (needleLength * Math.cos(angle));
        float ny = cy + (float) (needleLength * Math.sin(angle));
        canvas.drawLine(cx, cy, nx, ny, needlePaint);
        canvas.drawCircle(cx, cy, 8 * density, hubPaint);

        // Center text
        canvas.drawText(formatSpeed(displayMbps), cx, cy + 44 * density, valuePaint);
        if (!label.isEmpty()) {
            canvas.drawText(label, cx, cy + 70 * density, labelPaint);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
