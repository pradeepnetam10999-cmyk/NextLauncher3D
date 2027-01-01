package com.nextlauncher3d.model;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Queries installed apps via {@link PackageManager} and persists custom workspace
 * layouts (pages, icon order, folders, custom folder names) as JSON in SharedPreferences.
 */
public class AppRepository {
    private static final String PREFS = "next_launcher_3d_layout_v9";
    private static final String KEY_LAYOUT_JSON = "workspace_layout_json";

    private final Context context;
    private final SharedPreferences prefs;

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<LauncherItem> loadInstalledApps() {
        PackageManager pm = context.getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        List<LauncherItem> items = new ArrayList<>();
        String myPkg = context.getPackageName();

        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (myPkg.equals(pkg)) continue;
            String cls = info.activityInfo.name;
            String label = info.loadLabel(pm).toString();
            Drawable icon;
            try {
                icon = info.loadIcon(pm);
            } catch (Exception e) {
                icon = context.getApplicationInfo().loadIcon(pm);
            }
            boolean isSystem = (info.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            String id = pkg + "/" + cls;
            items.add(new LauncherItem(id, label, pkg, cls, icon, isSystem));
        }

        Collections.sort(items, Comparator.comparing(a -> a.title.toLowerCase()));
        return items;
    }

    public List<LauncherItem> pickDockApps(List<LauncherItem> allApps) {
        String[][] groups = {
                {"dialer", "phone", "telecom"},
                {"mms", "messaging", "messages", "sms"},
                {"chrome", "browser", "firefox", "edge"},
                {"camera", "settings"}
        };
        List<LauncherItem> dock = new ArrayList<>();
        Map<String, Boolean> used = new HashMap<>();

        for (String[] keywords : groups) {
            for (LauncherItem item : allApps) {
                if (used.containsKey(item.id)) continue;
                String lower = (item.packageName + " " + item.title).toLowerCase();
                for (String k : keywords) {
                    if (lower.contains(k)) {
                        dock.add(item);
                        used.put(item.id, true);
                        break;
                    }
                }
                if (dock.size() > used.size()) break;
                if (used.containsKey(item.id)) break;
            }
        }
        for (LauncherItem item : allApps) {
            if (dock.size() >= 4) break;
            if (!used.containsKey(item.id)) {
                dock.add(item);
                used.put(item.id, true);
            }
        }
        return dock;
    }

