package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextlauncher3d.R;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Dual-mode Customizable Dock supporting BOTH styles requested by the user:
 * 1. CLEAN DOCK: Minimalist sleek flat pill dock with zero orb bulge
 * 2. 3D MORPH DOCK: High-UX 3D perspective pill dock with spring-lifting active orb!
 *
 * Every single one of the 5 slots can be customized with ANY installed app
 * via long-press (opens Dock App Picker) or inside Launcher Settings!
 */
public class MorphDockView extends FrameLayout {
    public interface Listener {
        void onDefaultSlotTap(int slotIndex); // 0=Home, 1=Phone, 2=Apps, 3=Search, 4=Settings
        void onCustomAppTap(LauncherItem item, View sourceView);
        void onSlotLongPress(int slotIndex);
    }

    private static final int TAB_COUNT = 5;
    private static final OvershootInterpolator SPRING = new OvershootInterpolator(1.7f);

    private final View dockBg;
    private final View activeOrb;
    private final LinearLayout row;
    private final LinearLayout[] tabs = new LinearLayout[TAB_COUNT];
    private final FrameLayout[] iconHolders = new FrameLayout[TAB_COUNT];
    private final TextView[] labels = new TextView[TAB_COUNT];
    private final LauncherItem[] customItems = new LauncherItem[TAB_COUNT];

    private int activeIndex = 2;
    private int dockStyle = ThemeManager.DOCK_STYLE_3D_MORPH;
    private int accentColor = Color.parseColor("#00E5FF");
    private Listener listener;

    private static final String[] DEFAULT_NAMES = {"Home", "Phone", "Apps", "Search", "Settings"};
    private static final String[] DEFAULT_GLYPHS = {"⌂", "☎", "", "⌕", "⚙"};

