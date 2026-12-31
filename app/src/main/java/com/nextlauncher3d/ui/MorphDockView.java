package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextlauncher3d.R;

/**
 * Floating Liquid Morph Dock directly inspired by reference GIF #4:
 * Features a sleek pill bar with a glowing circular active orb that smoothly glides
 * and lifts above the dock notch whenever switching between:
 * Home • Phone • Apps • Search • Settings (ONE clean dedicated Settings button!).
 */
public class MorphDockView extends FrameLayout {
    public interface Listener {
        void onHome();
        void onPhone();
        void onApps();
        void onSearch();
        void onSettings();
    }

    private static final int TAB_COUNT = 5;
    private static final OvershootInterpolator SPRING = new OvershootInterpolator(1.6f);

    private final View dockBg;
    private final View activeOrb;
    private final LinearLayout row;
    private final LinearLayout[] tabs = new LinearLayout[TAB_COUNT];
    private final TextView[] labels = new TextView[TAB_COUNT];
    private final View[] iconViews = new View[TAB_COUNT];

    private int activeIndex = 2; // Center Apps orb
    private int accentColor = Color.parseColor("#00E5FF");
    private Listener listener;

    public MorphDockView(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);

        dockBg = new View(context);
        LayoutParams bgLp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(64), Gravity.BOTTOM);
        addView(dockBg, bgLp);

        // Lifting active orb indicator (morphs horizontally with spring bounce!)
        activeOrb = new View(context);
        LayoutParams orbLp = new LayoutParams(dp(56), dp(56), Gravity.BOTTOM | Gravity.START);
        orbLp.bottomMargin = dp(24);
        addView(activeOrb, orbLp);

        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LayoutParams rowLp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(84), Gravity.BOTTOM);
        addView(row, rowLp);

        String[] names = {"Home", "Phone", "Apps", "Search", "Settings"};
        String[] glyphs = {"⌂", "☎", "", "⌕", "⚙"};

        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            cell.setPadding(0, 0, 0, dp(9));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setClipChildren(false);

            View icon;
            if (i == 2) {
                ImageView orbImg = new ImageView(context);
                orbImg.setImageResource(R.drawable.ic_orb_3d);
                orbImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(38), dp(38));
                cell.addView(orbImg, imgLp);
                icon = orbImg;
            } else {
                TextView tvIcon = new TextView(context);
                tvIcon.setText(glyphs[i]);
                tvIcon.setTextSize(21f);
                tvIcon.setGravity(Gravity.CENTER);
                tvIcon.setTextColor(Color.WHITE);
                cell.addView(tvIcon, new LinearLayout.LayoutParams(dp(36), dp(34)));
                icon = tvIcon;
            }

            TextView lbl = new TextView(context);
            lbl.setText(names[i]);
            lbl.setTextSize(9.5f);
            lbl.setGravity(Gravity.CENTER);
            lbl.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(2);
            cell.addView(lbl, lLp);

            cell.setOnClickListener(v -> {
                selectTab(idx, true);
                if (listener == null) return;
                if (idx == 0) listener.onHome();
                else if (idx == 1) listener.onPhone();
                else if (idx == 2) listener.onApps();
                else if (idx == 3) listener.onSearch();
                else listener.onSettings();
            });

            row.addView(cell, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            tabs[i] = cell;
            labels[i] = lbl;
            iconViews[i] = icon;
        }

        applyTheme(accentColor);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public View getTabView(int index) {
        if (index >= 0 && index < tabs.length) return tabs[index];
        return this;
    }

    public void applyTheme(int accent) {
        this.accentColor = accent;

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(232, 16, 26, 44), Color.argb(245, 7, 13, 24)});
        bg.setCornerRadius(dp(28));
        bg.setStroke(dp(1), Color.argb(145, Color.red(accent), Color.green(accent), Color.blue(accent)));
        dockBg.setBackground(bg);

        GradientDrawable orb = new GradientDrawable();
        orb.setShape(GradientDrawable.OVAL);
        orb.setColor(Color.argb(235, Color.red(accent), Color.green(accent), Color.blue(accent)));
        orb.setStroke(dp(4), Color.argb(120, 6, 12, 24));
        activeOrb.setBackground(orb);

        updateTabVisuals(false);
    }

    public void selectTab(int index, boolean animate) {
        this.activeIndex = Math.max(0, Math.min(TAB_COUNT - 1, index));
        updateTabVisuals(animate);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) updateTabVisuals(false);
    }

    private void updateTabVisuals(boolean animate) {
        int w = getWidth();
        if (w <= 0) return;
        float slotW = w / (float) TAB_COUNT;
        float targetX = activeIndex * slotW + (slotW - dp(56)) * 0.5f;

        if (animate) {
            activeOrb.animate().cancel();
            activeOrb.animate()
                    .translationX(targetX)
                    .scaleX(1.08f)
                    .scaleY(1.08f)
                    .setDuration(300L)
                    .setInterpolator(SPRING)
                    .withEndAction(() -> activeOrb.animate().scaleX(1f).scaleY(1f).setDuration(140L).start())
                    .start();
        } else {
            activeOrb.setTranslationX(targetX);
        }

        for (int i = 0; i < TAB_COUNT; i++) {
            boolean isActive = (i == activeIndex);
            float liftY = isActive ? -dp(18) : 0f;
            float scale = isActive ? 1.15f : 0.96f;
            if (animate) {
                iconViews[i].animate().cancel();
                iconViews[i].animate().translationY(liftY).scaleX(scale).scaleY(scale)
                        .setDuration(280L).setInterpolator(SPRING).start();
            } else {
                iconViews[i].setTranslationY(liftY);
                iconViews[i].setScaleX(scale);
                iconViews[i].setScaleY(scale);
            }
            if (iconViews[i] instanceof TextView) {
                ((TextView) iconViews[i]).setTextColor(isActive ? Color.parseColor("#07101E") : Color.parseColor("#D8ECFF"));
            }
            labels[i].setTextColor(isActive ? accentColor : Color.parseColor("#99B8DA"));
            labels[i].setAlpha(isActive ? 1f : 0.85f);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
