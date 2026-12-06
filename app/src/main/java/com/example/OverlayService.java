package com.example;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.app.NotificationCompat;

import com.example.data.PrefsManager;
import com.example.diagnostics.HardwareMonitor;
import com.example.views.CrosshairView;
import com.example.views.FovCircleView;

import java.util.Locale;

/**
 * Persistent Android 15 compliant floating overlay service using TYPE_APPLICATION_OVERLAY.
 * Strictly manages singleton window instances and cleans up all attached views in onDestroy().
 */
public class OverlayService extends Service {

    public static final String ACTION_START_OVERLAY = "com.example.action.START_OVERLAY";
    public static final String ACTION_STOP_OVERLAY = "com.example.action.STOP_OVERLAY";

    private static final String CHANNEL_ID = "rt_zene_overlay_channel";
    private static final int NOTIFICATION_ID = 4091;

    private static final int[] RETICLE_COLORS = new int[] {
            Color.parseColor("#FF00F0FF"), // Electric Cyan
            Color.parseColor("#FFFF1E42"), // Neon Crimson
            Color.parseColor("#FF00E676"), // Emerald
            Color.parseColor("#FFFFB300"), // Amber
            Color.parseColor("#FFFFFFFF")  // Pure White
    };

    private WindowManager windowManager;
    private PrefsManager prefsManager;
    private HardwareMonitor hardwareMonitor;

    private CrosshairView crosshairOverlayView;
    private FovCircleView fovOverlayView;
    private View floatingBadgeView;
    private View controlPanelView;
    private View hudChipView;

    private WindowManager.LayoutParams badgeParams;
    private WindowManager.LayoutParams panelParams;
    private WindowManager.LayoutParams hudParams;

    private boolean isPanelExpanded = false;
    private boolean isSyncingUi = false;
    private boolean foregroundStarted = false;
    private int touchSlop = 12;

    // Panel UI refs
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch overlaySwitchCrosshair;
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch overlaySwitchFov;
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch overlaySwitchHud;
    private SeekBar overlaySeekCrosshairSize;
    private SeekBar overlaySeekFovRadius;
    private TextView tvOverlayLiveDiag;
    private TextView tvHudChipMetrics;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (sharedPreferences, key) -> {
                if (prefsManager == null) {
                    return;
                }
                if (!prefsManager.isVipAuthenticated()) {
                    stopOverlayAndSelf();
                    return;
                }
                applyReticleAndFovState();
                applyHudChipState();
                syncPanelControlsFromPrefs();
            };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        prefsManager = new PrefsManager(this);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        createNotificationChannel();