    public MorphDockView(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
        setCameraDistance(2200f);

        dockBg = new View(context);
        addView(dockBg, new LayoutParams(LayoutParams.MATCH_PARENT, dp(64), Gravity.BOTTOM));

        activeOrb = new View(context);
        LayoutParams orbLp = new LayoutParams(dp(56), dp(56), Gravity.BOTTOM | Gravity.START);
        orbLp.bottomMargin = dp(24);
        addView(activeOrb, orbLp);

        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, dp(84), Gravity.BOTTOM));

        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            cell.setPadding(0, 0, 0, dp(9));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setClipChildren(false);

            FrameLayout holder = new FrameLayout(context);
            cell.addView(holder, new LinearLayout.LayoutParams(dp(40), dp(38)));

            TextView lbl = new TextView(context);
            lbl.setText(DEFAULT_NAMES[i]);
            lbl.setTextSize(9.2f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            lbl.setGravity(Gravity.CENTER);
            lbl.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(2);
            cell.addView(lbl, lLp);

            // Smooth tactile 3D press feedback
            cell.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(85L).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(240L).setInterpolator(SPRING).start();
                        break;
                }
                return false;
            });

            cell.setOnClickListener(v -> {
                selectTab(idx, true);
                if (listener == null) return;
                if (customItems[idx] != null) listener.onCustomAppTap(customItems[idx], v);
                else listener.onDefaultSlotTap(idx);
            });

            cell.setOnLongClickListener(v -> {
                if (listener != null) listener.onSlotLongPress(idx);
                return true;
            });

            row.addView(cell, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            tabs[i] = cell;
            iconHolders[i] = holder;
            labels[i] = lbl;
        }

        rebuildSlotIcons();
        applyThemeAndStyle(accentColor, dockStyle);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public View getTabView(int index) { return (index >= 0 && index < tabs.length) ? tabs[index] : this; }

    public void setCustomItems(LauncherItem[] items) {
        for (int i = 0; i < TAB_COUNT; i++) {
            customItems[i] = (items != null && i < items.length) ? items[i] : null;
        }
        rebuildSlotIcons();
        updateTabVisuals(false);
    }

    private void rebuildSlotIcons() {
        for (int i = 0; i < TAB_COUNT; i++) {
            FrameLayout holder = iconHolders[i];
            holder.removeAllViews();
            if (customItems[i] != null && customItems[i].icon != null) {
                ImageView iv = new ImageView(getContext());
                iv.setImageDrawable(customItems[i].icon);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                holder.addView(iv, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
                labels[i].setText(customItems[i].title);
            } else if (i == 2) {
                ImageView orbImg = new ImageView(getContext());
                orbImg.setImageResource(R.drawable.ic_orb_3d);
                orbImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
                holder.addView(orbImg, new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER));
                labels[i].setText(DEFAULT_NAMES[i]);
            } else {
                TextView tv = new TextView(getContext());
                tv.setText(DEFAULT_GLYPHS[i]);
                tv.setTextSize(20f);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(Color.WHITE);
                holder.addView(tv, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
                labels[i].setText(DEFAULT_NAMES[i]);
            }
        }
    }

    public void applyTheme(int accent) {
        applyThemeAndStyle(accent, dockStyle);
    }

    public void applyThemeAndStyle(int accent, int style) {
        this.accentColor = accent;
        this.dockStyle = style;

        boolean isClean = (style == ThemeManager.DOCK_STYLE_CLEAN);
        activeOrb.setVisibility(isClean ? GONE : VISIBLE);

        GradientDrawable bg;
        if (isClean) {
            bg = new GradientDrawable();
            bg.setColor(Color.argb(175, 10, 14, 24));
            bg.setCornerRadius(dp(24));
            bg.setStroke(dp(1), Color.argb(65, 255, 255, 255));
            dockBg.setRotationX(0f);
        } else {
            bg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.argb(232, 18, 28, 48), Color.argb(248, 7, 13, 24)});
            bg.setCornerRadius(dp(28));
            bg.setStroke(dp(1), Color.argb(165, Color.red(accent), Color.green(accent), Color.blue(accent)));
            dockBg.setCameraDistance(1800f);
            dockBg.setRotationX(10f); // Subtle high-UX 3D dock tray tilt!
        }
        dockBg.setBackground(bg);

        GradientDrawable orb = new GradientDrawable();
        orb.setShape(GradientDrawable.OVAL);
        orb.setColor(Color.argb(238, Color.red(accent), Color.green(accent), Color.blue(accent)));
        orb.setStroke(dp(4), Color.argb(130, 6, 12, 24));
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
        boolean isClean = (dockStyle == ThemeManager.DOCK_STYLE_CLEAN);

        if (!isClean) {
            float slotW = w / (float) TAB_COUNT;
            float targetX = activeIndex * slotW + (slotW - dp(56)) * 0.5f;
            if (animate) {
                activeOrb.animate().cancel();
                activeOrb.animate()
                        .translationX(targetX)
                        .scaleX(1.08f).scaleY(1.08f)
                        .setDuration(300L)
                        .setInterpolator(SPRING)
                        .withEndAction(() -> activeOrb.animate().scaleX(1f).scaleY(1f).setDuration(150L).start())
                        .start();
            } else {
                activeOrb.setTranslationX(targetX);
            }
        }

        for (int i = 0; i < TAB_COUNT; i++) {
            boolean isActive = (i == activeIndex);
            float liftY = (!isClean && isActive) ? -dp(18) : 0f;
            float scale = (!isClean && isActive) ? 1.15f : (isClean && isActive ? 1.08f : 0.96f);
            if (animate) {
                iconHolders[i].animate().cancel();
                iconHolders[i].animate().translationY(liftY).scaleX(scale).scaleY(scale)
                        .setDuration(280L).setInterpolator(SPRING).start();
            } else {
                iconHolders[i].setTranslationY(liftY);
                iconHolders[i].setScaleX(scale);
                iconHolders[i].setScaleY(scale);
            }
            if (iconHolders[i].getChildCount() > 0 && iconHolders[i].getChildAt(0) instanceof TextView) {
                ((TextView) iconHolders[i].getChildAt(0)).setTextColor(
                        (!isClean && isActive) ? Color.parseColor("#07101E") : (isActive ? accentColor : Color.parseColor("#D8ECFF")));
            }
            labels[i].setTextColor(isActive ? accentColor : Color.parseColor("#A5C2DF"));
            labels[i].setAlpha(isClean ? (isActive ? 1f : 0.72f) : (isActive ? 1f : 0.85f));
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
