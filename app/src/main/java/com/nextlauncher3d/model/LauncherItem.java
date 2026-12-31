package com.nextlauncher3d.model;

import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an item on the 3D Workspace, Dock, Folder, or App Drawer.
 * Supports single apps and folders (and easy multi-gather stacks).
 */
public class LauncherItem {
    public static final int TYPE_APP = 0;
    public static final int TYPE_FOLDER = 1;

    public final String id;
    public int type;
    public String title;
    public String packageName;
    public String activityName;
    public Drawable icon;
    public boolean isSystemApp;

    // Workspace placement
    public int page;
    public int slot;

    // Folder children
    public final List<LauncherItem> children = new ArrayList<>();

    public LauncherItem(String id, String title, String packageName, String activityName,
                        Drawable icon, boolean isSystemApp) {
        this.id = id;
        this.type = TYPE_APP;
        this.title = title;
        this.packageName = packageName;
        this.activityName = activityName;
        this.icon = icon;
        this.isSystemApp = isSystemApp;
    }

    public static LauncherItem createFolder(String id, String title, int page, int slot, List<LauncherItem> items) {
        LauncherItem folder = new LauncherItem(id, title, "", "", null, false);
        folder.type = TYPE_FOLDER;
        folder.page = page;
        folder.slot = slot;
        folder.children.addAll(items);
        return folder;
    }

    public boolean isFolder() {
        return type == TYPE_FOLDER;
    }
}
