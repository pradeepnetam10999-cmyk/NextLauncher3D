package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextlauncher3d.model.LauncherItem;

import java.util.List;

/**
 * Sleek animated picker overlay allowing the user to assign ANY installed app
 * (or restore the default built-in action) to any slot in the Dock!
 */
public class AppPickerOverlayView extends FrameLayout {
    public interface Listener {
        void onAppSelected(int slotIndex, LauncherItem item); // null => restore default
    }

    private final LinearLayout panel;
    private final TextView titleView;
    private final LinearLayout list;
    private int targetSlot = 0;
    private int accent = Color.parseColor("#00E5FF");
    private Listener listener;

    public AppPickerOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#AA020610"));
        setVisibility(GONE);
        setAlpha(0f);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setClickable(true);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setText("CUSTOMIZE DOCK SLOT");
        titleView.setTextSize(15f);
        titleView.setTypeface(null, Typeface.BOLD);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕ Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12f);
        closeBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);
        panel.addView(header);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, dp(4));
        scroll.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(390)));

        addView(panel, new LayoutParams(dp(320), LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    public void setListener(Listener l) { this.listener = l; }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        titleView.setTextColor(accentColor);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F20B1526"), Color.parseColor("#F2050A14")});
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public void open(int slotIndex, List<LauncherItem> apps) {
        this.targetSlot = slotIndex;
        titleView.setText("DOCK SLOT " + (slotIndex + 1) + "  •  CHOOSE APP");
        list.removeAllViews();

        // Option to restore default built-in slot action
        addRow("↺  Restore Default Action", "Home / Phone / Apps / Search / Settings", null, () -> {
            if (listener != null) listener.onAppSelected(targetSlot, null);
            close();
        });

        for (LauncherItem item : apps) {
            addRow(item.title, item.packageName, item.icon, () -> {
                if (listener != null) listener.onAppSelected(targetSlot, item);
                close();
            });
        }

        animate().cancel();
        panel.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        panel.setScaleX(0.76f);
        panel.setScaleY(0.76f);
        panel.setAlpha(0f);
        animate().alpha(1f).setDuration(240L).start();
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(360L).setInterpolator(new OvershootInterpolator(1.05f)).start();
    }

    private void addRow(String title, String sub, android.graphics.drawable.Drawable icon, Runnable onClick) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setClickable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#66122036"));
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), Color.argb(80, Color.red(accent), Color.green(accent), Color.blue(accent)));
        row.setBackground(gd);

        if (icon != null) {
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(34), dp(34));
            iLp.rightMargin = dp(12);
            row.addView(iv, iLp);
        }

        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13.5f);
        t.setTypeface(null, Typeface.BOLD);
        col.addView(t);

        TextView s = new TextView(getContext());
        s.setText(sub);
        s.setTextColor(Color.parseColor("#95B2CE"));
        s.setTextSize(10.5f);
        s.setSingleLine(true);
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        list.addView(row, lp);
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(200L).start();
        panel.animate().scaleX(0.78f).scaleY(0.78f).alpha(0f)
                .setDuration(240L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
