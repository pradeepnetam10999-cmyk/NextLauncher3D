package com.nextlauncher3d.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.nextlauncher3d.R;

import java.io.File;

/**
 * Central preference engine for Next Launcher 3D v6.0 ("Global Shade & iOS Glass 3D"):
 * - 8 HD 3D Themes + Custom Gallery Wallpaper + System Wallpaper mode
 * - Complete App Open/Close Animations with generous smooth close feel (no abrupt cut!)
 * - 7 True 3D Page Transitions
 * - Dock Styles: Pure Clean Dock (no box/no glass) & Customizable iOS Glass 3D Dock
 * - Global Windows Shade Over All Apps + Hide System Status Bar on Home toggle
 */
public class ThemeManager {
    private static final String PREFS = "next_launcher_3d_v6_prefs";
    private static final String KEY_THEME = "theme_index";
    private static final String KEY_WP_MODE = "wallpaper_mode";
    private static final String KEY_CUSTOM_WP_PATH = "custom_wallpaper_path";
    private static final String KEY_TRANSITION = "page_transition_mode";
    private static final String KEY_APP_ANIM = "app_open_close_anim";
    private static final String KEY_ANIM_SPEED = "anim_speed_mode";
    private static final String KEY_ICON_SHAPE = "icon_shape";
    private static final String KEY_SOUND = "sound_fx_enabled";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_TILT_PARALLAX = "tilt_parallax";
    private static final String KEY_LIVE_FX = "live_ambient_fx";
    private static final String KEY_PERF_BOOST = "performance_boost_mode";
    private static final String KEY_WIDGET_LIST = "home_widgets_json_v9";
    private static final String KEY_DEFAULT_HOME_PAGE = "default_home_page_v9";
    private static final String KEY_DOCK_STYLE = "dock_style_mode";
    private static final String KEY_DOCK_GLASS_ALPHA = "dock_glass_alpha";
    private static final String KEY_DOCK_RADIUS_DP = "dock_radius_dp";
    private static final String KEY_DOCK_SLOT_PREFIX = "dock_slot_app_";
    private static final String KEY_WIN_SHADE = "windows_shade_enabled";
    private static final String KEY_GLOBAL_SHADE = "global_shade_service_v10";
    private static final String KEY_HIDE_SYS_STATUS = "hide_system_status_bar_v7";
    private static final String KEY_DISCOVER_PAGE = "discover_page_enabled";
    private static final String KEY_SHADE_ZONE = "shade_trigger_zone";
    private static final String KEY_SHADE_HEIGHT_DP = "shade_trigger_height_dp_v11";
    private static final String KEY_SHADE_EDGE_LINE = "shade_show_edge_line";
    private static final String KEY_SHADE_BOOT = "shade_auto_start_boot";
    private static final String KEY_HOME_MODE = "launcher_home_mode_v11";
    private static final String KEY_RECENT_APPS = "recent_apps_json_v11";
    private static final String KEY_DRAWER_GROUPS = "drawer_groups_json_v11";

    public static final int HOME_MODE_DRAWER = 0;       // With App Drawer (+ Recent Apps & Drawer Groups)
    public static final int HOME_MODE_ALL_ON_HOME = 1;  // No App Drawer (All apps smart-grouped on Home)
    public static final String[] HOME_MODE_NAMES = {
            "With App Drawer (Recents + Groups)",
            "No App Drawer (Smart Grouped Home)"
    };

    public static final int SHADE_ZONE_FULL = 0;
    public static final int SHADE_ZONE_CENTER = 1;
    public static final int SHADE_ZONE_LEFT = 2;
    public static final int SHADE_ZONE_RIGHT = 3;
    public static final String[] SHADE_ZONE_NAMES = {"Full Width", "Center", "Left Half", "Right Half"};

    public static final int DOCK_STYLE_CLEAN = 0;      // Pure simple icons — NO box, NO border, NO glass!
    public static final int DOCK_STYLE_IOS_GLASS = 1;  // Frosted iOS Glass 3D Dock with lifting lens orb!
    public static final String[] DOCK_STYLE_NAMES = {
            "Clean Dock (No Box / No Glass)",
            "iOS Glass 3D Dock (Frosted & Customizable)"
    };

    public static final int WP_MODE_THEME = 0;
    public static final int WP_MODE_CUSTOM = 1;
    public static final int WP_MODE_SYSTEM = 2;

    public static final int APP_ANIM_SPRING_ZOOM = 0;
    public static final int APP_ANIM_IOS_FLUID = 1;
    public static final int APP_ANIM_CARD_SLIDE = 2;
    public static final int APP_ANIM_ORB_MORPH = 3;
    public static final int APP_ANIM_CUBE_FLIP = 4;
    public static final int APP_ANIM_GLIDE_FADE = 5;

