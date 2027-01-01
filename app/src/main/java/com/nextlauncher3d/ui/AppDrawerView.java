package com.nextlauncher3d.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.theme.ThemeManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Upgraded App Drawer for "With App Drawer" mode:
 * - Recent Apps horizontal strip (persisted, auto-pruned on uninstall!)
 * - Custom Application Groups right inside the Drawer (+ Group, multi-select apps, rename/delete)
 * - 3D flip transitions between All / User / System / A→Z tabs
 * - Long-press any app → Add to Home / Add to Group / App Info / Uninstall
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
    private static final int MAX_RECENTS = 8;

    private static final class DrawerGroup {
        String name;
        final List<String> appIds = new ArrayList<>();
        boolean expanded = true;
        DrawerGroup(String name) { this.name = name; }
    }

    private final ThemeManager tm;
    private final LinearLayout container;
    private final TextView titleView;
    private final TextView addGroupBtn;
    private final TextView closeBtn;
    private final EditText searchBox;
    private final TextView[] filterChips = new TextView[4];
    private final LinearLayout recentsWrap;
    private final LinearLayout recentsRow;
    private final LinearLayout groupsBox;
    private final GridLayout grid;

    private final List<LauncherItem> allApps = new ArrayList<>();
    private final List<String> recentIds = new ArrayList<>();
    private final List<DrawerGroup> groups = new ArrayList<>();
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
        this.tm = new ThemeManager(context);
        loadRecents();
        loadGroups();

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
        titleView.setTextSize(16f);
        titleView.setLetterSpacing(0.08f);
        titleView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        addGroupBtn = new TextView(context);
        addGroupBtn.setText("＋ Group");
        addGroupBtn.setTextColor(accentColor);
        addGroupBtn.setTextSize(11f);
        addGroupBtn.setTypeface(null, Typeface.BOLD);
        addGroupBtn.setPadding(dp(11), dp(7), dp(11), dp(7));
        addGroupBtn.setClickable(true);
        addGroupBtn.setOnClickListener(v -> promptCreateGroup());
        LinearLayout.LayoutParams agLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        agLp.rightMargin = dp(8);
        header.addView(addGroupBtn, agLp);

        closeBtn = new TextView(context);
        closeBtn.setText("✕");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(13f);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setPadding(dp(13), dp(6), dp(13), dp(6));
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
        searchBox.setPadding(dp(18), dp(10), dp(18), dp(10));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateAll(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams sParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sParams.bottomMargin = dp(8);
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
        cParams.bottomMargin = dp(8);
        container.addView(chipsRow, cParams);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout scrollBody = new LinearLayout(context);
        scrollBody.setOrientation(LinearLayout.VERTICAL);

        // Recent Apps section
        recentsWrap = new LinearLayout(context);
        recentsWrap.setOrientation(LinearLayout.VERTICAL);
        recentsWrap.setVisibility(GONE);
        TextView recHdr = new TextView(context);
        recHdr.setText("RECENT APPS");
        recHdr.setTextColor(Color.parseColor("#9CC0E2"));
        recHdr.setTextSize(10.5f);
        recHdr.setLetterSpacing(0.10f);
        recHdr.setTypeface(null, Typeface.BOLD);
        recHdr.setPadding(dp(4), dp(2), dp(4), dp(4));
        recentsWrap.addView(recHdr);

        HorizontalScrollView recScroll = new HorizontalScrollView(context);
        recScroll.setHorizontalScrollBarEnabled(false);
        recentsRow = new LinearLayout(context);
        recentsRow.setOrientation(LinearLayout.HORIZONTAL);
        recScroll.addView(recentsRow);
        recentsWrap.addView(recScroll);

        LinearLayout.LayoutParams rwLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rwLp.bottomMargin = dp(10);
        scrollBody.addView(recentsWrap, rwLp);

        // Custom Drawer Groups section
        groupsBox = new LinearLayout(context);
        groupsBox.setOrientation(LinearLayout.VERTICAL);
        scrollBody.addView(groupsBox);

        grid = new GridLayout(context);
        grid.setColumnCount(4);
        scrollBody.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        scroll.addView(scrollBody, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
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
        addGroupBtn.setTextColor(accent);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.argb(60, Color.red(accent), Color.green(accent), Color.blue(accent)));
        btnBg.setCornerRadius(dp(18));
        btnBg.setStroke(dp(1), accent);
        closeBtn.setBackground(btnBg);

        GradientDrawable agBg = new GradientDrawable();
        agBg.setColor(Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)));
        agBg.setCornerRadius(dp(16));
        agBg.setStroke(dp(1), Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent)));
        addGroupBtn.setBackground(agBg);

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

    public void setApps(List<LauncherItem> apps) {
        allApps.clear();
        allApps.addAll(apps);
        pruneMissingIds();
        populated = false;
    }

    public void recordRecentApp(LauncherItem item) {
        if (item == null || item.isFolder() || item.id == null) return;
        recentIds.remove(item.id);
        recentIds.add(0, item.id);
        while (recentIds.size() > MAX_RECENTS) recentIds.remove(recentIds.size() - 1);
        saveRecents();
        populated = false;
    }

    private void pruneMissingIds() {
        Set<String> valid = new HashSet<>();
        for (LauncherItem it : allApps) valid.add(it.id);

        boolean recChanged = recentIds.removeIf(id -> !valid.contains(id));
        if (recChanged) saveRecents();

        boolean grpChanged = false;
        for (DrawerGroup g : groups) {
            if (g.appIds.removeIf(id -> !valid.contains(id))) grpChanged = true;
        }
        if (grpChanged) saveGroups();
    }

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
                    populateAll(query);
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
                })
                .start();
    }

    private void populateAll(String query) {
        String q = query.trim().toLowerCase();
        Map<String, LauncherItem> byId = new HashMap<>();
        for (LauncherItem it : allApps) byId.put(it.id, it);

        // 1. Recent Apps row (hidden during search)
        recentsRow.removeAllViews();
        if (q.isEmpty() && !recentIds.isEmpty()) {
            int added = 0;
            for (String id : recentIds) {
                LauncherItem it = byId.get(id);
                if (it == null) continue;
                IconView iv = new IconView(getContext(), it, true, iconShape, accentColor, secondaryColor);
                iv.setOnClickListener(v -> {
                    if (listener != null) listener.onAppClicked(it, iv);
                });
                iv.setOnLongClickListener(v -> { showAppActionsDialog(it); return true; });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(76), dp(92));
                rlp.rightMargin = dp(4);
                recentsRow.addView(iv, rlp);
                added++;
            }
            recentsWrap.setVisibility(added > 0 ? VISIBLE : GONE);
        } else {
            recentsWrap.setVisibility(GONE);
        }

        // 2. Custom Application Groups (hidden during search)
        groupsBox.removeAllViews();
        if (q.isEmpty() && !groups.isEmpty()) {
            for (DrawerGroup g : groups) {
                groupsBox.addView(buildGroupCard(g, byId));
            }
        }

        // 3. Main Filtered App Grid
        grid.removeAllViews();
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
                showAppActionsDialog(item);
                return true;
            });
            grid.addView(view, lp);
        }
        populated = true;
    }

    private View buildGroupCard(DrawerGroup g, Map<String, LauncherItem> byId) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#660E1B30"));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), Color.argb(110, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
        card.setBackground(bg);

        LinearLayout hdr = new LinearLayout(getContext());
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(getContext());
        title.setText((g.expanded ? "▾  " : "▸  ") + g.name + "  (" + g.appIds.size() + ")");
        title.setTextColor(accentColor);
        title.setTextSize(12.5f);
        title.setTypeface(null, Typeface.BOLD);
        title.setClickable(true);
        title.setOnClickListener(v -> {
            g.expanded = !g.expanded;
            saveGroups();
            populateAll("");
        });
        hdr.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView editBtn = new TextView(getContext());
        editBtn.setText("＋ Apps");
        editBtn.setTextColor(Color.WHITE);
        editBtn.setTextSize(10.5f);
        editBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        editBtn.setClickable(true);
        editBtn.setOnClickListener(v -> promptEditGroupApps(g));
        hdr.addView(editBtn);

        TextView delBtn = new TextView(getContext());
        delBtn.setText("🗑");
        delBtn.setTextColor(Color.parseColor("#FF6B81"));
        delBtn.setTextSize(12f);
        delBtn.setPadding(dp(8), dp(4), dp(4), dp(4));
        delBtn.setClickable(true);
        delBtn.setOnClickListener(v -> {
            groups.remove(g);
            saveGroups();
            populateAll("");
            Toast.makeText(getContext(), "Removed group: " + g.name, Toast.LENGTH_SHORT).show();
        });
        hdr.addView(delBtn);
        card.addView(hdr);

        if (g.expanded) {
            GridLayout gGrid = new GridLayout(getContext());
            gGrid.setColumnCount(4);
            int cellW = Math.max(dp(64), (getResources().getDisplayMetrics().widthPixels - dp(56)) / 4);
            int count = 0;
            for (String id : g.appIds) {
                LauncherItem it = byId.get(id);
                if (it == null) continue;
                IconView iv = new IconView(getContext(), it, true, iconShape, accentColor, secondaryColor);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                lp.height = dp(88);
                iv.setOnClickListener(v -> {
                    if (listener != null) listener.onAppClicked(it, iv);
                });
                iv.setOnLongClickListener(v -> {
                    g.appIds.remove(id);
                    saveGroups();
                    populateAll("");
                    Toast.makeText(getContext(), "Removed " + it.title + " from " + g.name, Toast.LENGTH_SHORT).show();
                    return true;
                });
                gGrid.addView(iv, lp);
                count++;
            }
            if (count == 0) {
                TextView empty = new TextView(getContext());
                empty.setText("Tap '＋ Apps' above to add apps to this group");
                empty.setTextColor(Color.parseColor("#88A8C8"));
                empty.setTextSize(11f);
                empty.setPadding(dp(4), dp(8), dp(4), dp(4));
                card.addView(empty);
            } else {
                card.addView(gGrid);
            }
        }

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);
        return card;
    }

    private void showAppActionsDialog(LauncherItem item) {
        String[] options = item.isSystemApp
                ? new String[]{"Add to Home Page", "Add to Drawer Group", "App Info / Settings"}
                : new String[]{"Add to Home Page", "Add to Drawer Group", "App Info / Settings", "Uninstall App"};
        try {
            new AlertDialog.Builder(getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle(item.title)
                    .setItems(options, (d, which) -> {
                        if (which == 0) {
                            if (listener != null) listener.onAddToHome(item);
                            close();
                        } else if (which == 1) {
                            promptAddAppToGroup(item);
                        } else if (which == 2) {
                            try {
                                getContext().startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + item.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            } catch (Exception ignored) {}
                        } else if (which == 3) {
                            try {
                                getContext().startActivity(new Intent(Intent.ACTION_DELETE,
                                        Uri.parse("package:" + item.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            } catch (Exception ignored) {}
                        }
                    })
                    .show();
        } catch (Exception e) {
            if (listener != null) listener.onAddToHome(item);
            close();
        }
    }

    private void promptCreateGroup() {
        final EditText input = new EditText(getContext());
        input.setHint("e.g. Games, Work, Social");
        input.setSingleLine(true);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.parseColor("#88A8C8"));
        input.setPadding(dp(18), dp(14), dp(18), dp(14));
        try {
            new AlertDialog.Builder(getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("New Drawer Group")
                    .setView(input)
                    .setPositiveButton("Create", (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) name = "Group " + (groups.size() + 1);
                        DrawerGroup g = new DrawerGroup(name);
                        groups.add(g);
                        saveGroups();
                        populateAll("");
                        promptEditGroupApps(g);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private void promptAddAppToGroup(LauncherItem item) {
        if (groups.isEmpty()) {
            promptCreateGroup();
            return;
        }
        String[] names = new String[groups.size() + 1];
        for (int i = 0; i < groups.size(); i++) names[i] = groups.get(i).name;
        names[groups.size()] = "＋ Create New Group…";
        try {
            new AlertDialog.Builder(getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Add " + item.title + " to Group")
                    .setItems(names, (d, which) -> {
                        if (which == groups.size()) {
                            promptCreateGroup();
                        } else {
                            DrawerGroup g = groups.get(which);
                            if (!g.appIds.contains(item.id)) g.appIds.add(item.id);
                            saveGroups();
                            populateAll("");
                            Toast.makeText(getContext(), "Added to " + g.name, Toast.LENGTH_SHORT).show();
                        }
                    })
                    .show();
        } catch (Exception ignored) {}
    }

    private void promptEditGroupApps(DrawerGroup g) {
        if (allApps.isEmpty()) return;
        String[] labels = new String[allApps.size()];
        boolean[] checked = new boolean[allApps.size()];
        for (int i = 0; i < allApps.size(); i++) {
            labels[i] = allApps.get(i).title;
            checked[i] = g.appIds.contains(allApps.get(i).id);
        }
        try {
            new AlertDialog.Builder(getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Select Apps for '" + g.name + "'")
                    .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                    .setPositiveButton("Save", (d, w) -> {
                        g.appIds.clear();
                        for (int i = 0; i < allApps.size(); i++) {
                            if (checked[i]) g.appIds.add(allApps.get(i).id);
                        }
                        saveGroups();
                        populateAll("");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private void saveRecents() {
        JSONArray arr = new JSONArray();
        for (String id : recentIds) arr.put(id);
        tm.setRecentAppsJson(arr.toString());
    }

    private void loadRecents() {
        recentIds.clear();
        String raw = tm.getRecentAppsJson();
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) recentIds.add(arr.optString(i));
        } catch (Exception ignored) {}
    }

    private void saveGroups() {
        try {
            JSONArray arr = new JSONArray();
            for (DrawerGroup g : groups) {
                JSONObject o = new JSONObject();
                o.put("name", g.name);
                o.put("exp", g.expanded);
                JSONArray ids = new JSONArray();
                for (String id : g.appIds) ids.put(id);
                o.put("ids", ids);
                arr.put(o);
            }
            tm.setDrawerGroupsJson(arr.toString());
        } catch (Exception ignored) {}
    }

    private void loadGroups() {
        groups.clear();
        String raw = tm.getDrawerGroupsJson();
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                DrawerGroup g = new DrawerGroup(o.optString("name", "Group"));
                g.expanded = o.optBoolean("exp", true);
                JSONArray ids = o.optJSONArray("ids");
                if (ids != null) {
                    for (int k = 0; k < ids.length(); k++) g.appIds.add(ids.optString(k));
                }
                groups.add(g);
            }
        } catch (Exception ignored) {}
    }

    public void open(boolean focusSearch, Rect srcRect) {
        if (!populated) populateAll("");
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
