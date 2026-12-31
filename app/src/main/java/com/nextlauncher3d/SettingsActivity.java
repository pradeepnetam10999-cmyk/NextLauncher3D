package com.nextlauncher3d;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.perf.PerformanceEngine;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.AppLaunchOverlayView;
import com.nextlauncher3d.ui.WorkspacePagerView;

/**
 * Dedicated full-screen Launcher Settings Activity (cleanly separated from Home Screen!).
 * Lets the user customize:
 * - App Open & Close Animation (6 styles + Live Preview + Speed)
 * - Home Screen Page Transition (6 styles)
 * - 8 Full-HD 3D Themes (visual thumbnail grid)
 * - 5 Icon Frame Shapes & Labels
 * - Performance & Memory Engine (real RAM readout, Cache Trim, Smooth GPU Mode)
 * - System (Default Home, Reset Layout)
 */
public class SettingsActivity extends Activity {
    public static final String EXTRA_RESET_LAYOUT = "extra_reset_layout";

    private ThemeManager tm;
    private LinearLayout content;
    private TextView memoryText;
    private AppLaunchOverlayView previewOverlay;
    private int accent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tm = new ThemeManager(this);
        accent = tm.getAccentColor();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#060C18"));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(16), getStatusBarHeight() + dp(10), dp(16), dp(20));