    public static final String[] APP_ANIM_NAMES = {
            "Elastic Spring Zoom",
            "Fluid iOS Expand",
            "Parallax Card Slide",
            "Morph Orb Burst",
            "3D Cube Flip",
            "Glide Fade (Fast)"
    };

    public static final String[] APP_ANIM_DESCS = {
            "Smooth spring expand from exact icon & lush slow spring collapse back inside",
            "Silky bottom-up full-screen expand & rounded-corner morph from icon & reverse",
            "Layered peeking card slides sideways with 3D depth scaling on open & close",
            "Glowing circular orb bursts out of tapped icon & slowly contracts back inside",
            "Classic Next Launcher 3D perspective flip open & smooth fold back to icon",
            "Minimal clean fade + scale transition"
    };

    // Rich smooth durations — closing is intentionally ~20% slower so you FEEL the close animation!
    public static final String[] SPEED_NAMES = {
            "Snappy (0.45s / 0.55s)",
            "Smooth (0.70s / 0.85s)",
            "Lush Feel (0.95s / 1.15s)",
            "Cinematic (1.25s / 1.45s)"
    };
    private static final long[] BASE_OPEN_MS  = {450L, 700L, 950L, 1250L};
    private static final long[] BASE_CLOSE_MS = {550L, 850L, 1150L, 1450L};

    public static final int SHAPE_ORIGINAL = 0;
    public static final int SHAPE_SQUIRCLE = 1;
    public static final int SHAPE_CIRCLE = 2;
    public static final int SHAPE_HEXAGON = 3;
    public static final int SHAPE_DIAMOND = 4;

    public static final String[] SHAPE_NAMES = {
            "Original Icon (No Shape)",
            "Cyber Squircle",
            "Orb Circle",
            "Hexagon 3D",
            "Diamond Frame"
    };

    public static final class ThemeSpec {
        public final String name;
        public final int wallpaperRes;
        public final int accentColor;
        public final int secondaryColor;

        ThemeSpec(String name, int wallpaperRes, String accentHex, String secondaryHex) {
            this.name = name;
            this.wallpaperRes = wallpaperRes;
            this.accentColor = Color.parseColor(accentHex);
            this.secondaryColor = Color.parseColor(secondaryHex);
        }
    }

    public static final ThemeSpec[] THEMES = {
            new ThemeSpec("Cyber Nebula",     R.drawable.wp_cyber_nebula,     "#00E5FF", "#2979FF"),
            new ThemeSpec("Quantum Aurora",   R.drawable.wp_quantum_aurora,   "#26F0C8", "#9D4EDD"),
            new ThemeSpec("Solar Gold 3D",    R.drawable.wp_solar_gold,       "#FFB300", "#FF6D00"),
            new ThemeSpec("Crimson Matrix",   R.drawable.wp_crimson_matrix,   "#FF2E63", "#FF4081"),
            new ThemeSpec("Deep Void Glass",  R.drawable.wp_deep_void,        "#4FC3F7", "#536DFE"),
            new ThemeSpec("Emerald Cyber",    R.drawable.wp_emerald_tech,     "#00E676", "#00BCD4"),
            new ThemeSpec("Violet Hyperloop", R.drawable.wp_violet_hyperloop, "#B388FF", "#E040FB"),
            new ThemeSpec("Arctic Cyber",     R.drawable.wp_arctic_cyber,     "#80D8FF", "#CFD8DC")
    };

    private final SharedPreferences prefs;

    public ThemeManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public int getThemeIndex() {
        int i = prefs.getInt(KEY_THEME, 0);
        return (i >= 0 && i < THEMES.length) ? i : 0;
    }
    public void setThemeIndex(int idx) {
        prefs.edit().putInt(KEY_THEME, Math.max(0, Math.min(THEMES.length - 1, idx)))
                .putInt(KEY_WP_MODE, WP_MODE_THEME).apply();
    }
    public ThemeSpec getActiveTheme() { return THEMES[getThemeIndex()]; }
    public int getAccentColor() { return getActiveTheme().accentColor; }
    public int getSecondaryColor() { return getActiveTheme().secondaryColor; }

    public int getWallpaperMode() { return prefs.getInt(KEY_WP_MODE, WP_MODE_THEME); }
    public void setWallpaperMode(int mode) { prefs.edit().putInt(KEY_WP_MODE, mode).apply(); }

    public String getCustomWallpaperPath() {
        String p = prefs.getString(KEY_CUSTOM_WP_PATH, null);
        return (p != null && new File(p).exists()) ? p : null;
    }
    public void setCustomWallpaperPath(String path) {
        prefs.edit().putString(KEY_CUSTOM_WP_PATH, path).putInt(KEY_WP_MODE, WP_MODE_CUSTOM).apply();
    }

