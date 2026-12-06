package com.example.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

/**
 * Hardware-accelerated precision centered crosshair reticle view.
 */
public class CrosshairView extends View {

    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float sizeDp = 22f;
    private float strokeDp = 2.5f;
    private int reticleColor = Color.parseColor("#FF00F0FF");

    public CrosshairView(Context context) {
        this(context, null);
    }

    public CrosshairView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CrosshairView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);

        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeCap(Paint.Cap.ROUND);
        outlinePaint.setColor(0xAA000000);

        reticlePaint.setStyle(Paint.Style.STROKE);
        reticlePaint.setStrokeCap(Paint.Cap.ROUND);
        reticlePaint.setColor(reticleColor);

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(reticleColor);
    }

    public void updateStyle(float sizeDp, float strokeDp, int color) {
        this.sizeDp = Math.max(8f, Math.min(sizeDp, 64f));
        this.strokeDp = Math.max(1f, Math.min(strokeDp, 8f));
        this.reticleColor = color;
        reticlePaint.setColor(color);
        dotPaint.setColor(color);
        invalidate();
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        if (cx <= 0f || cy <= 0f) {
            return;
        }

        float totalArmPx = dpToPx(sizeDp);
        float gapPx = Math.max(dpToPx(3.5f), totalArmPx * 0.24f);
        float outerPx = totalArmPx * 0.72f;
        float strokePx = dpToPx(strokeDp);

        outlinePaint.setStrokeWidth(strokePx + dpToPx(1.6f));
        reticlePaint.setStrokeWidth(strokePx);

        // Dark contrast shadow layer
        drawCrossArms(canvas, cx, cy, gapPx, outerPx, outlinePaint);
        // Primary neon reticle arms
        drawCrossArms(canvas, cx, cy, gapPx, outerPx, reticlePaint);

        // Center micro-dot
        float dotRadius = Math.max(dpToPx(1.5f), strokePx * 0.65f);
        canvas.drawCircle(cx, cy, dotRadius + dpToPx(0.8f), outlinePaint);
        canvas.drawCircle(cx, cy, dotRadius, dotPaint);
    }

    private void drawCrossArms(
            Canvas canvas,
            float cx,
            float cy,
            float gap,
            float outer,
            Paint paint
    ) {
        // Top, Bottom, Left, Right
        canvas.drawLine(cx, cy - gap, cx, cy - outer, paint);
        canvas.drawLine(cx, cy + gap, cx, cy + outer, paint);
        canvas.drawLine(cx - gap, cy, cx - outer, cy, paint);
        canvas.drawLine(cx + gap, cy, cx + outer, cy, paint);
    }
}
