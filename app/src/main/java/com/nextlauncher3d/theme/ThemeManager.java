package com.nextlauncher3d.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.nextlauncher3d.R;

/**
 * Central preference engine for Next Launcher 3D v3.0 ("Fluid Engine"):
 * - 8 HD 3D Wallpaper & Accent Themes
 * - 6 Complete App Open & Close Animation Styles (+ 3 speed presets)
 * - 6 Home Page Transitions (starting with Parallax Card inspired by reference GIF)
 * - 5 Icon Frame Shapes
 * - Performance / Smooth GPU Mode, Live Ambient FX, Tilt Parallax, Sound FX, Labels
 */
public class ThemeManager {
    private static final String PREFS = "next_launcher_3d_v3_prefs";
    private static final String KEY_THEME = "theme_index";
    private static final String KEY_TRANSITION = "page_transition_mode";
    private static final String KEY_APP_ANIM = "app_open_close_anim";
    private static final String KEY_ANIM_SPEED = "anim_speed_mode";
    private static final String KEY_ICON_SHAPE = "icon_shape";
    private static final String KEY_SOUND = "sound_fx_enabled";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_TILT_PARALLAX = "tilt_parallax";
    private static final String KEY_LIVE_FX = "live_ambient_fx";
    private static final String KEY_PERF_BOOST = "performance_boost_mode";

    // Complete App Opening & Closing animation presets
    public static final int APP_ANIM_SPRING_ZOOM = 0;   // Ref image #3: Elastic damped spring pop
    public static final int APP_ANIM_IOS_FLUID = 1;     // Ref image #1: Smooth bottom-up iOS expand
    public static final int APP_ANIM_CARD_SLIDE = 2;    // Ref image #2: Parallax card slide
    public static final int APP_ANIM_ORB_MORPH = 3;     // Ref image #4: Circular radial orb burst
    public static final int APP_ANIM_CUBE_FLIP = 4;     // Classic Next Launcher 3D flip
    public static final int APP_ANIM_GLIDE_FADE = 5;    // Ultra-fast 120Hz minimal glide

    public static final String[] APP_ANIM_NAMES = {
            "Elastic Spring Zoom",
            "Fluid iOS Expand",
            "Parallax Card Slide",
            "Morph Orb Burst",
            "3D Cube Flip",
            "Glide Fade (Fast)"
    };

    public static final String[] APP_ANIM_DESCS = {
            "Icon pops with damped spring bounce all the way to full screen & snaps back on close",
            "Silky smooth bottom-up scale + fade just like fluid modern OS launch",
            "Layered card slides sideways with peeking depth scale on open & close",
            "Glowing circular orb bursts open from tapped icon & contracts back on close",
            "Classic 3D perspective fold-open & fold-back transition",
            "Minimal ultra-fast zero-overshoot transition for older phones"
    };

    // Speed multipliers
    public static final String[] SPEED_NAMES = {"Fast (0.75x)", "Smooth (1.0x)", "Cinematic (1.35x)"};
    private static final float[] SPEED_FACTORS = {0.75f, 1.0f, 1.35f};

    // Icon shapes
    public static final int SHAPE_SQUIRCLE = 0;
    public static final int SHAPE_CIRCLE = 1;
    public static final int SHAPE_HEXAGON = 2;
    public static final int SHAPE_DIAMOND = 3;
    public static final int SHAPE_ORIGINAL = 4;

    public static final String[] SHAPE_NAMES = {
            "Cyber Squircle", "Orb Circle", "Hexagon 3D", "Diamond Frame", "Clean Original"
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
    public void setThemeIndex(int idx) { prefs.edit().putInt(KEY_THEME, Math.max(0, Math.min(THEMES.length - 1, idx))).apply(); }
    public ThemeSpec getActiveTheme() { return THEMES[getThemeIndex()]; }
    public int getAccentColor() { return getActiveTheme().accentColor; }
    public int getSecondaryColor() { return getActiveTheme().secondaryColor; }

    public int getAppAnimStyle() {
        int i = prefs.getInt(KEY_APP_ANIM, APP_ANIM_SPRING_ZOOM);
        return (i >= 0 && i < APP_ANIM_NAMES.length) ? i : 0;
    }
    public void setAppAnimStyle(int style) { prefs.edit().putInt(KEY_APP_ANIM, style).apply(); }

    public int getAnimSpeedMode() {
        int i = prefs.getInt(KEY_ANIM_SPEED, 1);
        return (i >= 0 && i < SPEED_NAMES.length) ? i : 1;
    }
    public void setAnimSpeedMode(int mode) { prefs.edit().putInt(KEY_ANIM_SPEED, mode).apply(); }
    public long scaleDuration(long baseMs) { return Math.max(120L, Math.round(baseMs * SPEED_FACTORS[getAnimSpeedMode()])); }

    public int getTransitionMode() { return prefs.getInt(KEY_TRANSITION, 0); }
    public void setTransitionMode(int mode) { prefs.edit().putInt(KEY_TRANSITION, mode).apply(); }

    public int getIconShape() { return prefs.getInt(KEY_ICON_SHAPE, SHAPE_SQUIRCLE); }
    public void setIconShape(int shape) { prefs.edit().putInt(KEY_ICON_SHAPE, shape).apply(); }

    public boolean isSoundEnabled() { return prefs.getBoolean(KEY_SOUND, false); } // Default off for snappy feel unless enabled
    public void setSoundEnabled(boolean on) { prefs.edit().putBoolean(KEY_SOUND, on).apply(); }

    public boolean isShowLabels() { return prefs.getBoolean(KEY_SHOW_LABELS, true); }
    public void setShowLabels(boolean show) { prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply(); }

    public boolean isTiltParallax() { return prefs.getBoolean(KEY_TILT_PARALLAX, false); }
    public void setTiltParallax(boolean on) { prefs.edit().putBoolean(KEY_TILT_PARALLAX, on).apply(); }

    public boolean isLiveFxEnabled() { return prefs.getBoolean(KEY_LIVE_FX, true); }
    public void setLiveFxEnabled(boolean on) { prefs.edit().putBoolean(KEY_LIVE_FX, on).apply(); }

    public boolean isPerfBoostEnabled() { return prefs.getBoolean(KEY_PERF_BOOST, true); }
    public void setPerfBoostEnabled(boolean on) { prefs.edit().putBoolean(KEY_PERF_BOOST, on).apply(); }

    /** Returns XML enter/exit anim resources for opening an Activity */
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

    /** Returns XML enter/exit anim resources for closing/returning back to Launcher */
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