    public int getAppAnimStyle() {
        int i = prefs.getInt(KEY_APP_ANIM, APP_ANIM_SPRING_ZOOM);
        return (i >= 0 && i < APP_ANIM_NAMES.length) ? i : 0;
    }
    public void setAppAnimStyle(int style) { prefs.edit().putInt(KEY_APP_ANIM, style).apply(); }

    public int getAnimSpeedMode() {
        int i = prefs.getInt(KEY_ANIM_SPEED, 2); // Default: Lush Feel (0.95s open / 1.15s close!)
        return (i >= 0 && i < SPEED_NAMES.length) ? i : 2;
    }
    public void setAnimSpeedMode(int mode) { prefs.edit().putInt(KEY_ANIM_SPEED, mode).apply(); }
    public long getAppOpenDurationMs() { return BASE_OPEN_MS[getAnimSpeedMode()]; }
    public long getAppCloseDurationMs() { return BASE_CLOSE_MS[getAnimSpeedMode()]; }

    public int getTransitionMode() { return prefs.getInt(KEY_TRANSITION, 1); }
    public void setTransitionMode(int mode) { prefs.edit().putInt(KEY_TRANSITION, mode).apply(); }

    public int getIconShape() { return prefs.getInt(KEY_ICON_SHAPE, SHAPE_ORIGINAL); }
    public void setIconShape(int shape) { prefs.edit().putInt(KEY_ICON_SHAPE, shape).apply(); }

    public boolean isSoundEnabled() { return prefs.getBoolean(KEY_SOUND, false); }
    public void setSoundEnabled(boolean on) { prefs.edit().putBoolean(KEY_SOUND, on).apply(); }

    public boolean isShowLabels() { return prefs.getBoolean(KEY_SHOW_LABELS, true); }
    public void setShowLabels(boolean show) { prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply(); }

    public boolean isTiltParallax() { return prefs.getBoolean(KEY_TILT_PARALLAX, false); }
    public void setTiltParallax(boolean on) { prefs.edit().putBoolean(KEY_TILT_PARALLAX, on).apply(); }

    public boolean isLiveFxEnabled() { return prefs.getBoolean(KEY_LIVE_FX, true); }
    public void setLiveFxEnabled(boolean on) { prefs.edit().putBoolean(KEY_LIVE_FX, on).apply(); }

    public boolean isPerfBoostEnabled() { return prefs.getBoolean(KEY_PERF_BOOST, true); }
    public void setPerfBoostEnabled(boolean on) { prefs.edit().putBoolean(KEY_PERF_BOOST, on).apply(); }

    public String getSavedWidgetsJson() { return prefs.getString(KEY_WIDGET_LIST, null); }
    public void setSavedWidgetsJson(String json) { prefs.edit().putString(KEY_WIDGET_LIST, json).apply(); }

    public int getDefaultHomePage() { return Math.max(0, prefs.getInt(KEY_DEFAULT_HOME_PAGE, 0)); }
    public void setDefaultHomePage(int page) { prefs.edit().putInt(KEY_DEFAULT_HOME_PAGE, Math.max(0, page)).apply(); }

    public int getDockStyle() { return prefs.getInt(KEY_DOCK_STYLE, DOCK_STYLE_IOS_GLASS); }
    public void setDockStyle(int style) { prefs.edit().putInt(KEY_DOCK_STYLE, style).apply(); }

    /** Adjustable iOS glass opacity (35..220) */
    public int getDockGlassAlpha() { return prefs.getInt(KEY_DOCK_GLASS_ALPHA, 118); }
    public void setDockGlassAlpha(int alpha) { prefs.edit().putInt(KEY_DOCK_GLASS_ALPHA, Math.max(35, Math.min(220, alpha))).apply(); }

    /** Adjustable iOS glass corner radius in dp (18..42) */
    public int getDockRadiusDp() { return prefs.getInt(KEY_DOCK_RADIUS_DP, 32); }
    public void setDockRadiusDp(int dpVal) { prefs.edit().putInt(KEY_DOCK_RADIUS_DP, Math.max(18, Math.min(42, dpVal))).apply(); }

    public String getDockSlotAppId(int slot) { return prefs.getString(KEY_DOCK_SLOT_PREFIX + slot, null); }
    public void setDockSlotAppId(int slot, String appId) {
        if (appId == null || appId.isEmpty()) prefs.edit().remove(KEY_DOCK_SLOT_PREFIX + slot).apply();
        else prefs.edit().putString(KEY_DOCK_SLOT_PREFIX + slot, appId).apply();
    }
    public void resetDockSlots() {
        SharedPreferences.Editor ed = prefs.edit();
        for (int i = 0; i < 5; i++) ed.remove(KEY_DOCK_SLOT_PREFIX + i);
        ed.apply();
    }

