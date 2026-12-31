package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.animation.Animation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextlauncher3d.animations.ClickIconAnim;
import com.nextlauncher3d.animations.JellyShakeAnimation;
import com.nextlauncher3d.animations.QuickInOutAnimation;
import com.nextlauncher3d.model.LauncherItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Categorized Smart App Drawer animated via {@link QuickInOutAnimation}:
 * - Filter chips: All • User • System • A-Z • Z-A
 * - Live search box + app count badge
 * - Long-press to add app to Home Screen
 */
public class AppDrawerView extends FrameLayout {
    public interface DrawerListener {
        void onAppLaunched(LauncherItem item);
        void onAddToHome(LauncherItem item);
        void onClosed();
    }

    private static final int FILTER_ALL = 0;
    private static final int FILTER_USER = 1;
    private static final int FILTER_SYSTEM = 2;

    private final LinearLayout container;
    private final TextView titleView;
    private final TextView closeBtn;
    private final EditText searchBox;
    private final TextView[] filterChips = new TextView[4];
    private final GridLayout grid;
    private final List<LauncherItem> allApps = new ArrayList<>();
    private DrawerListener listener;

    private int filterMode = FILTER_ALL;
    private boolean sortDesc = false;
    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#2979FF");
    private int iconShape = 0;

    public AppDrawerView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#EE040915"));
        setVisibility(GONE);
        setClickable(true);

        container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(14), dp(42), dp(14), dp(18));

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setText("ALL APPS");
        titleView.setTextColor(accentColor);
        titleView.setTextSize(17f);
        titleView.setLetterSpacing(0.12f);
        titleView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        closeBtn = new TextView(context);
        closeBtn.setText("CLOSE");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12f);
        closeBtn.setPadding(dp(16), dp(7), dp(16), dp(7));
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);

        LinearLayout.LayoutParams hParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hParams.bottomMargin = dp(10);
        container.addView(header, hParams);

        // Search
        searchBox = new EditText(context);
        searchBox.setHint("Search apps…");
        searchBox.setHintTextColor(Color.parseColor("#88A8C8"));
        searchBox.setTextColor(Color.WHITE);
        searchBox.setSingleLine(true);
        searchBox.setPadding(dp(18), dp(11), dp(18), dp(11));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateGrid(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams sParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sParams.bottomMargin = dp(10);
        container.addView(searchBox, sParams);

        // Category / Sort chips
        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"All", "User", "System", "A → Z"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = new TextView(context);
            tv.setText(labels[i]);
            tv.setTextSize(11.5f);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(8), dp(7), dp(8), dp(7));
            tv.setOnClickListener(v -> {
                if (idx == 3) {
                    sortDesc = !sortDesc;
                    filterChips[3].setText(sortDesc ? "Z → A" : "A → Z");
                } else {
                    filterMode = idx;
                }
                styleChips();
                populateGrid(searchBox.getText() == null ? "" : searchBox.getText().toString());
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = dp(6);
            chipsRow.addView(tv, lp);
            filterChips[i] = tv;
        }
        LinearLayout.LayoutParams cParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cParams.bottomMargin = dp(10);
        container.addView(chipsRow, cParams);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        grid = new GridLayout(context);
        grid.setColumnCount(4);
        scroll.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        container.addView(scroll, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));

        addView(container, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        styleChips();
    }

    public void applyTheme(int accent, int secondary, int shape) {
        this.accentColor = accent;
        this.secondaryColor = secondary;
        this.iconShape = shape;
        titleView.setTextColor(accent);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)));
        btnBg.setCornerRadius(dp(18));
        btnBg.setStroke(Math.max(2, dp(1)), accent);
        closeBtn.setBackground(btnBg);

        GradientDrawable sb = new GradientDrawable();
        sb.setColor(Color.parseColor("#880A1628"));
        sb.setCornerRadius(dp(22));
        sb.setStroke(Math.max(2, dp(1)), Color.argb(135, Color.red(accent), Color.green(accent), Color.blue(accent)));
        searchBox.setBackground(sb);

        styleChips();
        if (getVisibility() == VISIBLE) {
            populateGrid(searchBox.getText() == null ? "" : searchBox.getText().toString());
        }
    }

    private void styleChips() {
        for (int i = 0; i < 4; i++) {
            boolean active = (i == filterMode) || (i == 3 && sortDesc);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(16));
            if (active) {
                gd.setColor(Color.argb(80, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
                gd.setStroke(Math.max(2, dp(1)), accentColor);
                filterChips[i].setTextColor(accentColor);
                filterChips[i].setTypeface(null, Typeface.BOLD);
            } else {
                gd.setColor(Color.parseColor("#44142238"));
                gd.setStroke(Math.max(1, dp(1)), Color.parseColor("#44FFFFFF"));
                filterChips[i].setTextColor(Color.parseColor("#CCD8EEFF"));
                filterChips[i].setTypeface(null, Typeface.NORMAL);
            }
            filterChips[i].setBackground(gd);
        }
    }

    public void setDrawerListener(DrawerListener listener) {
        this.listener = listener;
    }

    public void setApps(List<LauncherItem> apps) {
        allApps.clear();
        allApps.addAll(apps);
        populateGrid(searchBox.getText() == null ? "" : searchBox.getText().toString());
    }

    private void populateGrid(String query) {
        grid.removeAllViews();
        String q = query.trim().toLowerCase();
        List<LauncherItem> filtered = new ArrayList<>();
        for (LauncherItem item : allApps) {
            if (filterMode == FILTER_USER && item.isSystemApp) continue;
            if (filterMode == FILTER_SYSTEM && !item.isSystemApp) continue;
            if (!q.isEmpty() && !item.title.toLowerCase().contains(q)) continue;
            filtered.add(item);
        }
        Comparator<LauncherItem> cmp = Comparator.comparing(a -> a.title.toLowerCase());
        if (sortDesc) cmp = cmp.reversed();
        Collections.sort(filtered, cmp);

        titleView.setText("ALL APPS  •  " + filtered.size());

        int cellW = Math.max(dp(72), (getResources().getDisplayMetrics().widthPixels - dp(32)) / 4);
        for (LauncherItem item : filtered) {
            IconView view = new IconView(getContext(), item, true, iconShape, accentColor, secondaryColor);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellW;
            lp.height = dp(96);
            lp.bottomMargin = dp(8);
            view.setOnClickListener(v -> {
                view.playJellyShake(JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);
                view.startAnimation(new ClickIconAnim(view));
                postDelayed(() -> {
                    close();
                    if (listener != null) listener.onAppLaunched(item);
                }, 150L);
            });
            view.setOnLongClickListener(v -> {
                if (listener != null) listener.onAddToHome(item);
                close();
                return true;
            });
            grid.addView(view, lp);
        }
    }

    public void open(boolean focusSearch) {
        searchBox.setText("");
        populateGrid("");
        setVisibility(VISIBLE);
        setAlpha(1f);
        container.setAlpha(1f);
        container.startAnimation(new QuickInOutAnimation(container, true, 280L));
        if (focusSearch) searchBox.requestFocus();
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        QuickInOutAnimation out = new QuickInOutAnimation(container, false, 230L);
        out.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                container.clearAnimation();
                setVisibility(GONE);
                if (listener != null) listener.onClosed();
            }
        });
        container.startAnimation(out);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
