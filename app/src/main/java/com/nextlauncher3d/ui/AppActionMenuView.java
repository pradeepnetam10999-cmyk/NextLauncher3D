package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextlauncher3d.model.LauncherItem;

/**
 * Glassmorphic animated popup menu shown on Home Screen app/folder touch-and-hold:
 * - Move Left / Right (1-tap reorder) & Drag Mode (full free drag/drop + folder merge)
 * - Remove from Home (keeps app installed)
 * - App Info / App Settings (ACTION_APPLICATION_DETAILS_SETTINGS)
 * - Uninstall App (non-system apps)
 */
public class AppActionMenuView extends FrameLayout {
    public interface Listener {
        void onMoveDragMode(LauncherItem item, View sourceView);
        void onMoveStep(LauncherItem item, int direction); // -1 = left, +1 = right
        void onMoveToPage(LauncherItem item, int targetPage);
        void onRemoveFromHome(LauncherItem item, View sourceView);
        void onAppInfo(LauncherItem item);
        void onUninstall(LauncherItem item);
        void onOpenFolder(LauncherItem folder, Rect sourceRect);
    }

    private final LinearLayout card;
    private final LinearLayout headerRow;
    private final ImageView iconImg;
    private final TextView titleView;
    private final LinearLayout actionsBox;
    private Listener listener;
    private int accent = Color.parseColor("#00E5FF");
    private boolean isOpen = false;