    public boolean isWindowsShadeEnabled() { return prefs.getBoolean(KEY_WIN_SHADE, true); }
    public void setWindowsShadeEnabled(boolean on) { prefs.edit().putBoolean(KEY_WIN_SHADE, on).apply(); }

    public boolean isGlobalShadeEnabled() { return prefs.getBoolean(KEY_GLOBAL_SHADE, true); }
    public void setGlobalShadeEnabled(boolean on) { prefs.edit().putBoolean(KEY_GLOBAL_SHADE, on).apply(); }

    public boolean isHideSystemStatusBar() { return prefs.getBoolean(KEY_HIDE_SYS_STATUS, false); }
    public void setHideSystemStatusBar(boolean on) { prefs.edit().putBoolean(KEY_HIDE_SYS_STATUS, on).apply(); }

    public boolean isDiscoverPageEnabled() { return prefs.getBoolean(KEY_DISCOVER_PAGE, true); }
    public void setDiscoverPageEnabled(boolean on) { prefs.edit().putBoolean(KEY_DISCOVER_PAGE, on).apply(); }

    public int getShadeTriggerZone() { return prefs.getInt(KEY_SHADE_ZONE, SHADE_ZONE_FULL); }
    public void setShadeTriggerZone(int zone) { prefs.edit().putInt(KEY_SHADE_ZONE, Math.max(0, Math.min(3, zone))).apply(); }

    public int getShadeTriggerHeightDp() { return prefs.getInt(KEY_SHADE_HEIGHT_DP, 34); }
    public void setShadeTriggerHeightDp(int dpVal) { prefs.edit().putInt(KEY_SHADE_HEIGHT_DP, Math.max(16, Math.min(52, dpVal))).apply(); }

    public boolean isShadeEdgeLineVisible() { return prefs.getBoolean(KEY_SHADE_EDGE_LINE, false); }
    public void setShadeEdgeLineVisible(boolean on) { prefs.edit().putBoolean(KEY_SHADE_EDGE_LINE, on).apply(); }

    public boolean isShadeAutoStartBoot() { return prefs.getBoolean(KEY_SHADE_BOOT, true); }
    public void setShadeAutoStartBoot(boolean on) { prefs.edit().putBoolean(KEY_SHADE_BOOT, on).apply(); }

    public int getHomeMode() { return prefs.getInt(KEY_HOME_MODE, HOME_MODE_DRAWER); }
    public void setHomeMode(int mode) { prefs.edit().putInt(KEY_HOME_MODE, Math.max(0, Math.min(1, mode))).apply(); }

    public String getRecentAppsJson() { return prefs.getString(KEY_RECENT_APPS, null); }
    public void setRecentAppsJson(String json) { prefs.edit().putString(KEY_RECENT_APPS, json).apply(); }

    public String getDrawerGroupsJson() { return prefs.getString(KEY_DRAWER_GROUPS, null); }
    public void setDrawerGroupsJson(String json) { prefs.edit().putString(KEY_DRAWER_GROUPS, json).apply(); }

    public int[] getOpenAnimRes() {
        switch (getAppAnimStyle()) {
            case APP_ANIM_IOS_FLUID:  return new int[]{R.anim.anim_ios_open_in, R.anim.anim_glide_out};
            case APP_ANIM_CARD_SLIDE: return new int[]{R.anim.anim_card_open_in, R.anim.anim_card_open_out};
            case APP_ANIM_ORB_MORPH:  return new int[]{R.anim.anim_orb_open_in, R.anim.anim_glide_out};
            case APP_ANIM_CUBE_FLIP:  return new int[]{R.anim.anim_card_open_in, R.anim.anim_spring_open_out};
            case APP_ANIM_GLIDE_FADE: return new int[]{R.anim.anim_glide_in, R.anim.anim_glide_out};
            case APP_ANIM_SPRING_ZOOM:
            default:                  return new int[]{R.anim.anim_spring_open_in, R.anim.anim_spring_open_out};
        }
    }

    public int[] getCloseAnimRes() {
        switch (getAppAnimStyle()) {
            case APP_ANIM_IOS_FLUID:  return new int[]{R.anim.anim_glide_in, R.anim.anim_ios_close_out};
            case APP_ANIM_CARD_SLIDE: return new int[]{R.anim.anim_card_close_in, R.anim.anim_card_close_out};
            case APP_ANIM_ORB_MORPH:  return new int[]{R.anim.anim_glide_in, R.anim.anim_orb_close_out};
            case APP_ANIM_CUBE_FLIP:  return new int[]{R.anim.anim_spring_open_in, R.anim.anim_card_close_out};
            case APP_ANIM_GLIDE_FADE: return new int[]{R.anim.anim_glide_in, R.anim.anim_glide_out};
            case APP_ANIM_SPRING_ZOOM:
            default:                  return new int[]{R.anim.anim_spring_open_in, R.anim.anim_spring_open_out};
        }
    }
}
