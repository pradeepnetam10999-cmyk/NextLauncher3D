package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextlauncher3d.model.LauncherItem;

import java.util.List;

/**
 * Full-screen visual Home Screen Page Preview Manager:
 * - Shows a miniature live preview card for EVERY Home Page (widgets + real app icons)
 * - 1-tap Jump to Page, 1-tap Set Default Home Page (🏠), 1-tap Delete Page (🗑)
 * - 1-tap + Add New Page button
 */
public class PageOverviewOverlayView extends FrameLayout {
    public interface Listener {
        void onJumpToPage(int pageIndex);
        void onSetDefaultPage(int pageIndex);
        void onDeletePage(int pageIndex);
        void onAddNewPage();
    }

    private final LinearLayout panel;
    private final TextView titleView;
    private final GridLayout grid;
    private int accent = Color.parseColor("#00E5FF");
    private Listener listener;
    private boolean isOpen = false;

    public PageOverviewOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#CC030814"));
        setVisibility(GONE);
        setAlpha(0f);
        setClickable(false);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setClickable(true);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setText("HOME PAGES");
        titleView.setTextSize(16f);
        titleView.setLetterSpacing(0.10f);
        titleView.setTypeface(null, Typeface.BOLD);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕  Done");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12.5f);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);
        panel.addView(header);

