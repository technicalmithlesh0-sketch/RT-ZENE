package com.example;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.auth.KeyAuthManager;
import com.example.data.PrefsManager;
import com.example.diagnostics.HardwareMonitor;
import com.example.telemetry.AuthorizedTelemetryProvider;
import com.example.telemetry.DefaultTelemetryAdapter;
import com.example.telemetry.TelemetrySnapshot;
import com.example.views.CrosshairView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main tactical console & VIP gateway for RT ZENE.
 * Engineered for Android 15 compliance and hardware-verified diagnostics.
 */
public class MainActivity extends ComponentActivity {

    private static final int[] SWATCH_COLORS = new int[] {
            Color.parseColor("#FF00F0FF"), // Electric Cyan
            Color.parseColor("#FFFF1E42"), // Neon Crimson
            Color.parseColor("#FF00E676"), // Emerald
            Color.parseColor("#FFFFB300"), // Amber
            Color.parseColor("#FFFFFFFF")  // White
    };

    private static final String[] SWATCH_LABELS = new String[] {
            "Electric Cyan color",
            "Neon Crimson color",
            "Emerald Green color",
            "Tactical Amber color",
            "Pure White color"
    };

    private PrefsManager prefsManager;
    private HardwareMonitor hardwareMonitor;
    private final AuthorizedTelemetryProvider telemetryProvider = new DefaultTelemetryAdapter();

    // Header & Auth views
    private TextView tvSessionBadge;
    private View vipLoginContainer;
    private View dashboardContainer;
    private EditText etActivationKey;
    private TextView tvAuthStatus;

    // Overlay engine views
    private TextView tvOverlayEngineState;
    private TextView tvOverlayPermStatus;
    private Button btnGrantOverlayPerm;
    private View rowNotificationPermission;
    private TextView tvNotifPermStatus;
    private Button btnGrantNotifPerm;
    private Button btnToggleOverlay;

    // Crosshair & FOV views
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch switchCrosshair;
    private CrosshairView previewCrosshairView;
    private SeekBar seekCrosshairSize;
    private TextView tvCrosshairSizeVal;
    private SeekBar seekCrosshairStroke;
    private TextView tvCrosshairStrokeVal;
    private LinearLayout llCrosshairColors;

    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch switchFov;
    private SeekBar seekFovRadius;
    private TextView tvFovRadiusVal;
    private LinearLayout llFovColors;

    // Trainer, Hardware HUD & Telemetry views
    private TextView tvLastDrillStats;
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private Switch switchHudOverlay;
    private TextView tvHardwareModel;
    private TextView tvDisplayRefreshRate;
    private TextView tvAppFrameMetrics;
    private TextView tvTelemetryStatus;

    private final List<View> crosshairSwatchViews = new ArrayList<>();
    private final List<View> fovSwatchViews = new ArrayList<>();
    private boolean isSyncingUi = false;

