package com.nextlauncher3d.ui;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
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
 * Animated glassmorphic Widget Picker overlay with REAL visual previews for BOTH:
 * - Built-in Next Launcher 3D Widgets (live mini Clock HUD, RAM Monitor, Quick Controls)
 * - Installed Android System & App Widgets (API 31+ previewLayout, loadPreviewImage, and app icon fallback!)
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
        setBackgroundColor(Color.parseColor("#B5020610"));
        setVisibility(GONE);
        setAlpha(0f);
        setClickable(true);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(14), dp(14), dp(14));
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
        closeBtn.setTextSize(12.5f);
        closeBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);
        panel.addView(header);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, dp(6));
        scroll.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        int maxListH = (int) (getResources().getDisplayMetrics().heightPixels * 0.68f);
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, maxListH));

        int panelW = Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(364));
        LayoutParams pLp = new LayoutParams(panelW, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        addView(panel, pLp);
    }

    public void setListener(Listener l) { this.listener = l; }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        titleView.setTextColor(accentColor);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F40B1526"), Color.parseColor("#F4050A14")});
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public void open() {
        list.removeAllViews();

        // 1. Built-in widgets with REAL visual previews
        addSection("NEXT LAUNCHER 3D WIDGETS");

        ClockWidgetView clockPreview = new ClockWidgetView(getContext());
        clockPreview.applyTheme(accent, Color.parseColor("#2979FF"));
        clockPreview.setBatteryState(88, false);
        clockPreview.setTicking(false);
        addPreviewCard("Orbital Clock HUD", "4×2  •  3D clock, date & live battery ring", null, clockPreview, dp(104),
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_CLOCK); close(); });

        View ramPreview = null;
        try { ramPreview = BuiltInWidgets.createRamWidget(getContext(), accent); } catch (Exception ignored) {}
        addPreviewCard("Live RAM & Storage Monitor", "4×1  •  Real device memory & quick clean", null, ramPreview, dp(76),
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_RAM); close(); });

        View quickPreview = null;
        try { quickPreview = BuiltInWidgets.createQuickControlsWidget(getContext(), accent, () -> {}, () -> {}); } catch (Exception ignored) {}
        addPreviewCard("Quick System Controls", "4×1  •  Wi-Fi, Flashlight, Search & Settings", null, quickPreview, dp(72),
                () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_QUICK); close(); });

        // 2. Real installed Android App Widgets with real previewLayout / previewImage!
        addSection("PHONE & APP WIDGETS");
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(getContext());
            List<AppWidgetProviderInfo> providers = awm.getInstalledProviders();
            Collections.sort(providers, Comparator.comparing(p -> {
                CharSequence label = p.loadLabel(getContext().getPackageManager());
                return label == null ? "" : label.toString().toLowerCase();
            }));
            int densityDpi = getResources().getDisplayMetrics().densityDpi;
            for (AppWidgetProviderInfo info : providers) {
                CharSequence lbl = info.loadLabel(getContext().getPackageManager());
                String name = lbl == null ? info.provider.getShortClassName() : lbl.toString();
                int cols = Math.max(1, (info.minWidth + 30) / 70);
                int rows = Math.max(1, (info.minHeight + 30) / 70);
                String sub = cols + "×" + rows + "  •  " + info.provider.getPackageName();

                Drawable icon = null;
                try { icon = info.loadIcon(getContext(), densityDpi); } catch (Exception ignored) {}

                View previewView = buildSystemWidgetPreview(info, densityDpi, icon);
                addPreviewCard(name, sub, icon, previewView, dp(96), () -> {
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
        panel.setScaleX(0.84f);
        panel.setScaleY(0.84f);
        panel.setAlpha(0f);
        animate().alpha(1f).setDuration(240L).start();
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(340L).setInterpolator(new OvershootInterpolator(0.95f)).start();
    }

    private View buildSystemWidgetPreview(AppWidgetProviderInfo info, int densityDpi, Drawable fallbackIcon) {
        // 1. Try real Android previewImage drawable (supported across Android 3.0–15!)
        try {
            Drawable previewImg = info.loadPreviewImage(getContext(), densityDpi);
            if (previewImg != null) {
                ImageView iv = new ImageView(getContext());
                iv.setImageDrawable(previewImg);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setPadding(dp(6), dp(6), dp(6), dp(6));
                return iv;
            }
        } catch (Throwable ignored) {}

        // 2. Try Android 12+ (API 31) previewLayout if provided by app
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.previewLayout != 0) {
            try {
                Context pkgCtx = getContext().createPackageContext(
                        info.provider.getPackageName(), Context.CONTEXT_IGNORE_SECURITY);
                View inflated = LayoutInflater.from(pkgCtx).inflate(info.previewLayout, null, false);
                if (inflated != null) {
                    return inflated;
                }
            } catch (Throwable ignored) {}
        }

        // 3. Fallback: try initialLayout preview cleanly
        if (info.initialLayout != 0) {
            try {
                Drawable icon = info.loadIcon(getContext(), densityDpi);
                if (icon != null) fallbackIcon = icon;
            } catch (Throwable ignored) {}
        }

        // 4. Clean icon + label placeholder inside preview box
        if (fallbackIcon != null) {
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(fallbackIcon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setPadding(dp(18), dp(18), dp(18), dp(18));
            return iv;
        }
        return null;
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(200L).start();
        panel.animate().scaleX(0.84f).scaleY(0.84f).alpha(0f)
                .setDuration(240L).setInterpolator(new AccelerateDecelerateInterpolator())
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
        tv.setPadding(dp(4), dp(12), dp(4), dp(6));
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

    private void addPreviewCard(String title, String subtitle, Drawable icon,
                                View previewView, int previewHeightPx, Runnable onClick) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setClickable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#77122036"));
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)));
        card.setBackground(gd);

        // Header row: icon + title + subtitle + ADD button
        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        if (icon != null) {
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(28), dp(28));
            iLp.rightMargin = dp(9);
            top.addView(iv, iLp);
        }

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13.2f);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        textCol.addView(t);

        TextView s = new TextView(getContext());
        s.setText(subtitle);
        s.setTextColor(Color.parseColor("#95B2CE"));
        s.setTextSize(10.2f);
        s.setSingleLine(true);
        textCol.addView(s);
        top.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView add = new TextView(getContext());
        add.setText("+ ADD");
        add.setTextColor(accent);
        add.setTextSize(11.5f);
        add.setTypeface(null, Typeface.BOLD);
        add.setPadding(dp(8), dp(4), dp(4), dp(4));
        top.addView(add);
        card.addView(top);

        // Live / drawable preview container (non-interactive so tapping anywhere adds the widget!)
        if (previewView != null) {
            FrameLayout previewBox = new FrameLayout(getContext()) {
                @Override
                public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
                    return true;
                }
            };
            GradientDrawable pBg = new GradientDrawable();
            pBg.setColor(Color.parseColor("#55050B16"));
            pBg.setCornerRadius(dp(12));
            pBg.setStroke(dp(1), Color.parseColor("#22FFFFFF"));
            previewBox.setBackground(pBg);
            previewBox.setClipChildren(true);
            previewBox.setClickable(false);

            previewView.setClickable(false);
            previewView.setFocusable(false);
            previewBox.addView(previewView, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));

            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, previewHeightPx);
            pLp.topMargin = dp(8);
            card.addView(previewBox, pLp);
        }

        card.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        list.addView(card, lp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
