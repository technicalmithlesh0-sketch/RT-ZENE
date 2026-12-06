package com.example.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

/**
 * Precision-centered FOV boundary ring view with cardinal calibration ticks.
 */
public class FovCircleView extends View {

    private final Paint shadowRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float radiusDp = 110f;
    private int ringColor = Color.parseColor("#FFFF1E42");

    public FovCircleView(Context context) {
        this(context, null);
    }

    public FovCircleView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FovCircleView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);

        shadowRingPaint.setStyle(Paint.Style.STROKE);
        shadowRingPaint.setColor(0x66000000);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(applyRingAlpha(ringColor, 200));

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(applyRingAlpha(ringColor, 235));
    }

    public void updateStyle(float radiusDp, int color) {
        this.radiusDp = Math.max(30f, Math.min(radiusDp, 260f));
        this.ringColor = color;
        ringPaint.setColor(applyRingAlpha(color, 195));
        tickPaint.setColor(applyRingAlpha(color, 240));
        invalidate();
    }

    private int applyRingAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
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

        float maxRadius = Math.min(cx, cy) - dpToPx(6f);
        float radiusPx = Math.min(dpToPx(radiusDp), maxRadius);
        float strokePx = dpToPx(1.75f);

        shadowRingPaint.setStrokeWidth(strokePx + dpToPx(1.4f));
        ringPaint.setStrokeWidth(strokePx);
        tickPaint.setStrokeWidth(strokePx);

        canvas.drawCircle(cx, cy, radiusPx, shadowRingPaint);
        canvas.drawCircle(cx, cy, radiusPx, ringPaint);

        // 4 subtle cardinal ticks on the FOV boundary
        float tickLen = dpToPx(6f);
        canvas.drawLine(cx, cy - radiusPx - tickLen * 0.5f, cx, cy - radiusPx + tickLen * 0.5f, tickPaint);
        canvas.drawLine(cx, cy + radiusPx - tickLen * 0.5f, cx, cy + radiusPx + tickLen * 0.5f, tickPaint);
        canvas.drawLine(cx - radiusPx - tickLen * 0.5f, cy, cx - radiusPx + tickLen * 0.5f, cy, tickPaint);
        canvas.drawLine(cx + radiusPx - tickLen * 0.5f, cy, cx + radiusPx + tickLen * 0.5f, cy, tickPaint);
    }
}
