package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextlauncher3d.model.LauncherItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Fluid origin-blooming App Drawer: blooms smoothly straight up from the Morph Dock
 * Orb/Search button and collapses cleanly back into that exact position!
 */
public class AppDrawerView extends FrameLayout {
    public interface DrawerListener {
        void onAppClicked(LauncherItem item, IconView sourceView);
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
    private final Rect originRect = new Rect();
    private DrawerListener listener;

    private int filterMode = FILTER_ALL;
    private boolean sortDesc = false;
    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#2979FF");
    private int iconShape = 0;
    private boolean populated = false;

    public AppDrawerView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#F0040915"));
        setVisibility(GONE);
        setAlpha(0f);
        setClickable(true);

        container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(14), dp(42), dp(14), dp(96));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setText("ALL APPS");
        titleView.setTextColor(accentColor);
        titleView.setTextSize(17f);
        titleView.setLetterSpacing(0.10f);
        titleView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        closeBtn = new TextView(context);
        closeBtn.setText("✕  CLOSE");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(11.5f);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setPadding(dp(14), dp(7), dp(14), dp(7));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);

        LinearLayout.LayoutParams hParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hParams.bottomMargin = dp(10);
        container.addView(header, hParams);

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
            tv.setClickable(true);
            tv.setOnClickListener(v -> {
                int direction = (idx >= filterMode) ? 1 : -1;
                if (idx == 3) {
                    sortDesc = !sortDesc;
                    filterChips[3].setText(sortDesc ? "Z → A" : "A → Z");
                    direction = sortDesc ? 1 : -1;
                } else {
                    if (filterMode == idx) return;
                    filterMode = idx;
                }
                styleChips();
                switchGridWith3DAnim(direction);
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
        boolean changed = (this.accentColor != accent || this.iconShape != shape);
        this.accentColor = accent;
        this.secondaryColor = secondary;
        this.iconShape = shape;
        titleView.setTextColor(accent);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.argb(60, Color.red(accent), Color.green(accent), Color.blue(accent)));
        btnBg.setCornerRadius(dp(18));
        btnBg.setStroke(dp(1), accent);
        closeBtn.setBackground(btnBg);

        GradientDrawable sb = new GradientDrawable();
        sb.setColor(Color.parseColor("#990A1628"));
        sb.setCornerRadius(dp(22));
        sb.setStroke(dp(1), Color.argb(135, Color.red(accent), Color.green(accent), Color.blue(accent)));
        searchBox.setBackground(sb);

        styleChips();
        if (changed) populated = false;
    }

    private void styleChips() {
        for (int i = 0; i < 4; i++) {
            boolean active = (i == filterMode) || (i == 3 && sortDesc);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(16));
            if (active) {
                gd.setColor(Color.argb(80, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
                gd.setStroke(dp(1), accentColor);
                filterChips[i].setTextColor(accentColor);
                filterChips[i].setTypeface(null, Typeface.BOLD);
            } else {
                gd.setColor(Color.parseColor("#44142238"));
                gd.setStroke(1, Color.parseColor("#44FFFFFF"));
                filterChips[i].setTextColor(Color.parseColor("#CCD8EEFF"));
                filterChips[i].setTypeface(null, Typeface.NORMAL);
            }
            filterChips[i].setBackground(gd);
        }
    }

    public void setDrawerListener(DrawerListener listener) { this.listener = listener; }
    public void setApps(List<LauncherItem> apps) { allApps.clear(); allApps.addAll(apps); populated = false; }

    private void switchGridWith3DAnim(int direction) {
        final String query = searchBox.getText() == null ? "" : searchBox.getText().toString();
        grid.animate().cancel();
        grid.setCameraDistance(Math.max(1800f, getWidth() * 2.4f));
        grid.setPivotX(grid.getWidth() * 0.5f);
        grid.setPivotY(dp(120));
        grid.animate()
                .rotationY(-direction * 58f)
                .scaleX(0.86f)
                .scaleY(0.86f)
                .alpha(0f)
                .setDuration(190L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    populateGrid(query);
                    grid.setRotationY(direction * 58f);
                    grid.setScaleX(0.86f);
                    grid.setScaleY(0.86f);
                    grid.setAlpha(0f);
                    grid.animate()
                            .rotationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(300L)
                            .setInterpolator(new DecelerateInterpolator(2.1f))
                            .start();
                    int maxStagger = Math.min(16, grid.getChildCount());
                    for (int i = 0; i < maxStagger; i++) {
                        android.view.View c = grid.getChildAt(i);
                        if (c instanceof IconView) ((IconView) c).playElasticPop(i * 18);
                    }
                })
                .start();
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
                if (listener != null) listener.onAppClicked(item, view);
            });
            view.setOnLongClickListener(v -> {
                if (listener != null) listener.onAddToHome(item);
                close();
                return true;
            });
            grid.addView(view, lp);
        }
        populated = true;
    }

    public void open(boolean focusSearch, Rect srcRect) {
        if (!populated) populateGrid("");
        else if (searchBox.getText() != null && searchBox.getText().length() > 0) searchBox.setText("");

        if (srcRect != null && !srcRect.isEmpty()) originRect.set(srcRect);
        else originRect.setEmpty();

        float px = getWidth() > 0 ? (originRect.isEmpty() ? getWidth() * 0.5f : originRect.exactCenterX()) : 0f;
        float py = getHeight() > 0 ? (originRect.isEmpty() ? getHeight() * 0.9f : originRect.exactCenterY()) : 0f;

        container.setPivotX(px);
        container.setPivotY(py);
        animate().cancel();
        container.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        container.setScaleX(0.32f);
        container.setScaleY(0.32f);
        container.setAlpha(0.25f);

        animate().alpha(1f).setDuration(300L).start();
        container.animate()
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(420L)
                .setInterpolator(new DecelerateInterpolator(2.2f))
                .start();

        if (focusSearch) searchBox.requestFocus();
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        float px = getWidth() > 0 ? (originRect.isEmpty() ? getWidth() * 0.5f : originRect.exactCenterX()) : 0f;
        float py = getHeight() > 0 ? (originRect.isEmpty() ? getHeight() * 0.9f : originRect.exactCenterY()) : 0f;

        container.setPivotX(px);
        container.setPivotY(py);
        animate().cancel();
        container.animate().cancel();
        animate().alpha(0f).setDuration(260L).start();
        container.animate()
                .scaleX(0.30f).scaleY(0.30f).alpha(0f)
                .setDuration(320L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    setVisibility(GONE);
                    if (listener != null) listener.onClosed();
                }).start();
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
