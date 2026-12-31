package com.nextlauncher3d.ui;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Animated glassmorphic Widget Picker overlay listing BOTH:
 * - Built-in Next Launcher 3D Widgets (Orbital Clock, RAM Monitor, Quick Actions)
 * - ALL real installed Android System & App Widgets from AppWidgetManager!
 */
public class WidgetPickerOverlayView extends FrameLayout {
    public static final String BUILTIN_CLOCK = "builtin_clock";
    public static final String BUILTIN_RAM = "builtin_ram";
    public static final String BUILTIN_QUICK = "builtin_quick";

    public interface Listener {
        void onBuiltInSelected(String type);
        void onSystemWidgetSelected(AppWidgetProviderInfo info);
    }

    private final LinearLayout panel;
    private final LinearLayout list;
    private final TextView titleView;
    private Listener listener;
    private int accent = Color.parseColor("#00E5FF");

    public WidgetPickerOverlayView(Context context) {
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
        titleView.setText("ADD WIDGET");
        titleView.setTextSize(16f);
        titleView.setLetterSpacing(0.10f);
        titleView.setTypeface(null, Typeface.BOLD);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕ Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12f);
        closeBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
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
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(420)));

        LayoutParams pLp = new LayoutParams(dp(332), LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        addView(panel, pLp);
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

    public void open() {
        list.removeAllViews();

        // 1. Built-in widgets (always work instantly — long-press any widget to remove!)
        addSection("NEXT LAUNCHER 3D WIDGETS");
        addWidgetRow("Orbital Clock HUD", "3D clock, date & live battery ring (long-press to remove)", null,
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_CLOCK); close(); });
        addWidgetRow("Live RAM & Storage Monitor", "Shows real device memory, heap & quick clean", null,
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_RAM); close(); });
        addWidgetRow("Quick System Controls", "Wi-Fi, Flashlight Torch, Search & Settings bar", null,
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_QUICK); close(); });

        // 2. Real installed Android App Widgets
        addSection("PHONE & APP WIDGETS");
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(getContext());
            List<AppWidgetProviderInfo> providers = awm.getInstalledProviders();
            Collections.sort(providers, Comparator.comparing(p -> {
                CharSequence label = p.loadLabel(getContext().getPackageManager());
                return label == null ? "" : label.toString().toLowerCase();
            }));
            for (AppWidgetProviderInfo info : providers) {
                CharSequence lbl = info.loadLabel(getContext().getPackageManager());
                String name = lbl == null ? info.provider.getShortClassName() : lbl.toString();
                String sub = info.provider.getPackageName() + "  (" + Math.max(1, info.minWidth / 70) + "×" + Math.max(1, info.minHeight / 70) + ")";
                Drawable icon = null;
                try { icon = info.loadIcon(getContext(), getResources().getDisplayMetrics().densityDpi); }
                catch (Exception ignored) {}
                addWidgetRow(name, sub, icon, () -> {
                    if (listener != null) listener.onSystemWidgetSelected(info);
                    close();
                });
            }
            if (providers.isEmpty()) {
                addHint("No third-party widgets found on this device.");
            }
        } catch (Exception e) {
            addHint("Unable to list system widgets on this ROM.");
        }

        animate().cancel();
        panel.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        panel.setScaleX(0.78f);
        panel.setScaleY(0.78f);
        panel.setAlpha(0f);
        animate().alpha(1f).setDuration(260L).start();
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(380L).setInterpolator(new OvershootInterpolator(1.0f)).start();
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(220L).start();
        panel.animate().scaleX(0.80f).scaleY(0.80f).alpha(0f)
                .setDuration(260L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private void addSection(String title) {
        TextView tv = new TextView(getContext());
        tv.setText(title);
        tv.setTextColor(accent);
        tv.setTextSize(11f);
        tv.setLetterSpacing(0.08f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(4), dp(10), dp(4), dp(6));
        list.addView(tv);
    }

    private void addHint(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#88A8C8"));
        tv.setTextSize(12f);
        tv.setPadding(dp(8), dp(8), dp(8), dp(8));
        list.addView(tv);
    }

    private void addWidgetRow(String title, String subtitle, Drawable icon, Runnable onClick) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setClickable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#66122036"));
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
        row.setBackground(gd);

        if (icon != null) {
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(38), dp(38));
            iLp.rightMargin = dp(12);
            row.addView(iv, iLp);
        }

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13.5f);
        t.setTypeface(null, Typeface.BOLD);
        textCol.addView(t);

        TextView s = new TextView(getContext());
        s.setText(subtitle);
        s.setTextColor(Color.parseColor("#95B2CE"));
        s.setTextSize(11f);
        s.setSingleLine(true);
        textCol.addView(s);
        row.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView add = new TextView(getContext());
        add.setText("+ ADD");
        add.setTextColor(accent);
        add.setTextSize(11.5f);
        add.setTypeface(null, Typeface.BOLD);
        row.addView(add);

        row.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        list.addView(row, lp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