    public AppActionMenuView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#7A020610"));
        setVisibility(GONE);
        setAlpha(0f);
        setClickable(false);
        setOnClickListener(v -> close());

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(10));
        card.setClickable(true);
        card.setElevation(dp(16));

        headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(dp(4), dp(2), dp(4), dp(10));

        iconImg = new ImageView(context);
        iconImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        iLp.rightMargin = dp(10);
        headerRow.addView(iconImg, iLp);

        titleView = new TextView(context);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(14.5f);
        titleView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        headerRow.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        card.addView(headerRow);

        View div = new View(context);
        div.setBackgroundColor(Color.parseColor("#2AFFFFFF"));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1));
        dLp.bottomMargin = dp(6);
        card.addView(div, dLp);

        actionsBox = new LinearLayout(context);
        actionsBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(actionsBox);

        addView(card, new LayoutParams(dp(256), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START));
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F50C182D"), Color.parseColor("#F5050B16")});
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.argb(185, Color.red(accent), Color.green(accent), Color.blue(accent)));
        card.setBackground(bg);
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void showForItem(LauncherItem item, View sourceView, Rect srcRect,
                            boolean canMoveLeft, boolean canMoveRight,
                            int currentPage, int totalPages) {
        if (item == null) return;
        isOpen = true;
        setClickable(true);
        actionsBox.removeAllViews();

        titleView.setText(item.title);
        if (item.icon != null) {
            iconImg.setVisibility(VISIBLE);
            iconImg.setImageDrawable(item.icon);
        } else {
            iconImg.setVisibility(GONE);
        }

        // Row 1: 1-tap Move Left / Right chips
        if (canMoveLeft || canMoveRight) {
            LinearLayout shiftRow = new LinearLayout(getContext());
            shiftRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            srLp.bottomMargin = dp(6);

            TextView leftBtn = makeChip("◀  Left", canMoveLeft);
            leftBtn.setOnClickListener(v -> {
                if (!canMoveLeft) return;
                close();
                if (listener != null) listener.onMoveStep(item, -1);
            });
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            lLp.rightMargin = dp(6);
            shiftRow.addView(leftBtn, lLp);

            TextView rightBtn = makeChip("Right  ▶", canMoveRight);
            rightBtn.setOnClickListener(v -> {
                if (!canMoveRight) return;
                close();
                if (listener != null) listener.onMoveStep(item, +1);
            });
            shiftRow.addView(rightBtn, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            actionsBox.addView(shiftRow, srLp);
        }

        // Row 2: Instant 1-tap "Move to Page" chips (all pages, horizontally scrollable)
        if (totalPages > 1) {
            android.widget.HorizontalScrollView pScroll = new android.widget.HorizontalScrollView(getContext());
            pScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout pageRow = new LinearLayout(getContext());
            pageRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int p = 0; p < totalPages; p++) {
                final int targetP = p;
                boolean active = (p == currentPage);
                TextView pChip = makeChip(active ? "● P" + (p + 1) : "→ P" + (p + 1), !active);
                pChip.setPadding(dp(12), dp(8), dp(12), dp(8));
                pChip.setTextSize(10.8f);
                pChip.setOnClickListener(v -> {
                    if (active) return;
                    close();
                    if (listener != null) listener.onMoveToPage(item, targetP);
                });
                LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (p < totalPages - 1) pcLp.rightMargin = dp(5);
                pageRow.addView(pChip, pcLp);
            }
            pScroll.addView(pageRow, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            prLp.bottomMargin = dp(6);
            actionsBox.addView(pScroll, prLp);
        }

        // Drag / Rearrange Mode
        addActionRow("⇄  Move / Edit Home", Color.WHITE, () -> {
            if (listener != null) listener.onMoveDragMode(item, sourceView);
        });

        if (item.isFolder()) {
            addActionRow("✎  Open / Rename Folder", accent, () -> {
                if (listener != null) listener.onOpenFolder(item, srcRect);
            });
            addActionRow("✕  Remove Folder", Color.parseColor("#FF6B81"), () -> {
                if (listener != null) listener.onRemoveFromHome(item, sourceView);
            });
        } else {
            addActionRow("⚙  App Info / Settings", accent, () -> {
                if (listener != null) listener.onAppInfo(item);
            });
            addActionRow("✕  Remove from Home", Color.parseColor("#FFBC5C"), () -> {
                if (listener != null) listener.onRemoveFromHome(item, sourceView);
            });
            if (!item.isSystemApp) {
                addActionRow("🗑  Uninstall App", Color.parseColor("#FF5268"), () -> {
                    if (listener != null) listener.onUninstall(item);
                });
            }
        }

        // Smart positioning near the tapped icon without ever going off screen
        int sw = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int sh = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        int cardW = dp(248);
        int estH = dp(item.isFolder() ? 220 : (item.isSystemApp ? 250 : 295));

        int cx = (srcRect != null && !srcRect.isEmpty()) ? srcRect.centerX() : sw / 2;
        int topAnchor = (srcRect != null && !srcRect.isEmpty()) ? srcRect.top : sh / 2;
        int botAnchor = (srcRect != null && !srcRect.isEmpty()) ? srcRect.bottom : sh / 2;

        float x = Math.max(dp(14), Math.min(sw - cardW - dp(14), cx - cardW / 2f));
        float y;
        if (topAnchor - estH - dp(10) > dp(64)) {
            y = topAnchor - estH - dp(8);
        } else if (botAnchor + estH + dp(12) < sh - dp(96)) {
            y = botAnchor + dp(8);
        } else {
            y = Math.max(dp(72), (sh - estH) * 0.5f);
        }

        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        lp.leftMargin = (int) x;
        lp.topMargin = (int) y;
        card.setLayoutParams(lp);

        card.setPivotX(Math.max(0f, Math.min(cardW, cx - x)));
        card.setPivotY(topAnchor > y ? estH : 0f);
        card.animate().cancel();
        animate().cancel();

        setVisibility(VISIBLE);
        setAlpha(0f);
        card.setScaleX(0.76f);
        card.setScaleY(0.76f);
        card.setAlpha(0f);
        animate().alpha(1f).setDuration(180L).start();
        card.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(280L)
                .setInterpolator(new OvershootInterpolator(1.35f))
                .start();
    }

    public void close() {
        if (!isOpen && getVisibility() != VISIBLE) return;
        isOpen = false;
        setClickable(false);
        card.animate().cancel();
        animate().cancel();
        animate().alpha(0f).setDuration(150L).start();
        card.animate().scaleX(0.82f).scaleY(0.82f).alpha(0f)
                .setDuration(170L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (!isOpen) setVisibility(GONE);
                }).start();
    }

    private TextView makeChip(String text, boolean enabled) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(enabled ? Color.WHITE : Color.parseColor("#66FFFFFF"));
        tv.setTextSize(11.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setClickable(enabled);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(12));
        gd.setColor(enabled ? Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent)) : Color.parseColor("#18FFFFFF"));
        gd.setStroke(dp(1), enabled ? Color.argb(135, Color.red(accent), Color.green(accent), Color.blue(accent)) : Color.parseColor("#22FFFFFF"));
        tv.setBackground(gd);
        return tv;
    }

    private void addActionRow(String label, int textColor, Runnable action) {
        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(13.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        tv.setPadding(dp(12), dp(11), dp(12), dp(11));
        tv.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.parseColor("#16FFFFFF"));
        tv.setBackground(bg);
        tv.setOnClickListener(v -> {
            close();
            if (action != null) action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(5);
        actionsBox.addView(tv, lp);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
