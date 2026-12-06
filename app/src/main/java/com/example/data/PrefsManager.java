package com.example.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public final class PrefsManager {

    private static final String PREFS_NAME = "rt_zene_prefs";

    public static final String KEY_VIP_AUTH = "vip_authenticated";
    public static final String KEY_ACTIVATED_KEY = "activated_key";
    public static final String KEY_SESSION_TS = "session_timestamp";

    public static final String KEY_CROSSHAIR_ENABLED = "crosshair_enabled";
    public static final String KEY_CROSSHAIR_SIZE_DP = "crosshair_size_dp";
    public static final String KEY_CROSSHAIR_STROKE_TENTHS = "crosshair_stroke_tenths";
    public static final String KEY_CROSSHAIR_COLOR = "crosshair_color";

    public static final String KEY_FOV_ENABLED = "fov_enabled";
    public static final String KEY_FOV_RADIUS_DP = "fov_radius_dp";
    public static final String KEY_FOV_COLOR = "fov_color";

    public static final String KEY_HUD_OVERLAY_ENABLED = "hud_overlay_enabled";
    public static final String KEY_OVERLAY_RUNNING = "overlay_running";

    public static final String KEY_BADGE_X = "badge_x";
    public static final String KEY_BADGE_Y = "badge_y";

    public static final String KEY_DRILL_ACCURACY = "drill_accuracy";
    public static final String KEY_DRILL_HITS = "drill_hits";
    public static final String KEY_DRILL_AVG_MS = "drill_avg_ms";

    public static final int DEFAULT_CROSSHAIR_SIZE_DP = 22;
    public static final int DEFAULT_CROSSHAIR_STROKE_TENTHS = 25;
    public static final int DEFAULT_CROSSHAIR_COLOR = Color.parseColor("#FF00F0FF");
    public static final int DEFAULT_FOV_RADIUS_DP = 110;
    public static final int DEFAULT_FOV_COLOR = Color.parseColor("#FFFF1E42");

    private final SharedPreferences prefs;

    public PrefsManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }

    public boolean isVipAuthenticated() {
        return prefs.getBoolean(KEY_VIP_AUTH, false);
    }

    public String getActivatedKey() {
        return prefs.getString(KEY_ACTIVATED_KEY, "");
    }

    public void saveAuthenticatedSession(String key) {
        prefs.edit()
                .putBoolean(KEY_VIP_AUTH, true)
                .putString(KEY_ACTIVATED_KEY, key)
                .putLong(KEY_SESSION_TS, System.currentTimeMillis())
                .apply();
    }

    public void clearSession() {
        prefs.edit()
                .putBoolean(KEY_VIP_AUTH, false)
                .remove(KEY_ACTIVATED_KEY)
                .remove(KEY_SESSION_TS)
                .putBoolean(KEY_OVERLAY_RUNNING, false)
                .apply();
    }

    public boolean isCrosshairEnabled() {
        return prefs.getBoolean(KEY_CROSSHAIR_ENABLED, true);
    }

    public void setCrosshairEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CROSSHAIR_ENABLED, enabled).apply();
    }

    public int getCrosshairSizeDp() {
        return prefs.getInt(KEY_CROSSHAIR_SIZE_DP, DEFAULT_CROSSHAIR_SIZE_DP);
    }

    public void setCrosshairSizeDp(int sizeDp) {
        prefs.edit().putInt(KEY_CROSSHAIR_SIZE_DP, sizeDp).apply();
    }

    public int getCrosshairStrokeTenths() {
        return prefs.getInt(KEY_CROSSHAIR_STROKE_TENTHS, DEFAULT_CROSSHAIR_STROKE_TENTHS);
    }

    public void setCrosshairStrokeTenths(int tenths) {
        prefs.edit().putInt(KEY_CROSSHAIR_STROKE_TENTHS, tenths).apply();
    }

    public int getCrosshairColor() {
        return prefs.getInt(KEY_CROSSHAIR_COLOR, DEFAULT_CROSSHAIR_COLOR);
    }

    public void setCrosshairColor(int color) {
        prefs.edit().putInt(KEY_CROSSHAIR_COLOR, color).apply();
    }

    public boolean isFovEnabled() {
        return prefs.getBoolean(KEY_FOV_ENABLED, false);
    }

    public void setFovEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FOV_ENABLED, enabled).apply();
    }

    public int getFovRadiusDp() {
        return prefs.getInt(KEY_FOV_RADIUS_DP, DEFAULT_FOV_RADIUS_DP);
    }

    public void setFovRadiusDp(int radiusDp) {
        prefs.edit().putInt(KEY_FOV_RADIUS_DP, radiusDp).apply();
    }

    public int getFovColor() {
        return prefs.getInt(KEY_FOV_COLOR, DEFAULT_FOV_COLOR);
    }

    public void setFovColor(int color) {
        prefs.edit().putInt(KEY_FOV_COLOR, color).apply();
    }

    public boolean isHudOverlayEnabled() {
        return prefs.getBoolean(KEY_HUD_OVERLAY_ENABLED, false);
    }

    public void setHudOverlayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HUD_OVERLAY_ENABLED, enabled).apply();
    }

    public boolean isOverlayRunning() {
        return prefs.getBoolean(KEY_OVERLAY_RUNNING, false);
    }

    public void setOverlayRunning(boolean running) {
        prefs.edit().putBoolean(KEY_OVERLAY_RUNNING, running).apply();
    }

    public int getBadgeX(int fallback) {
        return prefs.getInt(KEY_BADGE_X, fallback);
    }

    public int getBadgeY(int fallback) {
        return prefs.getInt(KEY_BADGE_Y, fallback);
    }

    public void saveBadgePosition(int x, int y) {
        prefs.edit().putInt(KEY_BADGE_X, x).putInt(KEY_BADGE_Y, y).apply();
    }

    public void saveDrillStats(int accuracyPercent, int hits, long avgReactionMs) {
        prefs.edit()
                .putInt(KEY_DRILL_ACCURACY, accuracyPercent)
                .putInt(KEY_DRILL_HITS, hits)
                .putLong(KEY_DRILL_AVG_MS, avgReactionMs)
                .apply();
    }

    public int getLastDrillAccuracy() {
        return prefs.getInt(KEY_DRILL_ACCURACY, -1);
    }

    public int getLastDrillHits() {
        return prefs.getInt(KEY_DRILL_HITS, 0);
    }

    public long getLastDrillAvgMs() {
        return prefs.getLong(KEY_DRILL_AVG_MS, 0L);
    }

    public void resetConfigDefaults() {
        prefs.edit()
                .putBoolean(KEY_CROSSHAIR_ENABLED, true)
                .putInt(KEY_CROSSHAIR_SIZE_DP, DEFAULT_CROSSHAIR_SIZE_DP)
                .putInt(KEY_CROSSHAIR_STROKE_TENTHS, DEFAULT_CROSSHAIR_STROKE_TENTHS)
                .putInt(KEY_CROSSHAIR_COLOR, DEFAULT_CROSSHAIR_COLOR)
                .putBoolean(KEY_FOV_ENABLED, false)
                .putInt(KEY_FOV_RADIUS_DP, DEFAULT_FOV_RADIUS_DP)
                .putInt(KEY_FOV_COLOR, DEFAULT_FOV_COLOR)
                .putBoolean(KEY_HUD_OVERLAY_ENABLED, false)
                .apply();
    }
}