        // Clean Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView backBtn = new TextView(this);
        backBtn.setText("←  Back");
        backBtn.setTextColor(accent);
        backBtn.setTextSize(14f);
        backBtn.setTypeface(null, Typeface.BOLD);
        backBtn.setPadding(dp(10), dp(8), dp(14), dp(8));
        backBtn.setClickable(true);
        backBtn.setOnClickListener(v -> finish());
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("Launcher Settings");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19f);
        title.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        shell.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(10), 0, dp(24));
        scroll.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        shell.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(shell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        previewOverlay = new AppLaunchOverlayView(this);
        root.addView(previewOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        renderAllSections();
    }

    private void renderAllSections() {
        accent = tm.getAccentColor();
        content.removeAllViews();

        // 1. App Opening & Closing Animation
        addSectionTitle("APP OPENING & CLOSING ANIMATION");
        LinearLayout animCard = makeCard();
        int curAnim = tm.getAppAnimStyle();
        for (int i = 0; i < ThemeManager.APP_ANIM_NAMES.length; i++) {
            final int style = i;
            boolean selected = (style == curAnim);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));
            row.setClickable(true);
            row.setBackground(makeOptionBg(selected));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText((selected ? "●  " : "○  ") + ThemeManager.APP_ANIM_NAMES[i]);
            name.setTextColor(selected ? accent : Color.WHITE);
            name.setTextSize(14f);
            name.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            textCol.addView(name);

            TextView desc = new TextView(this);
            desc.setText(ThemeManager.APP_ANIM_DESCS[i]);
            desc.setTextColor(Color.parseColor("#90ACC8"));
            desc.setTextSize(11f);
            textCol.addView(desc);

            row.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView previewBtn = new TextView(this);
            previewBtn.setText("▶ Preview");
            previewBtn.setTextColor(accent);
            previewBtn.setTextSize(11f);
            previewBtn.setTypeface(null, Typeface.BOLD);
            previewBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
            previewBtn.setBackground(makeOptionBg(true));
            previewBtn.setClickable(true);
            previewBtn.setOnClickListener(v -> {
                tm.setAppAnimStyle(style);
                setResult(RESULT_OK);
                previewOverlay.playPreview(getResources().getDrawable(R.drawable.ic_orb_3d, getTheme()), tm);
                renderAllSections();
            });
            row.addView(previewBtn);

            row.setOnClickListener(v -> {
                tm.setAppAnimStyle(style);
                setResult(RESULT_OK);
                Toast.makeText(this, "App animation: " + ThemeManager.APP_ANIM_NAMES[style], Toast.LENGTH_SHORT).show();
                renderAllSections();
            });

            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(7);
            animCard.addView(row, rLp);
        }

        // Animation Speed row
        TextView speedLbl = new TextView(this);
        speedLbl.setText("Animation Speed");
        speedLbl.setTextColor(Color.parseColor("#A8C2DC"));
        speedLbl.setTextSize(12f);
        speedLbl.setPadding(dp(4), dp(6), dp(4), dp(6));
        animCard.addView(speedLbl);

        LinearLayout speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.HORIZONTAL);
        int curSpeed = tm.getAnimSpeedMode();
        for (int i = 0; i < ThemeManager.SPEED_NAMES.length; i++) {
            final int sIdx = i;
            TextView chip = makeChoiceChip(ThemeManager.SPEED_NAMES[i], i == curSpeed);
            chip.setOnClickListener(v -> {
                tm.setAnimSpeedMode(sIdx);
                setResult(RESULT_OK);
                renderAllSections();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.rightMargin = dp(6);
            speedRow.addView(chip, lp);
        }
        animCard.addView(speedRow);
        content.addView(animCard);

        // 2. Home Page Transition
        addSectionTitle("HOME SCREEN PAGE TRANSITION");
        LinearLayout pageCard = makeCard();
        int curTrans = tm.getTransitionMode();
        for (int i = 0; i < WorkspacePagerView.TRANSITION_NAMES.length; i++) {
            final int mode = i;
            TextView chip = makeChoiceChip((mode == curTrans ? "●  " : "○  ") + WorkspacePagerView.TRANSITION_NAMES[i], mode == curTrans);
            chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(11), dp(14), dp(11));
            chip.setOnClickListener(v -> {
                tm.setTransitionMode(mode);
                setResult(RESULT_OK);
                renderAllSections();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            pageCard.addView(chip, lp);
        }
        content.addView(pageCard);

        // 3. Themes & HD Wallpapers
        addSectionTitle("THEMES & 3D WALLPAPERS (8)");
        LinearLayout themeCard = makeCard();
        GridLayout tGrid = new GridLayout(this);
        tGrid.setColumnCount(2);
        int curTheme = tm.getThemeIndex();
        int cardW = (getResources().getDisplayMetrics().widthPixels - dp(68)) / 2;

        for (int i = 0; i < ThemeManager.THEMES.length; i++) {
            final int idx = i;
            ThemeManager.ThemeSpec spec = ThemeManager.THEMES[i];
            LinearLayout tc = new LinearLayout(this);
            tc.setOrientation(LinearLayout.VERTICAL);
            tc.setPadding(dp(5), dp(5), dp(5), dp(7));
            tc.setClickable(true);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#66101B2E"));
            bg.setCornerRadius(dp(12));
            bg.setStroke(idx == curTheme ? dp(2) : dp(1), idx == curTheme ? spec.accentColor : Color.parseColor("#33FFFFFF"));
            tc.setBackground(bg);

            ImageView img = new ImageView(this);
            img.setImageResource(spec.wallpaperRes);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tc.addView(img, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(88)));

            TextView lbl = new TextView(this);
            lbl.setText((idx == curTheme ? "● " : "") + spec.name);
            lbl.setTextColor(idx == curTheme ? spec.accentColor : Color.WHITE);
            lbl.setTextSize(11.5f);
            lbl.setGravity(Gravity.CENTER);
            lbl.setTypeface(null, idx == curTheme ? Typeface.BOLD : Typeface.NORMAL);
            lbl.setPadding(0, dp(5), 0, 0);
            tc.addView(lbl);

            tc.setOnClickListener(v -> {
                tm.setThemeIndex(idx);
                setResult(RESULT_OK);
                Toast.makeText(this, "Theme applied: " + spec.name, Toast.LENGTH_SHORT).show();
                renderAllSections();
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cardW;
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            tGrid.addView(tc, glp);
        }
        themeCard.addView(tGrid);
        content.addView(themeCard);

        // 4. Icon Shape
        addSectionTitle("ICON SHAPE & DISPLAY");
        LinearLayout iconCard = makeCard();
        int curShape = tm.getIconShape();
        for (int i = 0; i < ThemeManager.SHAPE_NAMES.length; i++) {
            final int sh = i;
            TextView chip = makeChoiceChip((sh == curShape ? "●  " : "○  ") + ThemeManager.SHAPE_NAMES[i], sh == curShape);
            chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(10), dp(14), dp(10));
            chip.setOnClickListener(v -> {
                tm.setIconShape(sh);
                setResult(RESULT_OK);
                renderAllSections();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            iconCard.addView(chip, lp);
        }
        addSwitchRow(iconCard, "Show App Labels", tm.isShowLabels(), checked -> {
            tm.setShowLabels(checked);
            setResult(RESULT_OK);
        });
        content.addView(iconCard);

        // 5. Performance & Memory Engine
        addSectionTitle("PERFORMANCE & MEMORY ENGINE");
        LinearLayout perfCard = makeCard();

        memoryText = new TextView(this);
        memoryText.setText(PerformanceEngine.get().getMemorySummary(this));
        memoryText.setTextColor(accent);
        memoryText.setTextSize(12f);
        memoryText.setTypeface(Typeface.MONOSPACE);
        memoryText.setPadding(dp(10), dp(10), dp(10), dp(10));
        memoryText.setBackground(makeOptionBg(false));
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLp.bottomMargin = dp(10);
        perfCard.addView(memoryText, mLp);

        TextView note = new TextView(this);
        note.setText("Note: Android OS does not allow unrooted apps to turn storage into real 4GB Virtual RAM. Instead, this GPU Performance Engine eliminates lag directly using cached RGB_565 textures, zero software layers, and RenderThread animations.");
        note.setTextColor(Color.parseColor("#9AB4CE"));
        note.setTextSize(11f);
        note.setPadding(dp(4), 0, dp(4), dp(10));
        perfCard.addView(note);

        addSwitchRow(perfCard, "GPU Smooth Boost Mode", tm.isPerfBoostEnabled(), checked -> {
            tm.setPerfBoostEnabled(checked);
            setResult(RESULT_OK);
        });
        addSwitchRow(perfCard, "Live Orbital Background FX", tm.isLiveFxEnabled(), checked -> {
            tm.setLiveFxEnabled(checked);
            setResult(RESULT_OK);
        });
        addSwitchRow(perfCard, "Accelerometer Tilt Parallax", tm.isTiltParallax(), checked -> {
            tm.setTiltParallax(checked);
            setResult(RESULT_OK);
        });
        addSwitchRow(perfCard, "Sci-Fi Sound Effects", tm.isSoundEnabled(), checked -> {
            tm.setSoundEnabled(checked);
            setResult(RESULT_OK);
        });

        TextView trimBtn = makeChoiceChip("⚡  Optimize & Clear Icon/Wallpaper Cache", true);
        trimBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        trimBtn.setOnClickListener(v -> {
            PerformanceEngine.get().clearCaches();
            memoryText.setText(PerformanceEngine.get().getMemorySummary(this));
            Toast.makeText(this, "Cache cleared & memory optimized!", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(8);
        perfCard.addView(trimBtn, trLp);
        content.addView(perfCard);

        // 6. System
        addSectionTitle("SYSTEM");
        LinearLayout sysCard = makeCard();
        TextView homeBtn = makeChoiceChip("Set Next Launcher 3D as Default Home", true);
        homeBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        homeBtn.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) { Toast.makeText(this, "Open Android Settings → Default Home", Toast.LENGTH_SHORT).show(); }
        });
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hLp.bottomMargin = dp(8);
        sysCard.addView(homeBtn, hLp);

        TextView resetBtn = makeChoiceChip("Reset Home Screen Layout", false);
        resetBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        resetBtn.setOnClickListener(v -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_RESET_LAYOUT, true);
            setResult(RESULT_OK, data);
            Toast.makeText(this, "Workspace will reset when you return", Toast.LENGTH_SHORT).show();
            finish();
        });
        sysCard.addView(resetBtn);

        TextView ver = new TextView(this);
        ver.setText("Next Launcher 3D  •  v3.0.0 Fluid Engine\nZero software layers • RenderThread transitions");
        ver.setTextColor(Color.parseColor("#7794B4"));
        ver.setTextSize(11f);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(12), 0, dp(2));
        sysCard.addView(ver);
        content.addView(sysCard);
    }

    private void addSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(accent);
        tv.setTextSize(11.5f);
        tv.setLetterSpacing(0.10f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(4), dp(14), dp(4), dp(6));
        content.addView(tv);
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#EE0B1424"));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), Color.parseColor("#2AFFFFFF"));
        card.setBackground(bg);
        return card;
    }

    private GradientDrawable makeOptionBg(boolean selected) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(12));
        gd.setColor(selected ? Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent)) : Color.parseColor("#55121F35"));
        gd.setStroke(dp(1), selected ? accent : Color.parseColor("#2AFFFFFF"));
        return gd;
    }

    private TextView makeChoiceChip(String label, boolean selected) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(selected ? accent : Color.WHITE);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setBackground(makeOptionBg(selected));
        tv.setClickable(true);
        return tv;
    }

    private interface ToggleCallback {
        void onToggle(boolean checked);
    }

    private void addSwitchRow(LinearLayout parent, String label, boolean initial, ToggleCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(8), dp(4), dp(8));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13.5f);
        row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> cb.onToggle(isChecked));
        row.addView(sw);
        parent.addView(row);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }
}
