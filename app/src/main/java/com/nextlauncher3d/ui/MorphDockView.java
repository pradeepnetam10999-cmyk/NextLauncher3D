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
 * Dual-mode Customizable Dock redesigned per user feedback:
 * 1. CLEAN DOCK: Pure simple floating icons directly on the wallpaper — ZERO box, ZERO border, ZERO glass!
 * 2. iOS GLASS 3D DOCK: Frosted translucent iOS glass capsule with bright hairline rim,
 *    adjustable Glass Opacity & Corner Radius, and lifting 3D frosted orb lens!
 */
public class MorphDockView extends FrameLayout {
    public interface Listener {
        void onDefaultSlotTap(int slotIndex);
        void onCustomAppTap(LauncherItem item, View sourceView);
        void onSlotLongPress(int slotIndex);
    }

    private static final int TAB_COUNT = 5;
    private static final OvershootInterpolator SPRING = new OvershootInterpolator(1.75f);

    private final View dockBg;
    private final View glassSheen;
    private final View activeOrb;
    private final LinearLayout row;
    private final LinearLayout[] tabs = new LinearLayout[TAB_COUNT];
    private final FrameLayout[] iconHolders = new FrameLayout[TAB_COUNT];
    private final TextView[] labels = new TextView[TAB_COUNT];
    private final LauncherItem[] customItems = new LauncherItem[TAB_COUNT];

    private int activeIndex = 2;
    private int dockStyle = ThemeManager.DOCK_STYLE_IOS_GLASS;
    private int glassAlpha = 118;
    private int radiusDp = 32;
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
        addView(dockBg, new LayoutParams(LayoutParams.MATCH_PARENT, dp(68), Gravity.BOTTOM));