    public void saveWorkspaceLayout(List<List<LauncherItem>> pages) {
        try {
            JSONArray pagesArr = new JSONArray();
            for (List<LauncherItem> page : pages) {
                JSONArray pArr = new JSONArray();
                for (LauncherItem item : page) {
                    JSONObject obj = new JSONObject();
                    obj.put("id", item.id);
                    obj.put("type", item.type);
                    obj.put("title", item.title);
                    if (item.isFolder()) {
                        JSONArray kids = new JSONArray();
                        for (LauncherItem k : item.children) {
                            kids.put(k.id);
                        }
                        obj.put("children", kids);
                    }
                    pArr.put(obj);
                }
                pagesArr.put(pArr);
            }
            prefs.edit().putString(KEY_LAYOUT_JSON, pagesArr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public List<List<LauncherItem>> loadWorkspaceLayout(List<LauncherItem> allApps) {
        String raw = prefs.getString(KEY_LAYOUT_JSON, null);
        if (raw == null || raw.isEmpty()) return null;

        Map<String, LauncherItem> lookup = new HashMap<>();
        for (LauncherItem item : allApps) {
            lookup.put(item.id, item);
        }

        try {
            JSONArray pagesArr = new JSONArray(raw);
            List<List<LauncherItem>> result = new ArrayList<>();
            for (int p = 0; p < pagesArr.length(); p++) {
                JSONArray pArr = pagesArr.getJSONArray(p);
                List<LauncherItem> page = new ArrayList<>();
                for (int i = 0; i < pArr.length(); i++) {
                    JSONObject obj = pArr.getJSONObject(i);
                    int type = obj.optInt("type", LauncherItem.TYPE_APP);
                    if (type == LauncherItem.TYPE_FOLDER) {
                        JSONArray kidsArr = obj.optJSONArray("children");
                        List<LauncherItem> kids = new ArrayList<>();
                        if (kidsArr != null) {
                            for (int k = 0; k < kidsArr.length(); k++) {
                                LauncherItem found = lookup.get(kidsArr.optString(k));
                                if (found != null) kids.add(found);
                            }
                        }
                        if (!kids.isEmpty()) {
                            page.add(LauncherItem.createFolder(
                                    obj.optString("id", "folder_" + p + "_" + i),
                                    obj.optString("title", "Folder"),
                                    p, i, kids));
                        }
                    } else {
                        LauncherItem found = lookup.get(obj.optString("id"));
                        if (found != null) page.add(found);
                    }
                }
                result.add(page);
            }
            return result.isEmpty() ? null : result;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Organizes all installed apps into neat category folders for "No App Drawer" mode:
     * Page 1 stays completely empty (clean default Home), and Page 2+ holds smart folders!
     */
    public List<List<LauncherItem>> buildSmartGroupedPages(List<LauncherItem> allApps) {
        Map<String, List<LauncherItem>> buckets = new java.util.LinkedHashMap<>();
        buckets.put("Google", new ArrayList<>());
        buckets.put("Social & Chat", new ArrayList<>());
        buckets.put("Media & Fun", new ArrayList<>());
        buckets.put("Shopping & Pay", new ArrayList<>());
        buckets.put("Tools & Work", new ArrayList<>());
        buckets.put("System", new ArrayList<>());
        List<LauncherItem> singles = new ArrayList<>();

        for (LauncherItem app : allApps) {
            String k = (app.packageName + " " + app.title).toLowerCase();
            if (k.contains("com.google.") || k.contains("gmail") || k.contains("chrome") || k.contains("maps") || k.contains("drive")) {
                buckets.get("Google").add(app);
            } else if (k.contains("whatsapp") || k.contains("instagram") || k.contains("facebook") || k.contains("telegram")
                    || k.contains("snapchat") || k.contains("twitter") || k.contains("x.") || k.contains("messenger")
                    || k.contains("discord") || k.contains("chat") || k.contains("linkedin")) {
                buckets.get("Social & Chat").add(app);
            } else if (k.contains("youtube") || k.contains("netflix") || k.contains("spotify") || k.contains("music")
                    || k.contains("video") || k.contains("player") || k.contains("gallery") || k.contains("photos")
                    || k.contains("camera") || k.contains("hotstar") || k.contains("prime")) {
                buckets.get("Media & Fun").add(app);
            } else if (k.contains("paytm") || k.contains("phonepe") || k.contains("gpay") || k.contains("amazon")
                    || k.contains("flipkart") || k.contains("myntra") || k.contains("swiggy") || k.contains("zomato")
                    || k.contains("bank") || k.contains("upi") || k.contains("wallet")) {
                buckets.get("Shopping & Pay").add(app);
            } else if (k.contains("calc") || k.contains("clock") || k.contains("calendar") || k.contains("note")
                    || k.contains("file") || k.contains("pdf") || k.contains("office") || k.contains("doc")
                    || k.contains("scan") || k.contains("recorder") || k.contains("translate")) {
                buckets.get("Tools & Work").add(app);
            } else if (app.isSystemApp) {
                buckets.get("System").add(app);
            } else {
                singles.add(app);
            }
        }

        List<LauncherItem> combined = new ArrayList<>();
        int fIdx = 0;
        for (Map.Entry<String, List<LauncherItem>> e : buckets.entrySet()) {
            List<LauncherItem> list = e.getValue();
            if (list.isEmpty()) continue;
            if (list.size() == 1) {
                combined.add(list.get(0));
            } else {
                combined.add(LauncherItem.createFolder(
                        "grp_" + fIdx + "_" + e.getKey().replaceAll("\\W+", ""),
                        e.getKey(), 1, fIdx, new ArrayList<>(list)));
                fIdx++;
            }
        }
        combined.addAll(singles);

        List<List<LauncherItem>> result = new ArrayList<>();
        result.add(new ArrayList<>()); // Page 1: clean empty default Home!
        if (combined.isEmpty()) {
            result.add(new ArrayList<>());
            return result;
        }
        int idx = 0;
        while (idx < combined.size()) {
            List<LauncherItem> page = new ArrayList<>();
            int max = (result.size() == 1) ? 8 : 12; // Room for Clock HUD on Page 2
            while (page.size() < max && idx < combined.size()) {
                page.add(combined.get(idx++));
            }
            result.add(page);
        }
        return result;
    }

    public void clearSavedLayout() {
        prefs.edit().remove(KEY_LAYOUT_JSON).apply();
    }
}