        TextView sub = new TextView(context);
        sub.setText("Tap a preview to open • Set Default Home (🏠) • Delete or Add pages");
        sub.setTextColor(Color.parseColor("#9BB7D4"));
        sub.setTextSize(11f);
        sub.setPadding(dp(2), dp(4), dp(2), dp(10));
        panel.addView(sub);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        grid = new GridLayout(context);
        grid.setColumnCount(2);
        scroll.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(420)));

        addView(panel, new LayoutParams(dp(340), LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        titleView.setTextColor(accentColor);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F50A1426"), Color.parseColor("#F5050A15")});
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void show(List<List<LauncherItem>> pages, int[] widgetCountsPerPage, boolean[] hasClockPerPage,
                     int currentPage, int defaultPage) {
        isOpen = true;
        setClickable(true);
        render(pages, widgetCountsPerPage, hasClockPerPage, currentPage, defaultPage);

        animate().cancel();
        panel.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        panel.setScaleX(0.80f);
        panel.setScaleY(0.80f);
        panel.setAlpha(0f);
        animate().alpha(1f).setDuration(220L).start();
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(300L).setInterpolator(new OvershootInterpolator(1.05f)).start();
    }

    public void refresh(List<List<LauncherItem>> pages, int[] widgetCountsPerPage, boolean[] hasClockPerPage,
                        int currentPage, int defaultPage) {
        if (isOpen) render(pages, widgetCountsPerPage, hasClockPerPage, currentPage, defaultPage);
    }

    private void render(List<List<LauncherItem>> pages, int[] widgetCountsPerPage, boolean[] hasClockPerPage,
                        int currentPage, int defaultPage) {
        grid.removeAllViews();
        int cardW = dp(146);
        int pageCount = pages.size();

        for (int p = 0; p < pageCount; p++) {
            final int pageIdx = p;
            boolean isDefault = (p == defaultPage);
            boolean isCurrent = (p == currentPage);
            List<LauncherItem> items = pages.get(p);
            int wCount = (widgetCountsPerPage != null && p < widgetCountsPerPage.length) ? widgetCountsPerPage[p] : 0;
            boolean hasClock = (hasClockPerPage != null && p < hasClockPerPage.length) && hasClockPerPage[p];

            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(8), dp(8), dp(8));
            card.setClickable(true);

            GradientDrawable cBg = new GradientDrawable();
            cBg.setColor(isDefault ? Color.argb(50, Color.red(accent), Color.green(accent), Color.blue(accent))
                    : Color.parseColor("#66122036"));
            cBg.setCornerRadius(dp(16));
            cBg.setStroke(dp(isDefault ? 2 : 1),
                    isDefault ? accent : (isCurrent ? Color.argb(170, 255, 255, 255) : Color.parseColor("#33FFFFFF")));
            card.setBackground(cBg);

            // Top badge row
            LinearLayout topRow = new LinearLayout(getContext());
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView pageLbl = new TextView(getContext());
            pageLbl.setText("Page " + (p + 1) + (isDefault ? "  🏠" : ""));
            pageLbl.setTextColor(isDefault ? accent : Color.WHITE);
            pageLbl.setTextSize(11.5f);
            pageLbl.setTypeface(null, Typeface.BOLD);
            topRow.addView(pageLbl, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            if (isCurrent) {
                TextView cur = new TextView(getContext());
                cur.setText("OPEN");
                cur.setTextColor(Color.parseColor("#B8D4F0"));
                cur.setTextSize(8.5f);
                cur.setTypeface(null, Typeface.BOLD);
                topRow.addView(cur);
            }
            card.addView(topRow);

            // Miniature visual preview box
            LinearLayout miniScreen = new LinearLayout(getContext());
            miniScreen.setOrientation(LinearLayout.VERTICAL);
            miniScreen.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            miniScreen.setPadding(dp(6), dp(8), dp(6), dp(6));
            GradientDrawable msBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.parseColor("#AA071222"), Color.parseColor("#CC030812")});
            msBg.setCornerRadius(dp(10));
            msBg.setStroke(dp(1), Color.parseColor("#28FFFFFF"));
            miniScreen.setBackground(msBg);

            if (hasClock) {
                View clockDot = new View(getContext());
                GradientDrawable cd = new GradientDrawable();
                cd.setShape(GradientDrawable.OVAL);
                cd.setColor(Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)));
                cd.setStroke(dp(1), accent);
                clockDot.setBackground(cd);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(34), dp(34));
                clp.bottomMargin = dp(5);
                miniScreen.addView(clockDot, clp);
            }
            int extraWidgets = hasClock ? Math.max(0, wCount - 1) : wCount;
            for (int w = 0; w < Math.min(2, extraWidgets); w++) {
                View bar = new View(getContext());
                GradientDrawable bd = new GradientDrawable();
                bd.setColor(Color.argb(70, 180, 220, 255));
                bd.setCornerRadius(dp(4));
                bar.setBackground(bd);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(10));
                blp.bottomMargin = dp(4);
                miniScreen.addView(bar, blp);
            }

            if (items.isEmpty() && wCount == 0) {
                TextView empty = new TextView(getContext());
                empty.setText("Clean Empty\nHome Page");
                empty.setTextColor(Color.parseColor("#88B4D8F8"));
                empty.setTextSize(10f);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(26), 0, 0);
                miniScreen.addView(empty);
            } else if (!items.isEmpty()) {
                GridLayout miniIcons = new GridLayout(getContext());
                miniIcons.setColumnCount(4);
                int showCount = Math.min(8, items.size());
                for (int i = 0; i < showCount; i++) {
                    LauncherItem it = items.get(i);
                    ImageView iv = new ImageView(getContext());
                    if (it.icon != null) iv.setImageDrawable(it.icon);
                    else iv.setBackgroundColor(accent);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    GridLayout.LayoutParams ilp = new GridLayout.LayoutParams();
                    ilp.width = dp(22);
                    ilp.height = dp(22);
                    ilp.setMargins(dp(2), dp(2), dp(2), dp(2));
                    miniIcons.addView(iv, ilp);
                }
                miniScreen.addView(miniIcons);
            }

            LinearLayout.LayoutParams msLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(108));
            msLp.topMargin = dp(6);
            msLp.bottomMargin = dp(7);
            card.addView(miniScreen, msLp);

            // Action row: Set Default + Delete
            LinearLayout btns = new LinearLayout(getContext());
            btns.setOrientation(LinearLayout.HORIZONTAL);

            TextView defBtn = new TextView(getContext());
            defBtn.setText(isDefault ? "★ Default" : "☆ Default");
            defBtn.setTextColor(isDefault ? Color.parseColor("#06101E") : accent);
            defBtn.setTextSize(9.8f);
            defBtn.setTypeface(null, Typeface.BOLD);
            defBtn.setGravity(Gravity.CENTER);
            defBtn.setPadding(dp(4), dp(6), dp(4), dp(6));
            GradientDrawable dbBg = new GradientDrawable();
            dbBg.setCornerRadius(dp(9));
            dbBg.setColor(isDefault ? accent : Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)));
            dbBg.setStroke(dp(1), accent);
            defBtn.setBackground(dbBg);
            defBtn.setOnClickListener(v -> {
                if (listener != null) listener.onSetDefaultPage(pageIdx);
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            dLp.rightMargin = dp(5);
            btns.addView(defBtn, dLp);

            boolean canDelete = (pageCount > 1);
            TextView delBtn = new TextView(getContext());
            delBtn.setText("🗑");
            delBtn.setTextColor(canDelete ? Color.parseColor("#FF6B81") : Color.parseColor("#44FFFFFF"));
            delBtn.setTextSize(11.5f);
            delBtn.setGravity(Gravity.CENTER);
            delBtn.setPadding(dp(8), dp(5), dp(8), dp(5));
            GradientDrawable dlBg = new GradientDrawable();
            dlBg.setCornerRadius(dp(9));
            dlBg.setColor(canDelete ? Color.parseColor("#33FF4060") : Color.parseColor("#18FFFFFF"));
            delBtn.setBackground(dlBg);
            delBtn.setOnClickListener(v -> {
                if (canDelete && listener != null) listener.onDeletePage(pageIdx);
            });
            btns.addView(delBtn);
            card.addView(btns);

            card.setOnClickListener(v -> {
                close();
                if (listener != null) listener.onJumpToPage(pageIdx);
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cardW;
            glp.setMargins(dp(4), dp(4), dp(4), dp(6));
            grid.addView(card, glp);
        }

        // "+ Add New Page" card
        LinearLayout addCard = new LinearLayout(getContext());
        addCard.setOrientation(LinearLayout.VERTICAL);
        addCard.setGravity(Gravity.CENTER);
        addCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        addCard.setClickable(true);
        GradientDrawable aBg = new GradientDrawable();
        aBg.setColor(Color.argb(35, Color.red(accent), Color.green(accent), Color.blue(accent)));
        aBg.setCornerRadius(dp(16));
        aBg.setStroke(dp(1), accent, dp(6), dp(4));
        addCard.setBackground(aBg);

        TextView plus = new TextView(getContext());
        plus.setText("＋");
        plus.setTextColor(accent);
        plus.setTextSize(32f);
        plus.setGravity(Gravity.CENTER);
        addCard.addView(plus);

        TextView addLbl = new TextView(getContext());
        addLbl.setText("Add New Page");
        addLbl.setTextColor(Color.WHITE);
        addLbl.setTextSize(12f);
        addLbl.setTypeface(null, Typeface.BOLD);
        addLbl.setGravity(Gravity.CENTER);
        addCard.addView(addLbl);

        addCard.setOnClickListener(v -> {
            if (listener != null) listener.onAddNewPage();
        });

        GridLayout.LayoutParams alp = new GridLayout.LayoutParams();
        alp.width = cardW;
        alp.height = dp(172);
        alp.setMargins(dp(4), dp(4), dp(4), dp(6));
        grid.addView(addCard, alp);
    }

    public void close() {
        if (!isOpen && getVisibility() != VISIBLE) return;
        isOpen = false;
        setClickable(false);
        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(180L).start();
        panel.animate().scaleX(0.82f).scaleY(0.82f).alpha(0f)
                .setDuration(200L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (!isOpen) setVisibility(GONE);
                }).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