        // Top specular glass reflection strip for authentic iOS frosted capsule look
        glassSheen = new View(context);
        LayoutParams shLp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(26), Gravity.BOTTOM);
        shLp.bottomMargin = dp(40);
        shLp.leftMargin = dp(10);
        shLp.rightMargin = dp(10);
        addView(glassSheen, shLp);

        activeOrb = new View(context);
        LayoutParams orbLp = new LayoutParams(dp(56), dp(56), Gravity.BOTTOM | Gravity.START);
        orbLp.bottomMargin = dp(24);
        addView(activeOrb, orbLp);

        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, dp(86), Gravity.BOTTOM));

        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            cell.setPadding(0, 0, 0, dp(10));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setClipChildren(false);

            FrameLayout holder = new FrameLayout(context);
            cell.addView(holder, new LinearLayout.LayoutParams(dp(42), dp(40)));

            TextView lbl = new TextView(context);
            lbl.setText(DEFAULT_NAMES[i]);
            lbl.setTextSize(9.2f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            lbl.setGravity(Gravity.CENTER);
            lbl.setShadowLayer(1.8f, 0f, 1.2f, Color.argb(200, 0, 0, 0));
            lbl.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(2);
            cell.addView(lbl, lLp);

            cell.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(0.86f).scaleY(0.86f).setDuration(85L).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(250L).setInterpolator(SPRING).start();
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
        applyConfig(accentColor, dockStyle, glassAlpha, radiusDp);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public View getTabView(int index) { return (index >= 0 && index < tabs.length) ? tabs[index] : this; }

    private boolean drawerModeEnabled = true;

    public void setDrawerModeEnabled(boolean enabled) {
        if (this.drawerModeEnabled == enabled) return;
        this.drawerModeEnabled = enabled;
        rebuildSlotIcons();
        updateTabVisuals(false);
    }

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
                holder.addView(iv, new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER));
                labels[i].setText(customItems[i].title);
            } else if (i == 2 && drawerModeEnabled) {
                ImageView orbImg = new ImageView(getContext());
                orbImg.setImageResource(R.drawable.ic_orb_3d);
                orbImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
                holder.addView(orbImg, new FrameLayout.LayoutParams(dp(39), dp(39), Gravity.CENTER));
                labels[i].setText(DEFAULT_NAMES[i]);
            } else if (i == 2) {
                TextView tv = new TextView(getContext());
                tv.setText("⊞");
                tv.setTextSize(21f);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(Color.WHITE);
                tv.setShadowLayer(1.8f, 0f, 1.2f, Color.argb(200, 0, 0, 0));
                holder.addView(tv, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
                labels[i].setText("Pages");
            } else {
                TextView tv = new TextView(getContext());
                tv.setText(DEFAULT_GLYPHS[i]);
                tv.setTextSize(20f);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(Color.WHITE);
                tv.setShadowLayer(1.8f, 0f, 1.2f, Color.argb(200, 0, 0, 0));
                holder.addView(tv, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
                labels[i].setText(DEFAULT_NAMES[i]);
            }
        }
    }

    public void applyConfig(int accent, int style, int alpha, int cornerDp) {
        this.accentColor = accent;
        this.dockStyle = style;
        this.glassAlpha = alpha;
        this.radiusDp = cornerDp;

        boolean isClean = (style == ThemeManager.DOCK_STYLE_CLEAN);

        if (isClean) {
            // Pure floating app icons — NO background, NO boundary, NO glass, NO orb!
            dockBg.setVisibility(GONE);
            glassSheen.setVisibility(GONE);
            activeOrb.setVisibility(GONE);
        } else {
            // Redesigned Frosted iOS Glass 3D Dock!
            dockBg.setVisibility(VISIBLE);
            glassSheen.setVisibility(VISIBLE);
            activeOrb.setVisibility(VISIBLE);

            int topGlass = Color.argb(Math.min(245, alpha + 38), 245, 250, 255);
            int midGlass = Color.argb(alpha, 195, 220, 245);
            int botGlass = Color.argb(Math.max(25, alpha - 18), 35, 52, 78);

            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{topGlass, midGlass, botGlass});
            bg.setCornerRadius(dp(cornerDp));
            // Crisp iOS hairline frosted glass rim
            bg.setStroke(dp(1), Color.argb(145, 255, 255, 255));
            dockBg.setBackground(bg);
            dockBg.setCameraDistance(1800f);
            dockBg.setRotationX(8f);

            GradientDrawable sheen = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.argb(72, 255, 255, 255), Color.TRANSPARENT});
            sheen.setCornerRadius(dp(cornerDp));
            glassSheen.setBackground(sheen);

            // Frosted liquid-glass glowing 3D orb lens!
            GradientDrawable orb = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{
                            Color.argb(215, 255, 255, 255),
                            Color.argb(200, Color.red(accent), Color.green(accent), Color.blue(accent))
                    });
            orb.setShape(GradientDrawable.OVAL);
            orb.setStroke(dp(2), Color.argb(210, 255, 255, 255));
            activeOrb.setBackground(orb);
        }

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
                activeOrb.animate().translationX(targetX).scaleX(1.10f).scaleY(1.10f)
                        .setDuration(340L).setInterpolator(SPRING)
                        .withEndAction(() -> activeOrb.animate().scaleX(1f).scaleY(1f).setDuration(160L).start())
                        .start();
            } else {
                activeOrb.setTranslationX(targetX);
            }
        }

        for (int i = 0; i < TAB_COUNT; i++) {
            boolean isActive = (i == activeIndex);
            float liftY = (!isClean && isActive) ? -dp(18) : 0f;
            float scale = (!isClean && isActive) ? 1.15f : (isClean && isActive ? 1.06f : 0.96f);
            if (animate) {
                iconHolders[i].animate().cancel();
                iconHolders[i].animate().translationY(liftY).scaleX(scale).scaleY(scale)
                        .setDuration(300L).setInterpolator(SPRING).start();
            } else {
                iconHolders[i].setTranslationY(liftY);
                iconHolders[i].setScaleX(scale);
                iconHolders[i].setScaleY(scale);
            }
            if (iconHolders[i].getChildCount() > 0 && iconHolders[i].getChildAt(0) instanceof TextView) {
                ((TextView) iconHolders[i].getChildAt(0)).setTextColor(
                        (!isClean && isActive) ? Color.parseColor("#0A1526") : Color.WHITE);
            }
            labels[i].setTextColor(isClean ? Color.WHITE : (isActive ? Color.WHITE : Color.parseColor("#E6F2FF")));
            labels[i].setAlpha(isClean ? 0.92f : (isActive ? 1f : 0.85f));
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
