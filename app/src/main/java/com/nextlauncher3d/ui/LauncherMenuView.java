package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.Animation;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextlauncher3d.R;
import com.nextlauncher3d.animations.QuickInOutAnimation;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Next Launcher 3D v2.0 Command Center with 4 sleek tabs:
 * 1. Themes (Live HD 3D wallpaper gallery with thumbnails!)
 * 2. Effects (6 3D page transitions + 4 OpenGL ES 2.0 scenes)
 * 3. Icons (5 3D icon shapes + Shake/Edit Mode + Jelly Shake wave + Labels)
 * 4. System (Sound FX, Gyro Tilt Parallax, Default Home, Reset Layout, Info)
 */
public class LauncherMenuView extends FrameLayout {
    public interface MenuListener {
        void onThemeSelected(int themeIndex);
        void onTransitionSelected(int mode);
        void onSceneSelected(int sceneMode);
        void onIconShapeSelected(int shape);
        void onToggleEditMode();
        void onPlayJellyDemo();
        void onToggleSound();
        void onToggleLabels();
        void onToggleTilt();
        void onSetDefaultHome();
        void onResetLayout();
    }

    private final ThemeManager themeManager;
    private final LinearLayout panel;
    private final TextView titleView;
    private final TextView[] tabButtons = new TextView[4];
    private final LinearLayout contentArea;
    private int currentTab = 0;
    private MenuListener listener;

    public LauncherMenuView(Context context, ThemeManager themeManager) {
        super(context);
        this.themeManager = themeManager;
        setBackgroundColor(Color.parseColor("#99020610"));
        setVisibility(GONE);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(16));
        panel.setClickable(true);

