package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Futuristic glassmorphic quick control strip below the orbital clock widget:
 * Search • Torch • Wi-Fi • Sound FX • Themes
 */
public class QuickControlBar extends LinearLayout {
    public interface Listener {
        void onSearch();
        void onToggleTorch();
        void onWifiSettings();
        void onToggleSound();
        void onOpenThemes();
    }

    private final TextView btnSearch;
    private final TextView btnTorch;
    private final TextView btnWifi;
    private final TextView btnSound;
    private final TextView btnThemes;
    private Listener listener;

    public QuickControlBar(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setPadding(dp(8), dp(4), dp(8), dp(4));

        btnSearch = makeChip("⌕ Search");
        btnTorch = makeChip("⚡ Torch");
        btnWifi = makeChip("◉ Wi-Fi");
        btnSound = makeChip("♪ FX");
        btnThemes = makeChip("✦ Theme");

        btnSearch.setOnClickListener(v -> { if (listener != null) listener.onSearch(); });
        btnTorch.setOnClickListener(v -> { if (listener != null) listener.onToggleTorch(); });
        btnWifi.setOnClickListener(v -> { if (listener != null) listener.onWifiSettings(); });
        btnSound.setOnClickListener(v -> { if (listener != null) listener.onToggleSound(); });
        btnThemes.setOnClickListener(v -> { if (listener != null) listener.onOpenThemes(); });

        addChip(btnSearch, 1.25f);
        addChip(btnTorch, 1.0f);
        addChip(btnWifi, 1.0f);
        addChip(btnSound, 0.85f);
        addChip(btnThemes, 1.05f);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void applyTheme(int accentColor, boolean soundOn, boolean torchOn) {
        int border = Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        int bg = Color.argb(165, 8, 18, 34);
        int activeBg = Color.argb(80, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));

        styleChip(btnSearch, bg, border, Color.WHITE);
        styleChip(btnWifi, bg, border, Color.WHITE);
        styleChip(btnThemes, activeBg, accentColor, accentColor);
        styleChip(btnTorch, torchOn ? activeBg : bg, torchOn ? accentColor : border, torchOn ? accentColor : Color.WHITE);
        styleChip(btnSound, soundOn ? activeBg : bg, soundOn ? accentColor : border, soundOn ? accentColor : Color.parseColor("#88FFFFFF"));
        btnSound.setText(soundOn ? "♪ ON" : "♪ OFF");
    }

    private void styleChip(TextView tv, int fill, int stroke, int textColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(18));
        gd.setStroke(Math.max(2, dp(1)), stroke);
        tv.setBackground(gd);
        tv.setTextColor(textColor);
    }

    private TextView makeChip(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(dp(6), dp(7), dp(6), dp(7));
        return tv;
    }

    private void addChip(TextView tv, float weight) {
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, weight);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        addView(tv, lp);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