        hardwareMonitor = new HardwareMonitor(this, snapshot -> {
            String diagLine = String.format(
                    Locale.US,
                    "DISP %.0fHz | APP %.1fms (%.0f fps)",
                    snapshot.refreshRateHz,
                    snapshot.appFrameTimeMs,
                    snapshot.appFps
            );
            if (tvOverlayLiveDiag != null) {
                tvOverlayLiveDiag.setText(diagLine);
            }
            if (tvHudChipMetrics != null) {
                tvHudChipMetrics.setText(String.format(
                        Locale.US,
                        "DISP %.0fHz | UI %.1fms",
                        snapshot.refreshRateHz,
                        snapshot.appFrameTimeMs
                ));
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START_OVERLAY;
        if (ACTION_STOP_OVERLAY.equals(action)) {
            stopOverlayAndSelf();
            return START_NOT_STICKY;
        }

        if (!Settings.canDrawOverlays(this) || !prefsManager.isVipAuthenticated()) {
            prefsManager.setOverlayRunning(false);
            stopSelf();
            return START_NOT_STICKY;
        }

        ensureForegroundStarted();
        prefsManager.setOverlayRunning(true);
        prefsManager.registerListener(prefsListener);

        ensureOverlayViewsInitialized();
        applyReticleAndFovState();
        applyHudChipState();
        syncPanelControlsFromPrefs();
        updateHardwareMonitorState();

        return START_STICKY;
    }

    private void ensureForegroundStarted() {
        if (foregroundStarted) {
            return;
        }
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        foregroundStarted = true;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notif_channel_desc));
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPending = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, OverlayService.class);
        stopIntent.setAction(ACTION_STOP_OVERLAY);
        PendingIntent stopPending = PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_rt_badge)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_body))
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(contentPending)
                .addAction(0, getString(R.string.notif_action_stop), stopPending)
                .build();
    }

    private int resolveOverlayWindowType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        @SuppressWarnings("deprecation")
        int legacyType = WindowManager.LayoutParams.TYPE_PHONE;
        return legacyType;
    }

    private WindowManager.LayoutParams createFullCenterPassthroughParams() {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                resolveOverlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.CENTER;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    @SuppressLint("InflateParams")
    private void ensureOverlayViewsInitialized() {
        if (windowManager == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);

        // 1. Singleton FOV Circle layer (below crosshair)
        if (fovOverlayView == null) {
            fovOverlayView = new FovCircleView(this);
            safeAddView(fovOverlayView, createFullCenterPassthroughParams());
        }

        // 2. Singleton Crosshair layer
        if (crosshairOverlayView == null) {
            crosshairOverlayView = new CrosshairView(this);
            safeAddView(crosshairOverlayView, createFullCenterPassthroughParams());
        }

        // 3. Singleton Floating Badge
        if (floatingBadgeView == null) {
            floatingBadgeView = inflater.inflate(R.layout.overlay_floating_badge, null);
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int defaultX = Math.max(24, dm.widthPixels - (int) (72 * dm.density));
            int defaultY = Math.max(120, dm.heightPixels / 4);

            badgeParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    resolveOverlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
            );
            badgeParams.gravity = Gravity.TOP | Gravity.START;
            badgeParams.x = prefsManager.getBadgeX(defaultX);
            badgeParams.y = prefsManager.getBadgeY(defaultY);
            wireBadgeTouch(floatingBadgeView);
            safeAddView(floatingBadgeView, badgeParams);
        }

        // 4. Singleton Control Panel (starts hidden until badge tapped)
        if (controlPanelView == null) {
            controlPanelView = inflater.inflate(R.layout.overlay_control_panel, null);
            panelParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    resolveOverlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
            );
            panelParams.gravity = Gravity.TOP | Gravity.START;
            panelParams.x = 32;
            panelParams.y = 140;
            wireControlPanelViews(controlPanelView);
            controlPanelView.setVisibility(isPanelExpanded ? View.VISIBLE : View.GONE);
            safeAddView(controlPanelView, panelParams);
        }

        // 5. Singleton Diagnostics HUD Chip
        if (hudChipView == null) {
            hudChipView = inflater.inflate(R.layout.overlay_hud_chip, null);
            tvHudChipMetrics = hudChipView.findViewById(R.id.tvHudChipMetrics);
            hudParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    resolveOverlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
            );
            hudParams.gravity = Gravity.TOP | Gravity.START;
            hudParams.x = 24;
            hudParams.y = 64;
            wireDraggableView(hudChipView, hudParams, false);
            safeAddView(hudChipView, hudParams);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void wireBadgeTouch(View badge) {
        badge.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float downRawX;
            private float downRawY;
            private boolean dragged;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = badgeParams.x;
                        initialY = badgeParams.y;
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (Math.hypot(dx, dy) > touchSlop) {
                            dragged = true;
                        }
                        if (dragged) {
                            badgeParams.x = initialX + Math.round(dx);
                            badgeParams.y = initialY + Math.round(dy);
                            safeUpdateViewLayout(badge, badgeParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (dragged) {
                            prefsManager.saveBadgePosition(badgeParams.x, badgeParams.y);
                        } else {
                            toggleExpandedPanel(true);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void wireDraggableView(
            View dragHandle,
            WindowManager.LayoutParams targetParams,
            boolean isPanel
    ) {
        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float downRawX;
            private float downRawY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                View targetView = isPanel ? controlPanelView : dragHandle;
                if (targetView == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = targetParams.x;
                        initialY = targetParams.y;
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        targetParams.x = initialX + Math.round(event.getRawX() - downRawX);
                        targetParams.y = initialY + Math.round(event.getRawY() - downRawY);
                        safeUpdateViewLayout(targetView, targetParams);
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void wireControlPanelViews(View panel) {
        View dragHeader = panel.findViewById(R.id.overlayHeaderDrag);
        wireDraggableView(dragHeader, panelParams, true);

        Button btnCollapse = panel.findViewById(R.id.btnOverlayCollapse);
        Button btnStop = panel.findViewById(R.id.btnOverlayStop);
        Button btnCycleColor = panel.findViewById(R.id.btnOverlayCycleColor);
        Button btnOpenApp = panel.findViewById(R.id.btnOverlayOpenApp);

        overlaySwitchCrosshair = panel.findViewById(R.id.overlaySwitchCrosshair);
        overlaySeekCrosshairSize = panel.findViewById(R.id.overlaySeekCrosshairSize);
        overlaySwitchFov = panel.findViewById(R.id.overlaySwitchFov);
        overlaySeekFovRadius = panel.findViewById(R.id.overlaySeekFovRadius);
        overlaySwitchHud = panel.findViewById(R.id.overlaySwitchHud);
        tvOverlayLiveDiag = panel.findViewById(R.id.tvOverlayLiveDiag);

        btnCollapse.setOnClickListener(v -> toggleExpandedPanel(false));
        btnStop.setOnClickListener(v -> stopOverlayAndSelf());

        btnCycleColor.setOnClickListener(v -> {
            int current = prefsManager.getCrosshairColor();
            int nextIndex = 0;
            for (int i = 0; i < RETICLE_COLORS.length; i++) {
                if (RETICLE_COLORS[i] == current) {
                    nextIndex = (i + 1) % RETICLE_COLORS.length;
                    break;
                }
            }
            int nextColor = RETICLE_COLORS[nextIndex];
            prefsManager.setCrosshairColor(nextColor);
            prefsManager.setFovColor(nextColor);
        });

        btnOpenApp.setOnClickListener(v -> {
            toggleExpandedPanel(false);
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });

        overlaySwitchCrosshair.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setCrosshairEnabled(isChecked);
            }
        });

        overlaySeekCrosshairSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isSyncingUi) {
                    prefsManager.setCrosshairSizeDp(progress + 8);
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        overlaySwitchFov.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setFovEnabled(isChecked);
            }
        });

        overlaySeekFovRadius.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isSyncingUi) {
                    prefsManager.setFovRadiusDp(progress + 40);
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        overlaySwitchHud.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setHudOverlayEnabled(isChecked);
            }
        });
    }

    private void toggleExpandedPanel(boolean expand) {
        isPanelExpanded = expand;
        if (floatingBadgeView != null) {
            floatingBadgeView.setVisibility(expand ? View.GONE : View.VISIBLE);
        }
        if (controlPanelView != null) {
            if (expand && badgeParams != null && panelParams != null) {
                DisplayMetrics dm = getResources().getDisplayMetrics();
                int panelWidthPx = Math.round(304 * dm.density);
                panelParams.x = Math.max(16, Math.min(badgeParams.x, dm.widthPixels - panelWidthPx - 16));
                panelParams.y = Math.max(48, Math.min(badgeParams.y, dm.heightPixels / 2));
                safeUpdateViewLayout(controlPanelView, panelParams);
            }
            controlPanelView.setVisibility(expand ? View.VISIBLE : View.GONE);
        }
        updateHardwareMonitorState();
    }

    private void applyReticleAndFovState() {
        if (crosshairOverlayView != null) {
            crosshairOverlayView.updateStyle(
                    prefsManager.getCrosshairSizeDp(),
                    prefsManager.getCrosshairStrokeTenths() / 10f,
                    prefsManager.getCrosshairColor()
            );
            crosshairOverlayView.setVisibility(
                    prefsManager.isCrosshairEnabled() ? View.VISIBLE : View.GONE
            );
        }
        if (fovOverlayView != null) {
            fovOverlayView.updateStyle(
                    prefsManager.getFovRadiusDp(),
                    prefsManager.getFovColor()
            );
            fovOverlayView.setVisibility(
                    prefsManager.isFovEnabled() ? View.VISIBLE : View.GONE
            );
        }
    }

    private void applyHudChipState() {
        if (hudChipView != null) {
            hudChipView.setVisibility(
                    prefsManager.isHudOverlayEnabled() ? View.VISIBLE : View.GONE
            );
        }
        updateHardwareMonitorState();
    }

    private void syncPanelControlsFromPrefs() {
        if (controlPanelView == null) {
            return;
        }
        isSyncingUi = true;
        try {
            if (overlaySwitchCrosshair != null) {
                overlaySwitchCrosshair.setChecked(prefsManager.isCrosshairEnabled());
            }
            if (overlaySeekCrosshairSize != null) {
                overlaySeekCrosshairSize.setProgress(
                        Math.max(0, prefsManager.getCrosshairSizeDp() - 8)
                );
            }
            if (overlaySwitchFov != null) {
                overlaySwitchFov.setChecked(prefsManager.isFovEnabled());
            }
            if (overlaySeekFovRadius != null) {
                overlaySeekFovRadius.setProgress(
                        Math.max(0, prefsManager.getFovRadiusDp() - 40)
                );
            }
            if (overlaySwitchHud != null) {
                overlaySwitchHud.setChecked(prefsManager.isHudOverlayEnabled());
            }
        } finally {
            isSyncingUi = false;
        }
    }

    private void updateHardwareMonitorState() {
        if (hardwareMonitor == null || prefsManager == null) {
            return;
        }
        boolean shouldRun = isPanelExpanded || prefsManager.isHudOverlayEnabled();
        if (shouldRun) {
            hardwareMonitor.start();
        } else {
            hardwareMonitor.stop();
        }
    }

    private void safeAddView(View view, WindowManager.LayoutParams params) {
        if (windowManager == null || view == null || view.isAttachedToWindow()) {
            return;
        }
        try {
            windowManager.addView(view, params);
        } catch (Exception ignored) {
        }
    }

    private void safeUpdateViewLayout(View view, WindowManager.LayoutParams params) {
        if (windowManager == null || view == null || !view.isAttachedToWindow()) {
            return;
        }
        try {
            windowManager.updateViewLayout(view, params);
        } catch (Exception ignored) {
        }
    }

    private void safeRemoveView(View view) {
        if (windowManager == null || view == null) {
            return;
        }
        try {
            if (view.isAttachedToWindow()) {
                windowManager.removeViewImmediate(view);
            }
        } catch (Exception ignored) {
        }
    }

    private void stopOverlayAndSelf() {
        if (prefsManager != null) {
            prefsManager.setOverlayRunning(false);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        foregroundStarted = false;
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (prefsManager != null) {
            prefsManager.unregisterListener(prefsListener);
            prefsManager.setOverlayRunning(false);
        }
        if (hardwareMonitor != null) {
            hardwareMonitor.stop();
        }
        safeRemoveView(crosshairOverlayView);
        safeRemoveView(fovOverlayView);
        safeRemoveView(floatingBadgeView);
        safeRemoveView(controlPanelView);
        safeRemoveView(hudChipView);

        crosshairOverlayView = null;
        fovOverlayView = null;
        floatingBadgeView = null;
        controlPanelView = null;
        hudChipView = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