        // Hero banner preview strip
        ImageView hero = new ImageView(context);
        hero.setImageResource(R.drawable.banner_hero);
        hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(88));
        heroLp.bottomMargin = dp(10);
        panel.addView(hero, heroLp);

        titleView = new TextView(context);
        titleView.setText("NEXT LAUNCHER 3D  •  COMMAND CENTER");
        titleView.setTextSize(13.5f);
        titleView.setLetterSpacing(0.08f);
        titleView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tLp.bottomMargin = dp(10);
        panel.addView(titleView, tLp);

        // Tabs row
        LinearLayout tabRow = new LinearLayout(context);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] tabs = {"Themes", "Effects", "Icons", "System"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = new TextView(context);
            tv.setText(tabs[i]);
            tv.setTextSize(12f);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(4), dp(8), dp(4), dp(8));
            tv.setOnClickListener(v -> {
                currentTab = idx;
                renderTab();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = dp(5);
            tabRow.addView(tv, lp);
            tabButtons[i] = tv;
        }
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        trLp.bottomMargin = dp(12);
        panel.addView(tabRow, trLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        contentArea = new LinearLayout(context);
        contentArea.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(contentArea, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(330)));

        TextView closeBtn = makePill("DONE", true);
        closeBtn.setOnClickListener(v -> close());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(10);
        panel.addView(closeBtn, cLp);

        LayoutParams pLp = new LayoutParams(dp(336), LayoutParams.WRAP_CONTENT);
        pLp.gravity = Gravity.CENTER;
        addView(panel, pLp);

        applyPanelTheme();
    }

    public void setMenuListener(MenuListener listener) {
        this.listener = listener;
    }

    public void openAtTab(int tabIndex) {
        currentTab = tabIndex;
        applyPanelTheme();
        renderTab();
        setVisibility(VISIBLE);
        setAlpha(1f);
        panel.setAlpha(1f);
        panel.startAnimation(new QuickInOutAnimation(panel, true, 240L));
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        QuickInOutAnimation out = new QuickInOutAnimation(panel, false, 200L);
        out.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                panel.clearAnimation();
                setVisibility(GONE);
            }
        });
        panel.startAnimation(out);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    private void applyPanelTheme() {
        int accent = themeManager.getAccentColor();
        titleView.setTextColor(accent);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F00A1426"), Color.parseColor("#F0050A14")});
        bg.setCornerRadius(dp(24));
        bg.setStroke(Math.max(2, dp(1)), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    private void styleTabs() {
        int accent = themeManager.getAccentColor();
        for (int i = 0; i < 4; i++) {
            boolean active = (i == currentTab);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            if (active) {
                gd.setColor(Color.argb(85, Color.red(accent), Color.green(accent), Color.blue(accent)));
                gd.setStroke(Math.max(2, dp(1)), accent);
                tabButtons[i].setTextColor(accent);
                tabButtons[i].setTypeface(null, Typeface.BOLD);
            } else {
                gd.setColor(Color.parseColor("#44142238"));
                gd.setStroke(1, Color.parseColor("#33FFFFFF"));
                tabButtons[i].setTextColor(Color.parseColor("#CCD4E6FF"));
                tabButtons[i].setTypeface(null, Typeface.NORMAL);
            }
            tabButtons[i].setBackground(gd);
        }
    }

    private void renderTab() {
        styleTabs();
        contentArea.removeAllViews();

        if (currentTab == 0) renderThemesTab();
        else if (currentTab == 1) renderEffectsTab();
        else if (currentTab == 2) renderIconsTab();
        else renderSystemTab();
    }

    private void renderThemesTab() {
        addSectionLabel("HD 3D Wallpaper & Accent Themes (8)");
        GridLayout grid = new GridLayout(getContext());
        grid.setColumnCount(2);
        int active = themeManager.getThemeIndex();

        for (int i = 0; i < ThemeManager.THEMES.length; i++) {
            final int idx = i;
            ThemeManager.ThemeSpec spec = ThemeManager.THEMES[i];

            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(5), dp(5), dp(5), dp(7));
            GradientDrawable cBg = new GradientDrawable();
            cBg.setColor(Color.parseColor("#880A1526"));
            cBg.setCornerRadius(dp(14));
            cBg.setStroke(idx == active ? dp(2) : dp(1),
                    idx == active ? spec.accentColor : Color.parseColor("#44FFFFFF"));
            card.setBackground(cBg);

            ImageView thumb = new ImageView(getContext());
            thumb.setImageResource(spec.wallpaperRes);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(thumb, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(96)));

            TextView label = new TextView(getContext());
            label.setText((idx == active ? "● " : "") + spec.name);
            label.setTextColor(idx == active ? spec.accentColor : Color.WHITE);
            label.setTextSize(11.5f);
            label.setTypeface(null, idx == active ? Typeface.BOLD : Typeface.NORMAL);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(5);
            card.addView(label, lLp);

            card.setOnClickListener(v -> {
                if (listener != null) listener.onThemeSelected(idx);
                applyPanelTheme();
                renderThemesTab();
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = dp(144);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            grid.addView(card, glp);
        }
        contentArea.addView(grid);
    }

    private void renderEffectsTab() {
        addSectionLabel("3D Page Transition");
        int curT = themeManager.getTransitionMode();
        for (int i = 0; i < WorkspacePagerView.TRANSITION_NAMES.length; i++) {
            final int mode = i;
            TextView pill = makePill((mode == curT ? "●  " : "") + WorkspacePagerView.TRANSITION_NAMES[i], mode == curT);
            pill.setOnClickListener(v -> {
                if (listener != null) listener.onTransitionSelected(mode);
                renderEffectsTab();
            });
            addRowItem(pill);
        }

        addSectionLabel("OpenGL ES 2.0 Live 3D Scene");
        int curS = themeManager.getSceneMode();
        for (int i = 0; i < ThemeManager.SCENE_NAMES.length; i++) {
            final int mode = i;
            TextView pill = makePill((mode == curS ? "●  " : "") + ThemeManager.SCENE_NAMES[i], mode == curS);
            pill.setOnClickListener(v -> {
                if (listener != null) listener.onSceneSelected(mode);
                renderEffectsTab();
            });
            addRowItem(pill);
        }
    }

    private void renderIconsTab() {
        addSectionLabel("3D Icon Frame Shape");
        int curShape = themeManager.getIconShape();
        for (int i = 0; i < ThemeManager.SHAPE_NAMES.length; i++) {
            final int shape = i;
            TextView pill = makePill((shape == curShape ? "●  " : "") + ThemeManager.SHAPE_NAMES[i], shape == curShape);
            pill.setOnClickListener(v -> {
                if (listener != null) listener.onIconShapeSelected(shape);
                renderIconsTab();
            });
            addRowItem(pill);
        }

        addSectionLabel("Signature Next 3D Actions");
        TextView shakeBtn = makePill("Toggle Edit / Shake Mode", false);
        shakeBtn.setOnClickListener(v -> {
            if (listener != null) listener.onToggleEditMode();
            close();
        });
        addRowItem(shakeBtn);

        TextView jellyBtn = makePill("Trigger Jelly Shake Wave", true);
        jellyBtn.setOnClickListener(v -> {
            if (listener != null) listener.onPlayJellyDemo();
            close();
        });
        addRowItem(jellyBtn);

        TextView lblBtn = makePill("Icon Labels: " + (themeManager.isShowLabels() ? "ON" : "OFF"), themeManager.isShowLabels());
        lblBtn.setOnClickListener(v -> {
            if (listener != null) listener.onToggleLabels();
            renderIconsTab();
        });
        addRowItem(lblBtn);
    }

    private void renderSystemTab() {
        addSectionLabel("Experience & Sensors");
        TextView sfxBtn = makePill("Sci-Fi Sound FX: " + (themeManager.isSoundEnabled() ? "ON" : "OFF"), themeManager.isSoundEnabled());
        sfxBtn.setOnClickListener(v -> {
            if (listener != null) listener.onToggleSound();
            renderSystemTab();
        });
        addRowItem(sfxBtn);

        TextView tiltBtn = makePill("3D Tilt Parallax: " + (themeManager.isTiltParallax() ? "ON" : "OFF"), themeManager.isTiltParallax());
        tiltBtn.setOnClickListener(v -> {
            if (listener != null) listener.onToggleTilt();
            renderSystemTab();
        });
        addRowItem(tiltBtn);

        addSectionLabel("Launcher Controls");
        TextView homeBtn = makePill("Set as Default Home Launcher", true);
        homeBtn.setOnClickListener(v -> {
            if (listener != null) listener.onSetDefaultHome();
            close();
        });
        addRowItem(homeBtn);

        TextView resetBtn = makePill("Reset Workspace Layout", false);
        resetBtn.setOnClickListener(v -> {
            if (listener != null) listener.onResetLayout();
            close();
        });
        addRowItem(resetBtn);

        TextView info = new TextView(getContext());
        info.setText("Next Launcher 3D v2.0.0\nPorted 8 Smali animations + GLES 2.0\n8 HD Themes • 6 Transitions • 5 Icon Shapes\nGestures: Swipe ↑ Drawer • Double-Tap Jelly Wave");
        info.setTextColor(Color.parseColor("#88AACC"));
        info.setTextSize(11f);
        info.setGravity(Gravity.CENTER);
        info.setPadding(dp(8), dp(14), dp(8), dp(4));
        contentArea.addView(info);
    }

    private void addSectionLabel(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#99B8DA"));
        tv.setTextSize(11.5f);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(6);
        contentArea.addView(tv, lp);
    }

    private void addRowItem(TextView tv) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        contentArea.addView(tv, lp);
    }

    private TextView makePill(String text, boolean highlighted) {
        int accent = themeManager.getAccentColor();
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(12.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setTextColor(highlighted ? accent : Color.WHITE);
        tv.setTypeface(null, highlighted ? Typeface.BOLD : Typeface.NORMAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(16));
        gd.setColor(highlighted
                ? Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent))
                : Color.parseColor("#44142238"));
        gd.setStroke(Math.max(1, dp(1)), highlighted ? accent : Color.parseColor("#44FFFFFF"));
        tv.setBackground(gd);
        return tv;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
