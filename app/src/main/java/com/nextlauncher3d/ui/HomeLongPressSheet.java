package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Clean minimal action sheet shown on Home Screen long-press:
 * + Add Widget • Wallpaper • Launcher Settings
 */
public class HomeLongPressSheet extends FrameLayout {
    public interface Listener {
        void onPages();
        void onAddWidget();
        void onWallpaper();
        void onSettings();
    }

    private final LinearLayout row;
    private Listener listener;
    private final TextView[] buttons = new TextView[4];

    public HomeLongPressSheet(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#6602060E"));
        setVisibility(GONE);
        setAlpha(0f);
        setOnClickListener(v -> close());

        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(10), dp(12), dp(10), dp(12));
        row.setClickable(true);

        String[] labels = {"⊞\nPages", "＋\nWidgets", "◈\nWallpaper", "⚙\nSettings"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = new TextView(context);
            tv.setText(labels[i]);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(11.2f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(6), dp(10), dp(6), dp(10));
            tv.setClickable(true);
            tv.setOnClickListener(v -> {
                close();
                if (listener == null) return;
                if (idx == 0) listener.onPages();
                else if (idx == 1) listener.onAddWidget();
                else if (idx == 2) listener.onWallpaper();
                else listener.onSettings();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = dp(6);
            row.addView(tv, lp);
            buttons[i] = tv;
        }

        LayoutParams rLp = new LayoutParams(dp(344), LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        rLp.bottomMargin = dp(112);
        addView(row, rLp);
    }

    public void setListener(Listener l) { this.listener = l; }

    public void applyTheme(int accent) {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F00C182D"), Color.parseColor("#F0060C18")});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.argb(170, Color.red(accent), Color.green(accent), Color.blue(accent)));
        row.setBackground(bg);

        for (TextView tv : buttons) {
            GradientDrawable b = new GradientDrawable();
            b.setColor(Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent)));
            b.setCornerRadius(dp(14));
            b.setStroke(dp(1), Color.argb(130, Color.red(accent), Color.green(accent), Color.blue(accent)));
            tv.setBackground(b);
            tv.setTextColor(accent);
        }
    }

    public void open() {
        animate().cancel();
        row.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        row.setTranslationY(dp(48));
        row.setScaleX(0.85f);
        row.setScaleY(0.85f);
        animate().alpha(1f).setDuration(220L).start();
        row.animate().translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(360L).setInterpolator(new OvershootInterpolator(1.2f)).start();
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        row.animate().cancel();
        animate().alpha(0f).setDuration(180L).start();
        row.animate().translationY(dp(42)).scaleX(0.85f).scaleY(0.85f)
                .setDuration(220L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
