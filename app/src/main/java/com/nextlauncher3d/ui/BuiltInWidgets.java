package com.nextlauncher3d.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.perf.PerformanceEngine;

/**
 * Clean built-in Next Launcher 3D home screen widgets (1-tap add, long-press to remove):
 * - Live RAM & Cache Optimizer Widget
 * - Quick System Controls Widget (Wi-Fi, Torch, Search, Settings)
 */
public final class BuiltInWidgets {
    private BuiltInWidgets() {}

    public static View createRamWidget(Context ctx, int accent) {
        LinearLayout card = makeCard(ctx, accent);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("SYSTEM MEMORY");
        title.setTextColor(accent);
        title.setTextSize(10.5f);
        title.setLetterSpacing(0.1f);
        title.setTypeface(null, Typeface.BOLD);
        info.addView(title);

        TextView stats = new TextView(ctx);
        stats.setText(PerformanceEngine.get().getMemorySummary(ctx));
        stats.setTextColor(Color.WHITE);
        stats.setTextSize(10.5f);
        stats.setTypeface(Typeface.MONOSPACE);
        info.addView(stats);

        card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView boost = makePill(ctx, "⚡ Clean", accent);
        boost.setOnClickListener(v -> {
            PerformanceEngine.get().clearCaches();
            stats.setText(PerformanceEngine.get().getMemorySummary(ctx));
            Toast.makeText(ctx, "Memory & cache trimmed!", Toast.LENGTH_SHORT).show();
        });
        card.addView(boost);
        return card;
    }

    public static View createQuickControlsWidget(Context ctx, int accent, Runnable onSearch, Runnable onSettings) {
        LinearLayout card = makeCard(ctx, accent);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER);

        final boolean[] torchOn = {false};

        TextView wifi = makePill(ctx, "◉ Wi-Fi", accent);
        wifi.setOnClickListener(v -> {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ctx.startActivity(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
                } else {
                    ctx.startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
                }
            } catch (Exception e) { Toast.makeText(ctx, "Wi-Fi unavailable", Toast.LENGTH_SHORT).show(); }
        });

        TextView torch = makePill(ctx, "⚡ Torch", accent);
        torch.setOnClickListener(v -> {
            try {
                CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                if (cm == null) return;
                for (String id : cm.getCameraIdList()) {
                    if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                        torchOn[0] = !torchOn[0];
                        cm.setTorchMode(id, torchOn[0]);
                        torch.setText(torchOn[0] ? "⚡ ON" : "⚡ Torch");
                        return;
                    }
                }
            } catch (Exception e) { Toast.makeText(ctx, "Flashlight unavailable", Toast.LENGTH_SHORT).show(); }
        });

        TextView search = makePill(ctx, "⌕ Search", accent);
        search.setOnClickListener(v -> { if (onSearch != null) onSearch.run(); });

        TextView settings = makePill(ctx, "⚙ Settings", accent);
        settings.setOnClickListener(v -> { if (onSettings != null) onSettings.run(); });

        TextView[] items = {wifi, torch, search, settings};
        for (int i = 0; i < items.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < items.length - 1) lp.rightMargin = dp(ctx, 6);
            card.addView(items[i], lp);
        }
        return card;
    }

    private static LinearLayout makeCard(Context ctx, int accent) {
        LinearLayout card = new LinearLayout(ctx);
        int p = dp(ctx, 12);
        card.setPadding(p, p, p, p);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#C80A1526"));
        gd.setCornerRadius(dp(ctx, 20));
        gd.setStroke(dp(ctx, 1), Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)));
        card.setBackground(gd);
        return card;
    }

    private static TextView makePill(Context ctx, String text, int accent) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(accent);
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 8), dp(ctx, 9), dp(ctx, 8), dp(ctx, 9));
        tv.setClickable(true);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent)));
        gd.setCornerRadius(dp(ctx, 14));
        gd.setStroke(dp(ctx, 1), Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)));
        tv.setBackground(gd);
        return tv;
    }

    private static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density);
    }
}
