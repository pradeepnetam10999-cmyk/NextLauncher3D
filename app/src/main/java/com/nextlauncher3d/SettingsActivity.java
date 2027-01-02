package com.nextlauncher3d;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.WallpaperManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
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

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Dedicated full-screen Launcher Settings Activity (v4.0):
 * - Complete App Open/Close Animations (6 styles + Lush 1.0s speed + Live Preview)
 * - Live 3D Page Transition Preview Stage (7 true perspective 3D modes!)
 * - Real Wallpaper Picker (Custom Gallery Photo, System/Live Wallpaper, 8 HD 3D Themes)
 * - Widgets launcher button (+ Add Widget)
 * - Icon Shape (Original Icon default + 4 optional 3D shapes)
 * - Real RAM & Memory Engine
 */
public class SettingsActivity extends Activity {
    public static final String EXTRA_RESET_LAYOUT = "extra_reset_layout";
    public static final String EXTRA_OPEN_WIDGETS = "extra_open_widgets";
    public static final String EXTRA_OPEN_PAGES = "extra_open_pages";
    public static final String EXTRA_MODE_CHANGED = "extra_mode_changed";
    private static final int REQ_PICK_WALLPAPER = 4001;

    private ThemeManager tm;
    private LinearLayout content;
    private TextView memoryText;
    private AppLaunchOverlayView previewOverlay;
    private FrameLayout transStage;
    private View demoCardA;
    private View demoCardB;
    private ValueAnimator transDemoAnim;
    private int accent;
    private boolean skipFirstResume = true;
    private final java.util.Map<Integer, android.graphics.Bitmap> thumbCache = new java.util.HashMap<>();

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
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = getStatusBarHeight();
            int bot = dp(16);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                top = Math.max(dp(20), sys.top);
                bot = Math.max(dp(16), sys.bottom + dp(8));
            } else {
                top = Math.max(dp(20), insets.getSystemWindowInsetTop());
                bot = Math.max(dp(16), insets.getSystemWindowInsetBottom() + dp(8));
            }
            shell.setPadding(dp(16), top + dp(10), dp(16), bot);
            return insets;
        });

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
        backBtn.setOnClickListener(v -> finishWithAnim());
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
        // MUST be called AFTER setContentView() so DecorView exists on Android 11-15!
        configureVisibleStatusBar();
        try {
            renderAllSections();
        } catch (Throwable t) {
            Toast.makeText(this, "Settings load error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void renderAllSections() {
        accent = tm.getAccentColor();
        content.removeAllViews();

        // 1. Live 3D Page Transition Selector + Preview Stage
        addSectionTitle("HOME SCREEN 3D PAGE TRANSITION");
        LinearLayout pageCard = makeCard();

        transStage = new FrameLayout(this);
        transStage.setClipChildren(false);
        transStage.setClipToPadding(false);
        GradientDrawable stageBg = new GradientDrawable();
        stageBg.setColor(Color.parseColor("#66040A16"));
        stageBg.setCornerRadius(dp(14));
        stageBg.setStroke(dp(1), Color.parseColor("#33FFFFFF"));
        transStage.setBackground(stageBg);

        demoCardA = makeDemoCard("PAGE 1", accent);
        demoCardB = makeDemoCard("PAGE 2", tm.getSecondaryColor());
        FrameLayout.LayoutParams dcLp = new FrameLayout.LayoutParams(dp(110), dp(74), Gravity.CENTER);
        transStage.addView(demoCardA, dcLp);
        transStage.addView(demoCardB, new FrameLayout.LayoutParams(dp(110), dp(74), Gravity.CENTER));

        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(104));
        stLp.bottomMargin = dp(10);
        pageCard.addView(transStage, stLp);

        int curTrans = tm.getTransitionMode();
        for (int i = 0; i < WorkspacePagerView.TRANSITION_NAMES.length; i++) {
            final int mode = i;
            TextView chip = makeChoiceChip((mode == curTrans ? "●  " : "○  ") + WorkspacePagerView.TRANSITION_NAMES[i], mode == curTrans);
            chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(10), dp(14), dp(10));
            chip.setOnClickListener(v -> {
                tm.setTransitionMode(mode);
                setResult(RESULT_OK);
                renderAllSections();
                playTransitionPreview(mode);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            pageCard.addView(chip, lp);
        }
        content.addView(pageCard);
        playTransitionPreview(curTrans);

        // 2. App Opening & Closing Animation
        addSectionTitle("APP OPENING & CLOSING ANIMATION");
        LinearLayout animCard = makeCard();
        int curAnim = tm.getAppAnimStyle();
        for (int i = 0; i < ThemeManager.APP_ANIM_NAMES.length; i++) {
            final int style = i;
            boolean selected = (style == curAnim);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setClickable(true);
            row.setBackground(makeOptionBg(selected));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText((selected ? "●  " : "○  ") + ThemeManager.APP_ANIM_NAMES[i]);
            name.setTextColor(selected ? accent : Color.WHITE);
            name.setTextSize(13.5f);
            name.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            textCol.addView(name);

            TextView desc = new TextView(this);
            desc.setText(ThemeManager.APP_ANIM_DESCS[i]);
            desc.setTextColor(Color.parseColor("#90ACC8"));
            desc.setTextSize(10.8f);
            textCol.addView(desc);

            row.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView previewBtn = new TextView(this);
            previewBtn.setText("▶ Play");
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

        TextView speedLbl = new TextView(this);
        speedLbl.setText("Animation Speed (Full Open → Close Duration)");
        speedLbl.setTextColor(Color.parseColor("#A8C2DC"));
        speedLbl.setTextSize(12f);
        speedLbl.setPadding(dp(4), dp(6), dp(4), dp(6));
        animCard.addView(speedLbl);

        GridLayout speedGrid = new GridLayout(this);
        speedGrid.setColumnCount(2);
        int curSpeed = tm.getAnimSpeedMode();
        int spW = (getResources().getDisplayMetrics().widthPixels - dp(68)) / 2;
        for (int i = 0; i < ThemeManager.SPEED_NAMES.length; i++) {
            final int sIdx = i;
            TextView chip = makeChoiceChip((i == curSpeed ? "● " : "") + ThemeManager.SPEED_NAMES[i], i == curSpeed);
            chip.setOnClickListener(v -> {
                tm.setAnimSpeedMode(sIdx);
                setResult(RESULT_OK);
                renderAllSections();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = spW;
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            speedGrid.addView(chip, lp);
        }
        animCard.addView(speedGrid);
        content.addView(animCard);

        // 3. Home Pages & Widgets Shortcuts
        addSectionTitle("HOME PAGES & WIDGETS");
        LinearLayout wCard = makeCard();
        TextView managePagesBtn = makeChoiceChip("⊞  Manage Home Pages / Preview / Set Default Home", true);
        managePagesBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        managePagesBtn.setOnClickListener(v -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_OPEN_PAGES, true);
            setResult(RESULT_OK, data);
            finishWithAnim();
        });
        LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mpLp.bottomMargin = dp(8);
        wCard.addView(managePagesBtn, mpLp);

        TextView addWidgetBtn = makeChoiceChip("＋  Add Widget to Current Page (Clock / RAM / System)", false);
        addWidgetBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        addWidgetBtn.setOnClickListener(v -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_OPEN_WIDGETS, true);
            setResult(RESULT_OK, data);
            finishWithAnim();
        });
        wCard.addView(addWidgetBtn);
        addSwitchRow(wCard, "Show -1 Google Discover Page (Swipe left from Page 1)", tm.isDiscoverPageEnabled(), checked -> {
            tm.setDiscoverPageEnabled(checked);
            setResult(RESULT_OK);
            Toast.makeText(this, checked ? "-1 Discover Page enabled!" : "-1 Discover Page hidden", Toast.LENGTH_SHORT).show();
        });

        TextView modeLbl = new TextView(this);
        modeLbl.setText("Home Screen Mode:");
        modeLbl.setTextColor(Color.parseColor("#B5CEE6"));
        modeLbl.setTextSize(11.5f);
        modeLbl.setPadding(dp(4), dp(8), dp(4), dp(4));
        wCard.addView(modeLbl);

        int curHomeMode = tm.getHomeMode();
        for (int i = 0; i < ThemeManager.HOME_MODE_NAMES.length; i++) {
            final int hm = i;
            TextView mChip = makeChoiceChip((hm == curHomeMode ? "●  " : "○  ") + ThemeManager.HOME_MODE_NAMES[i], hm == curHomeMode);
            mChip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            mChip.setPadding(dp(12), dp(10), dp(12), dp(10));
            mChip.setOnClickListener(v -> {
                if (hm == tm.getHomeMode()) return;
                tm.setHomeMode(hm);
                Intent data = new Intent();
                data.putExtra(EXTRA_MODE_CHANGED, true);
                setResult(RESULT_OK, data);
                Toast.makeText(this, hm == ThemeManager.HOME_MODE_ALL_ON_HOME
                        ? "Switched to No App Drawer (Smart Grouped Home)!"
                        : "Switched to App Drawer Mode (Recents + Groups)!", Toast.LENGTH_SHORT).show();
                renderAllSections();
            });
            LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mcLp.bottomMargin = dp(6);
            wCard.addView(mChip, mcLp);
        }
        content.addView(wCard);

        // 4. Real Home Screen Wallpaper & Themes
        addSectionTitle("WALLPAPER & 3D THEMES");
        LinearLayout themeCard = makeCard();
        int wpMode = tm.getWallpaperMode();

        TextView pickPhoto = makeChoiceChip((wpMode == ThemeManager.WP_MODE_CUSTOM ? "●  " : "") + "🖼  Pick Custom Photo from Gallery",
                wpMode == ThemeManager.WP_MODE_CUSTOM);
        pickPhoto.setPadding(dp(12), dp(12), dp(12), dp(12));
        pickPhoto.setOnClickListener(v -> pickGalleryWallpaper());
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ppLp.bottomMargin = dp(7);
        themeCard.addView(pickPhoto, ppLp);

        LinearLayout wpRow = new LinearLayout(this);
        wpRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView sysWpBtn = makeChoiceChip((wpMode == ThemeManager.WP_MODE_SYSTEM ? "● " : "") + "Use System Wallpaper",
                wpMode == ThemeManager.WP_MODE_SYSTEM);
        sysWpBtn.setOnClickListener(v -> {
            tm.setWallpaperMode(ThemeManager.WP_MODE_SYSTEM);
            setResult(RESULT_OK);
            Toast.makeText(this, "Showing phone's system/live wallpaper!", Toast.LENGTH_SHORT).show();
            renderAllSections();
        });
        TextView applySysBtn = makeChoiceChip("Set Theme as System", false);
        applySysBtn.setOnClickListener(v -> applyActiveThemeAsSystemWallpaper());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = dp(6);
        wpRow.addView(sysWpBtn, half);
        wpRow.addView(applySysBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams wrLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wrLp.bottomMargin = dp(10);
        themeCard.addView(wpRow, wrLp);

        GridLayout tGrid = new GridLayout(this);
        tGrid.setColumnCount(2);
        int curTheme = tm.getThemeIndex();
        int cardW = (getResources().getDisplayMetrics().widthPixels - dp(68)) / 2;

        for (int i = 0; i < ThemeManager.THEMES.length; i++) {
            final int idx = i;
            ThemeManager.ThemeSpec spec = ThemeManager.THEMES[i];
            boolean sel = (wpMode == ThemeManager.WP_MODE_THEME && idx == curTheme);
            LinearLayout tc = new LinearLayout(this);
            tc.setOrientation(LinearLayout.VERTICAL);
            tc.setPadding(dp(5), dp(5), dp(5), dp(7));
            tc.setClickable(true);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#66101B2E"));
            bg.setCornerRadius(dp(12));
            bg.setStroke(sel ? dp(2) : dp(1), sel ? spec.accentColor : Color.parseColor("#33FFFFFF"));
            tc.setBackground(bg);

            ImageView img = new ImageView(this);
            android.graphics.Bitmap thumb = getThemeThumbnail(spec.wallpaperRes);
            if (thumb != null) img.setImageBitmap(thumb);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tc.addView(img, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(84)));

            TextView lbl = new TextView(this);
            lbl.setText((sel ? "● " : "") + spec.name);
            lbl.setTextColor(sel ? spec.accentColor : Color.WHITE);
            lbl.setTextSize(11.5f);
            lbl.setGravity(Gravity.CENTER);
            lbl.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            lbl.setPadding(0, dp(5), 0, 0);
            tc.addView(lbl);

            tc.setOnClickListener(v -> {
                tm.setThemeIndex(idx);
                setResult(RESULT_OK);
                Toast.makeText(this, "Applied: " + spec.name, Toast.LENGTH_SHORT).show();
                renderAllSections();
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cardW;
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            tGrid.addView(tc, glp);
        }
        themeCard.addView(tGrid);
        content.addView(themeCard);

        // 4b. Dock Style (Clean vs iOS Glass 3D)
        addSectionTitle("DOCK STYLE & CUSTOMIZATION");
        LinearLayout dockCard = makeCard();
        int curDock = tm.getDockStyle();
        for (int i = 0; i < ThemeManager.DOCK_STYLE_NAMES.length; i++) {
            final int dStyle = i;
            TextView chip = makeChoiceChip((dStyle == curDock ? "●  " : "○  ") + ThemeManager.DOCK_STYLE_NAMES[i], dStyle == curDock);
            chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(10), dp(14), dp(10));
            chip.setOnClickListener(v -> {
                tm.setDockStyle(dStyle);
                setResult(RESULT_OK);
                renderAllSections();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            dockCard.addView(chip, lp);
        }

        if (curDock == ThemeManager.DOCK_STYLE_IOS_GLASS) {
            TextView opLbl = new TextView(this);
            opLbl.setText("iOS Glass Opacity: " + Math.round(tm.getDockGlassAlpha() / 2.2f) + "%");
            opLbl.setTextColor(Color.parseColor("#B5CEE6"));
            opLbl.setTextSize(11.5f);
            opLbl.setPadding(dp(4), dp(6), dp(4), dp(2));
            dockCard.addView(opLbl);

            android.widget.SeekBar opBar = new android.widget.SeekBar(this);
            opBar.setMax(185);
            opBar.setProgress(Math.max(0, tm.getDockGlassAlpha() - 35));
            opBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) {
                    if (!fromUser) return;
                    int alpha = 35 + p;
                    tm.setDockGlassAlpha(alpha);
                    opLbl.setText("iOS Glass Opacity: " + Math.round(alpha / 2.2f) + "%");
                    setResult(RESULT_OK);
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar s) {}
                @Override public void onStopTrackingTouch(android.widget.SeekBar s) {}
            });
            dockCard.addView(opBar);

            TextView radLbl = new TextView(this);
            radLbl.setText("iOS Glass Corner Roundness: " + tm.getDockRadiusDp() + "dp");
            radLbl.setTextColor(Color.parseColor("#B5CEE6"));
            radLbl.setTextSize(11.5f);
            radLbl.setPadding(dp(4), dp(8), dp(4), dp(2));
            dockCard.addView(radLbl);

            android.widget.SeekBar radBar = new android.widget.SeekBar(this);
            radBar.setMax(24);
            radBar.setProgress(Math.max(0, tm.getDockRadiusDp() - 18));
            radBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) {
                    if (!fromUser) return;
                    int r = 18 + p;
                    tm.setDockRadiusDp(r);
                    radLbl.setText("iOS Glass Corner Roundness: " + r + "dp");
                    setResult(RESULT_OK);
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar s) {}
                @Override public void onStopTrackingTouch(android.widget.SeekBar s) {}
            });
            LinearLayout.LayoutParams rBarLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rBarLp.bottomMargin = dp(8);
            dockCard.addView(radBar, rBarLp);
        }

        TextView resetDockBtn = makeChoiceChip("↺  Reset Dock Apps (long-press any dock slot to swap)", false);
        resetDockBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        resetDockBtn.setOnClickListener(v -> {
            tm.resetDockSlots();
            setResult(RESULT_OK);
            Toast.makeText(this, "Dock slots restored to default!", Toast.LENGTH_SHORT).show();
        });
        dockCard.addView(resetDockBtn);
        content.addView(dockCard);

        // 4c. Global Windows Action Center (Super / One Shade Mode) & Permissions Hub
        addSectionTitle("GLOBAL WINDOWS SHADE (ONE SHADE MODE)");
        LinearLayout winCard = makeCard();

        boolean shadeActive = com.nextlauncher3d.notif.WindowsShadeOverlayService.isRunning();
        TextView shadeStatus = new TextView(this);
        shadeStatus.setText(shadeActive ? "●  ACTIVE — Ready over ALL apps (pull from top edge)"
                : "○  NOT RUNNING — Grant 'Display Over Other Apps' & tap Start");
        shadeStatus.setTextColor(shadeActive ? Color.parseColor("#00E676") : Color.parseColor("#FFB74D"));
        shadeStatus.setTextSize(11.8f);
        shadeStatus.setTypeface(null, Typeface.BOLD);
        shadeStatus.setPadding(dp(10), dp(8), dp(10), dp(8));
        shadeStatus.setBackground(makeOptionBg(shadeActive));
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ssLp.bottomMargin = dp(8);
        winCard.addView(shadeStatus, ssLp);

        addSwitchRow(winCard, "Windows Action Center (Home)", tm.isWindowsShadeEnabled(), checked -> {
            tm.setWindowsShadeEnabled(checked);
            setResult(RESULT_OK);
        });
        addSwitchRow(winCard, "Global Shade Over All Apps", tm.isGlobalShadeEnabled(), checked -> {
            tm.setGlobalShadeEnabled(checked);
            setResult(RESULT_OK);
            applyShadeServiceNow(checked);
            renderAllSections();
        });
        addSwitchRow(winCard, "Auto-Start After Phone Reboot", tm.isShadeAutoStartBoot(), checked -> {
            tm.setShadeAutoStartBoot(checked);
            setResult(RESULT_OK);
        });
        addSwitchRow(winCard, "Show Subtle Top Edge Line", tm.isShadeEdgeLineVisible(), checked -> {
            tm.setShadeEdgeLineVisible(checked);
            setResult(RESULT_OK);
            if (tm.isGlobalShadeEnabled()) applyShadeServiceNow(true);
        });
        addSwitchRow(winCard, "Hide System Status Bar (Off = show clock/network/battery %)", tm.isHideSystemStatusBar(), checked -> {
            tm.setHideSystemStatusBar(checked);
            setResult(RESULT_OK);
        });

        TextView zoneLbl = new TextView(this);
        zoneLbl.setText("Top Edge Trigger Area (Pull down over any app):");
        zoneLbl.setTextColor(Color.parseColor("#B5CEE6"));
        zoneLbl.setTextSize(11.5f);
        zoneLbl.setPadding(dp(4), dp(8), dp(4), dp(4));
        winCard.addView(zoneLbl);

        GridLayout zoneGrid = new GridLayout(this);
        zoneGrid.setColumnCount(2);
        int curZone = tm.getShadeTriggerZone();
        int zw = (getResources().getDisplayMetrics().widthPixels - dp(68)) / 2;
        for (int i = 0; i < ThemeManager.SHADE_ZONE_NAMES.length; i++) {
            final int zIdx = i;
            TextView zChip = makeChoiceChip((zIdx == curZone ? "● " : "") + ThemeManager.SHADE_ZONE_NAMES[i], zIdx == curZone);
            zChip.setOnClickListener(v -> {
                tm.setShadeTriggerZone(zIdx);
                setResult(RESULT_OK);
                if (tm.isGlobalShadeEnabled()) applyShadeServiceNow(true);
                renderAllSections();
            });
            GridLayout.LayoutParams zlp = new GridLayout.LayoutParams();
            zlp.width = zw;
            zlp.setMargins(dp(3), dp(3), dp(3), dp(3));
            zoneGrid.addView(zChip, zlp);
        }
        winCard.addView(zoneGrid);

        TextView htLbl = new TextView(this);
        htLbl.setText("Trigger Height Sensitivity: " + tm.getShadeTriggerHeightDp() + "dp");
        htLbl.setTextColor(Color.parseColor("#B5CEE6"));
        htLbl.setTextSize(11.5f);
        htLbl.setPadding(dp(4), dp(8), dp(4), dp(2));
        winCard.addView(htLbl);

        android.widget.SeekBar htBar = new android.widget.SeekBar(this);
        htBar.setMax(36);
        htBar.setProgress(Math.max(0, tm.getShadeTriggerHeightDp() - 16));
        htBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                int val = 16 + p;
                tm.setShadeTriggerHeightDp(val);
                htLbl.setText("Trigger Height Sensitivity: " + val + "dp");
                setResult(RESULT_OK);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar s) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar s) {
                if (tm.isGlobalShadeEnabled()) applyShadeServiceNow(true);
            }
        });
        winCard.addView(htBar);

        TextView startNowBtn = makeChoiceChip("▶  Start / Restart Global Shade Service Now", true);
        startNowBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        startNowBtn.setOnClickListener(v -> {
            tm.setGlobalShadeEnabled(true);
            applyShadeServiceNow(true);
            v.postDelayed(this::renderAllSections, 300L);
        });
        LinearLayout.LayoutParams snLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        snLp.topMargin = dp(8);
        snLp.bottomMargin = dp(6);
        winCard.addView(startNowBtn, snLp);

        boolean hasOverlay = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M
                || Settings.canDrawOverlays(this);
        boolean hasNotif = com.nextlauncher3d.notif.LauncherNotificationService.isConnected();
        boolean hasWrite = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M
                || Settings.System.canWrite(this);
        android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean hasDnd = nm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                && nm.isNotificationPolicyAccessGranted();

        addPermButton(winCard, (hasOverlay ? "✅ " : "⚠ ") + "Display Over Other Apps (Required for Global Shade)",
                () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));
        addPermButton(winCard, (hasNotif ? "✅ " : "⚠ ") + "Notification Access (Live Notifications)",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addPermButton(winCard, (hasWrite ? "✅ " : "⚠ ") + "Modify System Settings (Brightness / Rotation)",
                () -> startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
        addPermButton(winCard, (hasDnd ? "✅ " : "⚠ ") + "Do Not Disturb Access (Quiet Hours)",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));

        TextView note = new TextView(this);
        note.setText("Just like Super Shade / One Shade: once 'Display Over Other Apps' is granted, pulling down from the top edge opens your Windows Action Center over ANY app (WhatsApp, YouTube, Games, etc.) and auto-starts after reboot.");
        note.setTextColor(Color.parseColor("#92AEC9"));
        note.setTextSize(10.8f);
        note.setPadding(dp(4), dp(8), dp(4), dp(2));
        winCard.addView(note);
        content.addView(winCard);

        // 5. Icon Shape (Original Icon first!)
        addSectionTitle("ICON SHAPE (OR ORIGINAL ICON)");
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

        // 6. Performance & Memory Engine
        addSectionTitle("PERFORMANCE & MEMORY ENGINE");
        LinearLayout perfCard = makeCard();

        memoryText = new TextView(this);
        memoryText.setText(PerformanceEngine.get().getMemorySummary(this));
        memoryText.setTextColor(accent);
        memoryText.setTextSize(11.5f);
        memoryText.setTypeface(Typeface.MONOSPACE);
        memoryText.setPadding(dp(10), dp(10), dp(10), dp(10));
        memoryText.setBackground(makeOptionBg(false));
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLp.bottomMargin = dp(8);
        perfCard.addView(memoryText, mLp);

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

        TextView trimBtn = makeChoiceChip("⚡  Optimize & Clear Cache", true);
        trimBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        trimBtn.setOnClickListener(v -> {
            PerformanceEngine.get().clearCaches();
            memoryText.setText(PerformanceEngine.get().getMemorySummary(this));
            Toast.makeText(this, "Cache cleared & memory optimized!", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(6);
        perfCard.addView(trimBtn, trLp);
        content.addView(perfCard);

        // 7. System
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
            finishWithAnim();
        });
        sysCard.addView(resetBtn);

        TextView ver = new TextView(this);
        ver.setText("Next Launcher 3D  •  v17.0.0 Twitter Splash & 5 Distinct Anims\nBrand-Color Splash • Book Fold • Gravity Tilt • Orb Vortex • Deck Swipe");
        ver.setTextColor(Color.parseColor("#7794B4"));
        ver.setTextSize(11f);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(12), 0, dp(2));
        sysCard.addView(ver);
        content.addView(sysCard);
    }

    private View makeDemoCard(String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(190, Color.red(color), Color.green(color), Color.blue(color)), Color.parseColor("#DD0B1526")});
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), color);
        tv.setBackground(gd);
        return tv;
    }

    private void playTransitionPreview(int mode) {
        if (transDemoAnim != null) transDemoAnim.cancel();
        if (demoCardA == null || demoCardB == null) return;

        transDemoAnim = ValueAnimator.ofFloat(0f, 1f, 0f);
        transDemoAnim.setDuration(1800L);
        transDemoAnim.setRepeatCount(ValueAnimator.INFINITE);
        transDemoAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        transDemoAnim.addUpdateListener(a -> {
            float pos = (float) a.getAnimatedValue();
            int w = dp(110);
            int h = dp(74);
            WorkspacePagerView.applyTransitionToView(demoCardA, -pos, w, h, mode);
            WorkspacePagerView.applyTransitionToView(demoCardB, 1f - pos, w, h, mode);
            demoCardA.setTranslationX(demoCardA.getTranslationX() - pos * dp(120));
            demoCardB.setTranslationX(demoCardB.getTranslationX() + (1f - pos) * dp(120));
        });
        transDemoAnim.start();
    }

    private void pickGalleryWallpaper() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            try {
                Intent photoPicker = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES)
                        .setType("image/*");
                startActivityForResult(photoPicker, REQ_PICK_WALLPAPER);
                return;
            } catch (Exception ignored) {}
        }
        Intent[] candidates = new Intent[] {
                new Intent(Intent.ACTION_PICK)
                        .setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*"),
                new Intent(Intent.ACTION_PICK).setType("image/*"),
                new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),
                new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        };
        for (Intent intent : candidates) {
            try {
                startActivityForResult(intent, REQ_PICK_WALLPAPER);
                return;
            } catch (Exception ignored) {}
        }
        Toast.makeText(this, "No gallery app found on this device", Toast.LENGTH_SHORT).show();
    }

    private void applyActiveThemeAsSystemWallpaper() {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(this);
            wm.setResource(tm.getActiveTheme().wallpaperRes);
            Toast.makeText(this, "Set as phone system wallpaper!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not set system wallpaper", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                File outFile = new File(getFilesDir(), "custom_wallpaper.jpg");
                try (FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                tm.setCustomWallpaperPath(outFile.getAbsolutePath());
                PerformanceEngine.get().clearCaches();
                setResult(RESULT_OK);
                Toast.makeText(this, "Custom wallpaper applied!", Toast.LENGTH_SHORT).show();
                renderAllSections();
            } catch (Exception e) {
                Toast.makeText(this, "Failed to load selected image", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void finishWithAnim() {
        finish();
        int[] close = tm.getCloseAnimRes();
        overridePendingTransition(close[0], close[1]);
    }

    @Override
    public void onBackPressed() {
        finishWithAnim();
    }

    @Override
    protected void onDestroy() {
        if (transDemoAnim != null) transDemoAnim.cancel();
        super.onDestroy();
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
        tv.setTextSize(12.2f);
        tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setBackground(makeOptionBg(selected));
        tv.setClickable(true);
        return tv;
    }

    private interface ToggleCallback { void onToggle(boolean checked); }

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

    private void addPermButton(LinearLayout parent, String label, Runnable onClick) {
        TextView btn = makeChoiceChip(label, label.startsWith("✅"));
        btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        btn.setPadding(dp(12), dp(10), dp(12), dp(10));
        btn.setOnClickListener(v -> {
            try { onClick.run(); }
            catch (Exception e) { Toast.makeText(this, "Cannot open this setting on device", Toast.LENGTH_SHORT).show(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        parent.addView(btn, lp);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (skipFirstResume) {
            skipFirstResume = false;
            return;
        }
        if (content != null) {
            try { renderAllSections(); } catch (Throwable ignored) {}
        }
    }

    private android.graphics.Bitmap getThemeThumbnail(int resId) {
        android.graphics.Bitmap cached = thumbCache.get(resId);
        if (cached != null && !cached.isRecycled()) return cached;
        try {
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = 8;
            opts.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(getResources(), resId, opts);
            if (bmp != null) thumbCache.put(resId, bmp);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void configureVisibleStatusBar() {
        try {
            android.view.Window window = getWindow();
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                window.setStatusBarColor(Color.parseColor("#060C18"));
                window.setNavigationBarColor(Color.parseColor("#060C18"));
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R
                    && window.peekDecorView() != null) {
                android.view.WindowInsetsController ctrl = window.getInsetsController();
                if (ctrl != null) {
                    ctrl.show(android.view.WindowInsets.Type.statusBars()
                            | android.view.WindowInsets.Type.navigationBars());
                    ctrl.setSystemBarsAppearance(0,
                            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            }
        } catch (Throwable ignored) {}
    }

    private void applyShadeServiceNow(boolean enable) {
        Intent svc = new Intent(this, com.nextlauncher3d.notif.WindowsShadeOverlayService.class);
        if (!enable) {
            try { stopService(svc); } catch (Exception ignored) {}
            Toast.makeText(this, "Global Shade paused", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean canOverlay = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M
                || Settings.canDrawOverlays(this);
        if (!canOverlay) {
            Toast.makeText(this, "Grant 'Display Over Other Apps' below first!", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {}
            return;
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
            Toast.makeText(this, "Global Shade active over all apps!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not start Global Shade: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }
}
