package com.example.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import java.security.SecureRandom;

/**
 * Interactive standalone Aim & Reflex Trainer view.
 * Tracks real touch accuracy, hit/miss counts, reaction latency, and countdown timer.
 */
public class AimTrainerView extends View {

    public interface DrillListener {
        void onDrillTick(long remainingMs, int hits, int misses, int accuracyPercent, long avgReactionMs);
        void onDrillFinished(int hits, int misses, int accuracyPercent, long avgReactionMs);
    }

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetInnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feedbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final SecureRandom random = new SecureRandom();
    private DrillListener listener;
    private CountDownTimer timer;

    private boolean running = false;
    private float targetX = -1f;
    private float targetY = -1f;
    private float targetRadiusPx;
    private long targetSpawnTimeMs = 0L;

    private int hits = 0;
    private int misses = 0;
    private long totalReactionMs = 0L;
    private long remainingMs = 30_000L;

    private float feedbackX = -1f;
    private float feedbackY = -1f;
    private long feedbackEndMs = 0L;
    private boolean feedbackWasHit = true;

    public AimTrainerView(Context context) {
        this(context, null);
    }

    public AimTrainerView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AimTrainerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        targetRadiusPx = dpToPx(28f);

        gridPaint.setColor(0x1800F0FF);
        gridPaint.setStrokeWidth(dpToPx(0.8f));

        targetOuterPaint.setStyle(Paint.Style.STROKE);
        targetOuterPaint.setStrokeWidth(dpToPx(2.5f));
        targetOuterPaint.setColor(Color.parseColor("#FFFF1E42"));

        targetInnerPaint.setStyle(Paint.Style.FILL);
        targetInnerPaint.setColor(0x44FF1E42);

        targetCorePaint.setStyle(Paint.Style.FILL);
        targetCorePaint.setColor(Color.parseColor("#FF00F0FF"));

        feedbackPaint.setStyle(Paint.Style.STROKE);
        feedbackPaint.setStrokeWidth(dpToPx(2.2f));
    }

    public void setDrillListener(DrillListener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public void startDrill(int durationSeconds) {
        stopTimerOnly();
        hits = 0;
        misses = 0;
        totalReactionMs = 0L;
        remainingMs = durationSeconds * 1000L;
        running = true;
        spawnNextTarget();

        timer = new CountDownTimer(remainingMs, 100L) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMs = millisUntilFinished;
                notifyTick();
                invalidate();
            }

            @Override
            public void onFinish() {
                running = false;
                remainingMs = 0L;
                targetX = -1f;
                targetY = -1f;
                invalidate();
                if (listener != null) {
                    listener.onDrillFinished(hits, misses, computeAccuracy(), computeAvgReaction());
                }
            }
        }.start();
        notifyTick();
        invalidate();
    }

    public void resetDrill(int durationSeconds) {
        stopTimerOnly();
        running = false;
        hits = 0;
        misses = 0;
        totalReactionMs = 0L;
        remainingMs = durationSeconds * 1000L;
        targetX = -1f;
        targetY = -1f;
        feedbackEndMs = 0L;
        notifyTick();
        invalidate();
    }

    private void stopTimerOnly() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    private void spawnNextTarget() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            post(this::spawnNextTarget);
            return;
        }
        float margin = targetRadiusPx + dpToPx(14f);
        float usableW = Math.max(1f, w - (margin * 2f));
        float usableH = Math.max(1f, h - (margin * 2f));
        targetX = margin + (random.nextFloat() * usableW);
        targetY = margin + (random.nextFloat() * usableH);
        targetSpawnTimeMs = SystemClock.elapsedRealtime();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!running || event.getAction() != MotionEvent.ACTION_DOWN) {
            return super.onTouchEvent(event);
        }

        float tx = event.getX();
        float ty = event.getY();
        float dx = tx - targetX;
        float dy = ty - targetY;
        float distSq = (dx * dx) + (dy * dy);
        float hitThreshold = targetRadiusPx + dpToPx(8f);

        feedbackX = tx;
        feedbackY = ty;
        feedbackEndMs = SystemClock.elapsedRealtime() + 220L;

        if (targetX >= 0f && distSq <= hitThreshold * hitThreshold) {
            long reaction = Math.max(0L, SystemClock.elapsedRealtime() - targetSpawnTimeMs);
            hits++;
            totalReactionMs += reaction;
            feedbackWasHit = true;
            spawnNextTarget();
        } else {
            misses++;
            feedbackWasHit = false;
        }

        notifyTick();
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        // Subtle tactical arena grid
        float step = dpToPx(36f);
        for (float x = step; x < w; x += step) {
            canvas.drawLine(x, 0f, x, h, gridPaint);
        }
        for (float y = step; y < h; y += step) {
            canvas.drawLine(0f, y, w, y, gridPaint);
        }

        long now = SystemClock.elapsedRealtime();
        if (now < feedbackEndMs && feedbackX >= 0f) {
            feedbackPaint.setColor(feedbackWasHit
                    ? Color.parseColor("#FF00E676")
                    : Color.parseColor("#FFFF1E42"));
            canvas.drawCircle(feedbackX, feedbackY, dpToPx(22f), feedbackPaint);
            postInvalidateDelayed(32L);
        }

        if (running && targetX >= 0f && targetY >= 0f) {
            canvas.drawCircle(targetX, targetY, targetRadiusPx, targetInnerPaint);
            canvas.drawCircle(targetX, targetY, targetRadiusPx, targetOuterPaint);
            canvas.drawCircle(targetX, targetY, targetRadiusPx * 0.28f, targetCorePaint);
        }
    }

    private void notifyTick() {
        if (listener != null) {
            listener.onDrillTick(remainingMs, hits, misses, computeAccuracy(), computeAvgReaction());
        }
    }

    private int computeAccuracy() {
        int total = hits + misses;
        if (total == 0) {
            return 100;
        }
        return Math.round((hits * 100f) / total);
    }

    private long computeAvgReaction() {
        if (hits == 0) {
            return 0L;
        }
        return totalReactionMs / hits;
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopTimerOnly();
    }
}
