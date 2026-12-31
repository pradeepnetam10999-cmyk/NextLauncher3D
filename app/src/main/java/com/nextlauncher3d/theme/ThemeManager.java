package com.nextlauncher3d.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.nextlauncher3d.R;

import java.io.File;

/**
 * Central preference engine for Next Launcher 3D v4.0 ("True 3D Fluid"):
 * - 8 HD 3D Wallpaper & Accent Themes + Custom Gallery Wallpaper + System Wallpaper mode
 * - 6 Complete App Open & Close Animation Styles (+ 4 speed presets incl. 1.0s Lush!)
 * - 7 Dramatic Real 3D Home Page Transitions
 * - 5 Icon Shapes (including pure untouched "Original Icon")
 * - Widgets & Performance settings
 */
public class ThemeManager {
    private static final String PREFS = "next_launcher_3d_v4_prefs";
    private static final String KEY_THEME = "theme_index";
    private static final String KEY_WP_MODE = "wallpaper_mode"; // 0=Built-in Theme, 1=Custom Photo, 2=System Wallpaper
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
    private static final String KEY_WIDGET_LIST = "home_widgets_json";
    private static final String KEY_DOCK_STYLE = "dock_style_mode";
    private static final String KEY_DOCK_SLOT_PREFIX = "dock_slot_app_";
    private static final String KEY_WIN_SHADE = "windows_shade_enabled";

    public static final int DOCK_STYLE_CLEAN = 0;
    public static final int DOCK_STYLE_3D_MORPH = 1;
    public static final String[] DOCK_STYLE_NAMES = {
            "Clean Dock (Minimal Flat Glass)",
            "3D Morph Dock (Lifting Orb UX)"
    };

    public static final int WP_MODE_THEME = 0;
    public static final int WP_MODE_CUSTOM = 1;
    public static final int WP_MODE_SYSTEM = 2;

    // Complete App Opening & Closing animation presets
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
            "Originates from exact tapped icon with smooth damped spring bounce all the way open & back",
            "Silky bottom-up full-screen expand & rounded-corner morph from icon to app & reverse",
            "Layered peeking card slides sideways with 3D depth scaling on open & close",
            "Glowing circular orb bursts straight out of the tapped icon & contracts back inside",
            "Classic Next Launcher 3D perspective flip open & fold back to icon",
            "Minimal ultra-fast zero-overshoot scale + fade transition"
    };

    // Speed presets — default is Smooth (1.0x ~550ms) and users can pick Lush 1.0s!
    public static final String[] SPEED_NAMES = {
            "Snappy (0.4s)", "Smooth (0.65s)", "Lush 1s (1.0s)", "Cinematic (1.3s)"
    };
    private static final long[] BASE_OPEN_MS = {400L, 650L, 1000L, 1300L};

    // Icon shapes — Original Icon clearly supported!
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
        prefs.edit()
                .putInt(KEY_THEME, Math.max(0, Math.min(THEMES.length - 1, idx)))
                .putInt(KEY_WP_MODE, WP_MODE_THEME)
                .apply();
    }
    public ThemeSpec getActiveTheme() { return THEMES[getThemeIndex()]; }
    public int getAccentColor() { return getActiveTheme().accentColor; }
    public int getSecondaryColor() { return getActiveTheme().secondaryColor; }

    public int getWallpaperMode() { return prefs.getInt(KEY_WP_MODE, WP_MODE_THEME); }
    public void setWallpaperMode(int mode) { prefs.edit().putInt(KEY_WP_MODE, mode).apply(); }

    public String getCustomWallpaperPath() {
        String p = prefs.getString(KEY_CUSTOM_WP_PATH, null);
        if (p != null && new File(p).exists()) return p;
        return null;
    }
    public void setCustomWallpaperPath(String path) {
        prefs.edit()
                .putString(KEY_CUSTOM_WP_PATH, path)
                .putInt(KEY_WP_MODE, WP_MODE_CUSTOM)
                .apply();
    }

    public int getAppAnimStyle() {
        int i = prefs.getInt(KEY_APP_ANIM, APP_ANIM_SPRING_ZOOM);
        return (i >= 0 && i < APP_ANIM_NAMES.length) ? i : 0;
    }
    public void setAppAnimStyle(int style) { prefs.edit().putInt(KEY_APP_ANIM, style).apply(); }

    public int getAnimSpeedMode() {
        int i = prefs.getInt(KEY_ANIM_SPEED, 2); // Default: Lush 1s (1.0s)!
        return (i >= 0 && i < SPEED_NAMES.length) ? i : 2;
    }
    public void setAnimSpeedMode(int mode) { prefs.edit().putInt(KEY_ANIM_SPEED, mode).apply(); }

    public long getAppOpenDurationMs() { return BASE_OPEN_MS[getAnimSpeedMode()]; }
    public long getAppCloseDurationMs() { return Math.max(320L, Math.round(BASE_OPEN_MS[getAnimSpeedMode()] * 0.90f)); }

    public int getTransitionMode() { return prefs.getInt(KEY_TRANSITION, 1); } // Default: 3D Cube so 3D is immediately visible!
    public void setTransitionMode(int mode) { prefs.edit().putInt(KEY_TRANSITION, mode).apply(); }

    public int getIconShape() { return prefs.getInt(KEY_ICON_SHAPE, SHAPE_ORIGINAL); } // Default: crisp Original Icon!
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

    public int getDockStyle() { return prefs.getInt(KEY_DOCK_STYLE, DOCK_STYLE_3D_MORPH); }
    public void setDockStyle(int style) { prefs.edit().putInt(KEY_DOCK_STYLE, style).apply(); }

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
