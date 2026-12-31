package com.nextlauncher3d.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.nextlauncher3d.R;

/**
 * Central live theme, icon-shape, GL scene, sound, and gesture preference engine
 * for Next Launcher 3D v2.0.
 */
public class ThemeManager {
    private static final String PREFS = "next_launcher_3d_v2_prefs";
    private static final String KEY_THEME = "theme_index";
    private static final String KEY_TRANSITION = "transition_mode";
    private static final String KEY_SCENE = "gl_scene_mode";
    private static final String KEY_ICON_SHAPE = "icon_shape";
    private static final String KEY_SOUND = "sound_fx_enabled";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_TILT_PARALLAX = "tilt_parallax";

    public static final int SCENE_ORBITAL_GRID = 0;
    public static final int SCENE_WARP_STARS = 1;
    public static final int SCENE_MATRIX_WAVE = 2;
    public static final int SCENE_MINIMAL = 3;

    public static final String[] SCENE_NAMES = {
            "Orbital Grid", "Warp Starfield", "Matrix Wave", "Minimal Clear"
    };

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
        public final int panelTint;

        ThemeSpec(String name, int wallpaperRes, String accentHex, String secondaryHex, String panelHex) {
            this.name = name;
            this.wallpaperRes = wallpaperRes;
            this.accentColor = Color.parseColor(accentHex);
            this.secondaryColor = Color.parseColor(secondaryHex);
            this.panelTint = Color.parseColor(panelHex);
        }
    }

    public static final ThemeSpec[] THEMES = {
            new ThemeSpec("Cyber Nebula",      R.drawable.wp_cyber_nebula,     "#00E5FF", "#2979FF", "#DD071222"),
            new ThemeSpec("Quantum Aurora",    R.drawable.wp_quantum_aurora,   "#26F0C8", "#9D4EDD", "#DD08131E"),
            new ThemeSpec("Solar Gold 3D",     R.drawable.wp_solar_gold,       "#FFB300", "#FF6D00", "#DD14110B"),
            new ThemeSpec("Crimson Matrix",    R.drawable.wp_crimson_matrix,   "#FF2E63", "#FF4081", "#DD180810"),
            new ThemeSpec("Deep Void Glass",   R.drawable.wp_deep_void,        "#4FC3F7", "#536DFE", "#DD060D1A"),
            new ThemeSpec("Emerald Cyber",     R.drawable.wp_emerald_tech,     "#00E676", "#00BCD4", "#DD051610"),
            new ThemeSpec("Violet Hyperloop",  R.drawable.wp_violet_hyperloop, "#B388FF", "#E040FB", "#DD0E071B"),
            new ThemeSpec("Arctic Cyber",      R.drawable.wp_arctic_cyber,     "#80D8FF", "#CFD8DC", "#DD08131B")
    };

    private final SharedPreferences prefs;

    public ThemeManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public int getThemeIndex() {
        int idx = prefs.getInt(KEY_THEME, 0);
        return (idx >= 0 && idx < THEMES.length) ? idx : 0;
    }

    public void setThemeIndex(int index) {
        prefs.edit().putInt(KEY_THEME, Math.max(0, Math.min(THEMES.length - 1, index))).apply();
    }

    public ThemeSpec getActiveTheme() {
        return THEMES[getThemeIndex()];
    }

    public int getAccentColor() {
        return getActiveTheme().accentColor;
    }

    public int getSecondaryColor() {
        return getActiveTheme().secondaryColor;
    }

    public int getAccentWithAlpha(int alpha) {
        int c = getAccentColor();
        return Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c));
    }

    public int getSecondaryWithAlpha(int alpha) {
        int c = getSecondaryColor();
        return Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c));
    }

    public int getTransitionMode() {
        return prefs.getInt(KEY_TRANSITION, 0);
    }

    public void setTransitionMode(int mode) {
        prefs.edit().putInt(KEY_TRANSITION, mode).apply();
    }

    public int getSceneMode() {
        return prefs.getInt(KEY_SCENE, SCENE_ORBITAL_GRID);
    }

    public void setSceneMode(int mode) {
        prefs.edit().putInt(KEY_SCENE, mode).apply();
    }

    public int getIconShape() {
        return prefs.getInt(KEY_ICON_SHAPE, SHAPE_SQUIRCLE);
    }

    public void setIconShape(int shape) {
        prefs.edit().putInt(KEY_ICON_SHAPE, shape).apply();
    }

    public boolean isSoundEnabled() {
        return prefs.getBoolean(KEY_SOUND, true);
    }

    public void setSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply();
    }

    public boolean isShowLabels() {
        return prefs.getBoolean(KEY_SHOW_LABELS, true);
    }

    public void setShowLabels(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply();
    }

    public boolean isTiltParallax() {
        return prefs.getBoolean(KEY_TILT_PARALLAX, true);
    }

    public void setTiltParallax(boolean enabled) {
        prefs.edit().putBoolean(KEY_TILT_PARALLAX, enabled).apply();
    }
}
