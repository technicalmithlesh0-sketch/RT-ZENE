package com.example.diagnostics;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Choreographer;
import android.view.Display;
import android.view.WindowManager;

import java.util.Locale;

/**
 * Authentic device-level diagnostics using Android Display.getMode() and Choreographer.
 * Measures actual display mode and app-level frame intervals without fabricating external game stats.
 */
public final class HardwareMonitor {

    public interface FrameStatsListener {
        void onMetricsUpdated(DisplayMetricsSnapshot snapshot);
    }

    public static final class DisplayMetricsSnapshot {
        public final float refreshRateHz;
        public final int widthPx;
        public final int heightPx;
        public final float appFrameTimeMs;
        public final float appFps;

        public DisplayMetricsSnapshot(
                float refreshRateHz,
                int widthPx,
                int heightPx,
                float appFrameTimeMs,
                float appFps
        ) {
            this.refreshRateHz = refreshRateHz;
            this.widthPx = widthPx;
            this.heightPx = heightPx;
            this.appFrameTimeMs = appFrameTimeMs;
            this.appFps = appFps;
        }
    }

    private final Context context;
    private final FrameStatsListener listener;
    private boolean running = false;
    private long lastFrameTimeNanos = 0L;
    private long lastEmitNanos = 0L;
    private float smoothedFrameMs = 0f;

    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) {
                return;
            }
            if (lastFrameTimeNanos != 0L) {
                float deltaMs = (frameTimeNanos - lastFrameTimeNanos) / 1_000_000f;
                if (deltaMs > 0.5f && deltaMs < 250f) {
                    smoothedFrameMs = smoothedFrameMs == 0f
                            ? deltaMs
                            : (smoothedFrameMs * 0.85f) + (deltaMs * 0.15f);
                }
            }
            lastFrameTimeNanos = frameTimeNanos;

            if (frameTimeNanos - lastEmitNanos >= 250_000_000L) {
                lastEmitNanos = frameTimeNanos;
                listener.onMetricsUpdated(captureSnapshot());
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    public HardwareMonitor(Context context, FrameStatsListener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        lastFrameTimeNanos = 0L;
        lastEmitNanos = 0L;
        listener.onMetricsUpdated(captureSnapshot());
        Choreographer.getInstance().postFrameCallback(frameCallback);
    }

    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        Choreographer.getInstance().removeFrameCallback(frameCallback);
    }

    public DisplayMetricsSnapshot captureSnapshot() {
        Display display = resolveDefaultDisplay();
        float refreshHz = 60.0f;
        int widthPx = 0;
        int heightPx = 0;

        if (display != null) {
            Display.Mode mode = display.getMode();
            if (mode != null) {
                refreshHz = mode.getRefreshRate();
                widthPx = mode.getPhysicalWidth();
                heightPx = mode.getPhysicalHeight();
            } else {
                refreshHz = display.getRefreshRate();
            }
        }

        float frameMs = smoothedFrameMs > 0f ? smoothedFrameMs : (1000f / Math.max(refreshHz, 1f));
        float appFps = smoothedFrameMs > 0f ? Math.min(refreshHz, 1000f / smoothedFrameMs) : 0f;
        return new DisplayMetricsSnapshot(refreshHz, widthPx, heightPx, frameMs, appFps);
    }

    private Display resolveDefaultDisplay() {
        DisplayManager dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        if (dm != null) {
            Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
            if (d != null) {
                return d;
            }
        }
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (wm != null) {
            // Fallback for older devices when DisplayManager returns null
            @SuppressWarnings("deprecation")
            Display d = wm.getDefaultDisplay();
            return d;
        }
        return null;
    }

    public static String getDeviceHardwareSummary() {
        return String.format(
                Locale.US,
                "%s %s | ANDROID %s (API %d)",
                Build.MANUFACTURER.toUpperCase(Locale.US),
                Build.MODEL.toUpperCase(Locale.US),
                Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT
        );
    }
}