    private final ActivityResultLauncher<Intent> overlayPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> refreshPermissionAndOverlayStatus()
            );

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> refreshPermissionAndOverlayStatus()
            );

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsChangeListener =
            (sharedPreferences, key) -> syncDashboardFromPrefs();

    private final AuthorizedTelemetryProvider.TelemetryListener telemetryListener =
            new AuthorizedTelemetryProvider.TelemetryListener() {
                @Override
                public void onTelemetryUpdated(TelemetrySnapshot snapshot) {
                    runOnUiThread(() -> {
                        if (tvTelemetryStatus != null) {
                            tvTelemetryStatus.setText(String.format(
                                    Locale.US,
                                    "ADAPTER: %s // %s",
                                    snapshot.sdkVersion,
                                    snapshot.sessionState
                            ));
                        }
                    });
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        prefsManager = new PrefsManager(this);
        setupWindowInsetsAndResponsiveWidth();
        bindViews();
        buildColorSwatches();
        setupListeners();
        setupHardwareMonitor();

        syncAuthAndDashboardVisibility();
        syncDashboardFromPrefs();
    }

    private void setupWindowInsetsAndResponsiveWidth() {
        ScrollView scrollView = findViewById(R.id.mainScrollView);
        LinearLayout contentColumn = findViewById(R.id.contentColumn);

        float density = getResources().getDisplayMetrics().density;
        int basePadH = Math.round(16 * density);
        int basePadTop = Math.round(16 * density);
        int basePadBottom = Math.round(28 * density);

        ViewCompat.setOnApplyWindowInsetsListener(scrollView, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    bars.left,
                    bars.top,
                    bars.right,
                    bars.bottom
            );
            return insets;
        });

        contentColumn.setPadding(basePadH, basePadTop, basePadH, basePadBottom);

        // Constrain content column to 600dp max on tablets / foldables
        int screenWidthDp = Math.round(getResources().getDisplayMetrics().widthPixels / density);
        if (screenWidthDp > 640) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) contentColumn.getLayoutParams();
            lp.width = Math.round(600 * density);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            contentColumn.setLayoutParams(lp);
        }
    }

    private void bindViews() {
        TextView tvHeaderDeviceInfo = findViewById(R.id.tvHeaderDeviceInfo);
        tvHeaderDeviceInfo.setText(String.format(
                Locale.US,
                "ANDROID %s // %s",
                Build.VERSION.RELEASE,
                Build.MODEL.toUpperCase(Locale.US)
        ));

        tvSessionBadge = findViewById(R.id.tvSessionBadge);
        vipLoginContainer = findViewById(R.id.vipLoginContainer);
        dashboardContainer = findViewById(R.id.dashboardContainer);
        etActivationKey = findViewById(R.id.etActivationKey);
        tvAuthStatus = findViewById(R.id.tvAuthStatus);

        tvOverlayEngineState = findViewById(R.id.tvOverlayEngineState);
        tvOverlayPermStatus = findViewById(R.id.tvOverlayPermStatus);
        btnGrantOverlayPerm = findViewById(R.id.btnGrantOverlayPerm);
        rowNotificationPermission = findViewById(R.id.rowNotificationPermission);
        tvNotifPermStatus = findViewById(R.id.tvNotifPermStatus);
        btnGrantNotifPerm = findViewById(R.id.btnGrantNotifPerm);
        btnToggleOverlay = findViewById(R.id.btnToggleOverlay);

        switchCrosshair = findViewById(R.id.switchCrosshair);
        previewCrosshairView = findViewById(R.id.previewCrosshairView);
        seekCrosshairSize = findViewById(R.id.seekCrosshairSize);
        tvCrosshairSizeVal = findViewById(R.id.tvCrosshairSizeVal);
        seekCrosshairStroke = findViewById(R.id.seekCrosshairStroke);
        tvCrosshairStrokeVal = findViewById(R.id.tvCrosshairStrokeVal);
        llCrosshairColors = findViewById(R.id.llCrosshairColors);

        switchFov = findViewById(R.id.switchFov);
        seekFovRadius = findViewById(R.id.seekFovRadius);
        tvFovRadiusVal = findViewById(R.id.tvFovRadiusVal);
        llFovColors = findViewById(R.id.llFovColors);

        tvLastDrillStats = findViewById(R.id.tvLastDrillStats);
        switchHudOverlay = findViewById(R.id.switchHudOverlay);
        tvHardwareModel = findViewById(R.id.tvHardwareModel);
        tvDisplayRefreshRate = findViewById(R.id.tvDisplayRefreshRate);
        tvAppFrameMetrics = findViewById(R.id.tvAppFrameMetrics);
        tvTelemetryStatus = findViewById(R.id.tvTelemetryStatus);

        tvHardwareModel.setText("DEVICE: " + HardwareMonitor.getDeviceHardwareSummary());
    }

    private void buildColorSwatches() {
        llCrosshairColors.removeAllViews();
        llFovColors.removeAllViews();
        crosshairSwatchViews.clear();
        fovSwatchViews.clear();

        int sizePx = Math.round(dpToPx(48f));
        int marginPx = Math.round(dpToPx(6f));

        for (int i = 0; i < SWATCH_COLORS.length; i++) {
            final int color = SWATCH_COLORS[i];
            final String label = SWATCH_LABELS[i];

            FrameLayout chHolder = createSwatchHolder(sizePx, marginPx, color, "Crosshair " + label);
            chHolder.setOnClickListener(v -> prefsManager.setCrosshairColor(color));
            crosshairSwatchViews.add(chHolder);
            llCrosshairColors.addView(chHolder);

            FrameLayout fovHolder = createSwatchHolder(sizePx, marginPx, color, "FOV " + label);
            fovHolder.setOnClickListener(v -> prefsManager.setFovColor(color));
            fovSwatchViews.add(fovHolder);
            llFovColors.addView(fovHolder);
        }
    }

    private FrameLayout createSwatchHolder(int sizePx, int marginPx, int color, String contentDesc) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
        lp.setMargins(0, 0, marginPx, 0);
        holder.setLayoutParams(lp);
        holder.setContentDescription(contentDesc);

        View inner = new View(this);
        int innerSize = Math.round(dpToPx(28f));
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(innerSize, innerSize);
        innerLp.gravity = Gravity.CENTER;
        inner.setLayoutParams(innerLp);
        holder.addView(inner);
        holder.setTag(color);
        return holder;
    }

    private void updateSwatchSelection(List<View> swatches, int selectedColor) {
        for (View holder : swatches) {
            int color = (Integer) holder.getTag();
            boolean selected = (color == selectedColor);

            View inner = ((FrameLayout) holder).getChildAt(0);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            circle.setStroke(
                    Math.round(dpToPx(selected ? 2.5f : 1f)),
                    selected ? Color.WHITE : 0x55FFFFFF
            );
            inner.setBackground(circle);

            if (selected) {
                GradientDrawable outerRing = new GradientDrawable();
                outerRing.setShape(GradientDrawable.OVAL);
                outerRing.setColor(Color.TRANSPARENT);
                outerRing.setStroke(Math.round(dpToPx(1.5f)), color);
                holder.setBackground(outerRing);
            } else {
                holder.setBackground(null);
            }
        }
    }

    private void setupListeners() {
        Button btnVerifyKey = findViewById(R.id.btnVerifyKey);
        Button btnGetKey = findViewById(R.id.btnGetKey);
        Button btnLaunchAimTrainer = findViewById(R.id.btnLaunchAimTrainer);
        Button btnResetDefaults = findViewById(R.id.btnResetDefaults);
        Button btnLogoutSession = findViewById(R.id.btnLogoutSession);

        btnVerifyKey.setOnClickListener(v -> attemptKeyAuthentication());
        btnGetKey.setOnClickListener(v -> generateAndFillLocalKey());

        btnGrantOverlayPerm.setOnClickListener(v -> requestOverlayPermission());
        btnGrantNotifPerm.setOnClickListener(v -> requestNotificationPermission());
        btnToggleOverlay.setOnClickListener(v -> toggleOverlayService());

        switchCrosshair.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setCrosshairEnabled(isChecked);
            }
        });

        seekCrosshairSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isSyncingUi) {
                    prefsManager.setCrosshairSizeDp(progress + 8);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekCrosshairStroke.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isSyncingUi) {
                    prefsManager.setCrosshairStrokeTenths((progress * 5) + 10);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        switchFov.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setFovEnabled(isChecked);
            }
        });

        seekFovRadius.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isSyncingUi) {
                    prefsManager.setFovRadiusDp(progress + 40);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        switchHudOverlay.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingUi) {
                prefsManager.setHudOverlayEnabled(isChecked);
            }
        });

        btnLaunchAimTrainer.setOnClickListener(v ->
                startActivity(new Intent(this, AimTrainerActivity.class))
        );

        btnResetDefaults.setOnClickListener(v -> {
            prefsManager.resetConfigDefaults();
            syncDashboardFromPrefs();
        });

        btnLogoutSession.setOnClickListener(v -> logoutAndResetSession());
    }

    private void setupHardwareMonitor() {
        hardwareMonitor = new HardwareMonitor(this, snapshot -> {
            tvDisplayRefreshRate.setText(String.format(
                    Locale.US,
                    "DISPLAY MODE: %dx%d @ %.1f Hz",
                    snapshot.widthPx,
                    snapshot.heightPx,
                    snapshot.refreshRateHz
            ));
            tvAppFrameMetrics.setText(String.format(
                    Locale.US,
                    "APP CHOREOGRAPHER: %.2f ms (%.1f fps)",
                    snapshot.appFrameTimeMs,
                    snapshot.appFps
            ));
        });
    }

    private void attemptKeyAuthentication() {
        String raw = etActivationKey.getText() != null ? etActivationKey.getText().toString() : "";
        KeyAuthManager.AuthResult result = KeyAuthManager.verifyKey(raw);
        etActivationKey.setText(result.normalizedKey);

        tvAuthStatus.setVisibility(View.VISIBLE);
        tvAuthStatus.setText(result.message);
        tvAuthStatus.setTextColor(getColor(
                result.valid ? R.color.cyber_green : R.color.cyber_crimson
        ));

        if (result.valid) {
            prefsManager.saveAuthenticatedSession(result.normalizedKey);
            syncAuthAndDashboardVisibility();
            refreshPermissionAndOverlayStatus();
        }
    }

    private void generateAndFillLocalKey() {
        String generated = KeyAuthManager.generateLocalAccessKey();
        etActivationKey.setText(generated);
        etActivationKey.setSelection(generated.length());
        tvAuthStatus.setVisibility(View.VISIBLE);
        tvAuthStatus.setTextColor(getColor(R.color.cyber_cyan));
        tvAuthStatus.setText(
                "LOCAL KEY GENERATED (" + generated + "). TAP AUTHENTICATE TO UNLOCK."
        );
    }

    private void logoutAndResetSession() {
        stopOverlayService();
        prefsManager.clearSession();
        etActivationKey.setText("");
        tvAuthStatus.setVisibility(View.VISIBLE);
        tvAuthStatus.setTextColor(getColor(R.color.cyber_amber));
        tvAuthStatus.setText("SESSION CLEARED: ENTER KEY TO RE-AUTHENTICATE.");
        syncAuthAndDashboardVisibility();
    }

    private void syncAuthAndDashboardVisibility() {
        boolean authed = prefsManager.isVipAuthenticated();
        vipLoginContainer.setVisibility(authed ? View.GONE : View.VISIBLE);
        dashboardContainer.setVisibility(authed ? View.VISIBLE : View.GONE);

        tvSessionBadge.setText(authed ? R.string.status_vip_active : R.string.status_locked);
        tvSessionBadge.setTextColor(getColor(
                authed ? R.color.cyber_cyan : R.color.cyber_crimson
        ));

        if (authed && hardwareMonitor != null) {
            hardwareMonitor.start();
        } else if (hardwareMonitor != null) {
            hardwareMonitor.stop();
        }
    }

    private void syncDashboardFromPrefs() {
        isSyncingUi = true;
        try {
            boolean chEnabled = prefsManager.isCrosshairEnabled();
            int chSizeDp = prefsManager.getCrosshairSizeDp();
            int chStrokeTenths = prefsManager.getCrosshairStrokeTenths();
            int chColor = prefsManager.getCrosshairColor();

            switchCrosshair.setChecked(chEnabled);
            seekCrosshairSize.setProgress(Math.max(0, chSizeDp - 8));
            tvCrosshairSizeVal.setText(String.format(Locale.US, "%d dp", chSizeDp));

            int strokeProgress = Math.max(0, (chStrokeTenths - 10) / 5);
            seekCrosshairStroke.setProgress(strokeProgress);
            tvCrosshairStrokeVal.setText(String.format(Locale.US, "%.1f dp", chStrokeTenths / 10f));

            previewCrosshairView.updateStyle(chSizeDp, chStrokeTenths / 10f, chColor);
            previewCrosshairView.setAlpha(chEnabled ? 1.0f : 0.35f);
            updateSwatchSelection(crosshairSwatchViews, chColor);

            boolean fovEnabled = prefsManager.isFovEnabled();
            int fovRadiusDp = prefsManager.getFovRadiusDp();
            int fovColor = prefsManager.getFovColor();

            switchFov.setChecked(fovEnabled);
            seekFovRadius.setProgress(Math.max(0, fovRadiusDp - 40));
            tvFovRadiusVal.setText(String.format(Locale.US, "%d dp", fovRadiusDp));
            updateSwatchSelection(fovSwatchViews, fovColor);

            switchHudOverlay.setChecked(prefsManager.isHudOverlayEnabled());

            int lastAcc = prefsManager.getLastDrillAccuracy();
            if (lastAcc >= 0) {
                tvLastDrillStats.setText(String.format(
                        Locale.US,
                        "LAST SESSION: ACC %d%% | HITS %d | AVG %dms",
                        lastAcc,
                        prefsManager.getLastDrillHits(),
                        prefsManager.getLastDrillAvgMs()
                ));
            } else {
                tvLastDrillStats.setText("LAST SESSION: NO DRILLS RECORDED");
            }

            refreshPermissionAndOverlayStatus();
        } finally {
            isSyncingUi = false;
        }
    }

    private void refreshPermissionAndOverlayStatus() {
        boolean canDraw = Settings.canDrawOverlays(this);
        tvOverlayPermStatus.setText(canDraw
                ? R.string.status_permission_granted
                : R.string.status_permission_required);
        tvOverlayPermStatus.setTextColor(getColor(
                canDraw ? R.color.cyber_green : R.color.cyber_amber
        ));
        btnGrantOverlayPerm.setEnabled(!canDraw);
        btnGrantOverlayPerm.setAlpha(canDraw ? 0.5f : 1.0f);

        boolean needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
        rowNotificationPermission.setVisibility(needsNotifPerm ? View.VISIBLE : View.GONE);
        if (needsNotifPerm) {
            boolean notifGranted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED;
            tvNotifPermStatus.setText(notifGranted
                    ? R.string.status_permission_granted
                    : R.string.status_permission_required);
            tvNotifPermStatus.setTextColor(getColor(
                    notifGranted ? R.color.cyber_green : R.color.cyber_amber
            ));
            btnGrantNotifPerm.setEnabled(!notifGranted);
            btnGrantNotifPerm.setAlpha(notifGranted ? 0.5f : 1.0f);
        }

        boolean running = prefsManager.isOverlayRunning();
        tvOverlayEngineState.setText(running ? "ACTIVE OVERLAY" : "STANDBY");
        tvOverlayEngineState.setTextColor(getColor(
                running ? R.color.cyber_green : R.color.cyber_text_secondary
        ));
        btnToggleOverlay.setText(running
                ? R.string.btn_stop_overlay
                : R.string.btn_start_overlay);
    }

    private void requestOverlayPermission() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
        );
        overlayPermissionLauncher.launch(intent);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void toggleOverlayService() {
        if (!prefsManager.isVipAuthenticated()) {
            return;
        }
        if (prefsManager.isOverlayRunning()) {
            stopOverlayService();
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
            return;
        }
        Intent serviceIntent = new Intent(this, OverlayService.class);
        serviceIntent.setAction(OverlayService.ACTION_START_OVERLAY);
        ContextCompat.startForegroundService(this, serviceIntent);
        prefsManager.setOverlayRunning(true);
        refreshPermissionAndOverlayStatus();
    }

    private void stopOverlayService() {
        Intent stopIntent = new Intent(this, OverlayService.class);
        stopIntent.setAction(OverlayService.ACTION_STOP_OVERLAY);
        stopService(stopIntent);
        prefsManager.setOverlayRunning(false);
        refreshPermissionAndOverlayStatus();
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        prefsManager.registerListener(prefsChangeListener);
        telemetryProvider.registerListener(telemetryListener);
        syncAuthAndDashboardVisibility();
        syncDashboardFromPrefs();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefsManager.unregisterListener(prefsChangeListener);
        telemetryProvider.unregisterListener(telemetryListener);
        if (hardwareMonitor != null) {
            hardwareMonitor.stop();
        }
    }
}
