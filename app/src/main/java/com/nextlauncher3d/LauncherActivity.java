package com.nextlauncher3d;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.animations.ShakeAnim;
import com.nextlauncher3d.audio.SoundFXManager;
import com.nextlauncher3d.model.AppRepository;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.AppDrawerView;
import com.nextlauncher3d.ui.AppLaunchOverlayView;
import com.nextlauncher3d.ui.ClockWidgetView;
import com.nextlauncher3d.ui.FolderOverlayView;
import com.nextlauncher3d.ui.IconView;
import com.nextlauncher3d.ui.LiveSceneView;
import com.nextlauncher3d.ui.MorphDockView;
import com.nextlauncher3d.ui.PageIndicatorView;
import com.nextlauncher3d.ui.WallpaperBackdropView;
import com.nextlauncher3d.ui.WorkspacePagerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Next Launcher 3D v3.0 ("Fluid Engine"):
 * - Clean, zero-clutter Home Screen with ONE dedicated Settings button inside Morph Dock -> SettingsActivity
 * - Zero software layers & zero SurfaceView punch-through: 100% GPU hardware-accelerated RenderThread UI
 * - Complete user-selectable App Opening & Closing animations (expands from icon & collapses back on resume!)
 * - Silky Parallax Card, 3D Cube, Carousel, Cylinder, Depth Flip, and Flat page transitions
 * - Reliable single-source touch handling: every single button & icon responds instantaneously
 */
public class LauncherActivity extends Activity implements SensorEventListener {
    private static final int REQ_SETTINGS = 3001;
    private static final int COLS = 4;
    private static final int PAGE0_APP_SLOTS = 8;
    private static final int PAGE_N_APP_SLOTS = 16;

    private ThemeManager tm;
    private SoundFXManager sfx;
    private AppRepository repo;
    private SensorManager sensorManager;
    private Sensor accelSensor;

    private WallpaperBackdropView wallpaperView;
    private LiveSceneView liveSceneView;
    private WorkspacePagerView pager;
    private PageIndicatorView indicator;
    private MorphDockView morphDock;
    private ClockWidgetView clockWidget;
    private LinearLayout dropZone;
    private TextView editDoneBtn;
    private FolderOverlayView folderOverlay;
    private AppDrawerView appDrawer;
    private AppLaunchOverlayView launchOverlay;

    private final List<LauncherItem> allApps = new ArrayList<>();
    private final List<List<LauncherItem>> pages = new ArrayList<>();
    private final List<IconView> activeWorkspaceIcons = new ArrayList<>();

    private boolean isEditMode = false;
    private boolean isLaunchingApp = false;
    private int batteryPct = 100;
    private boolean isCharging = false;

    private IconView draggedView = null;
    private LauncherItem draggedItem = null;
    private int draggedFromPage = -1;
    private int draggedFromSlot = -1;
    private float smoothTiltX = 0f, smoothTiltY = 0f;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (level >= 0 && scale > 0) {
                batteryPct = Math.round(level * 100f / scale);
                isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
                if (clockWidget != null) clockWidget.setBatteryState(batteryPct, isCharging);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureEdgeToEdgeWindow();

        tm = new ThemeManager(this);
        sfx = new SoundFXManager(this, tm);
        repo = new AppRepository(this);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#040914"));
        root.setClipChildren(false);

        // Layer 1: RGB_565 cached HD wallpaper
        wallpaperView = new WallpaperBackdropView(this);
        root.addView(wallpaperView, matchParent());

        // Layer 2: Pure GPU hardware-accelerated ambient orbital rings & stars (NO SurfaceView conflict!)
        liveSceneView = new LiveSceneView(this);
        root.addView(liveSceneView, matchParent());

        // Layer 3: Main clean workspace chrome
        LinearLayout chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        chrome.setClipChildren(false);
        chrome.setPadding(0, getStatusBarHeight() + dp(4), 0, getNavBarHeight() + dp(8));

        // Clean top bar (only visible in Edit Mode or Drag!)
        FrameLayout topBar = new FrameLayout(this);
        topBar.setPadding(dp(16), dp(2), dp(16), dp(2));

        editDoneBtn = new TextView(this);
        editDoneBtn.setText("✓  DONE EDITING");
        editDoneBtn.setTextColor(Color.WHITE);
        editDoneBtn.setTextSize(12f);
        editDoneBtn.setTypeface(null, Typeface.BOLD);
        editDoneBtn.setPadding(dp(16), dp(7), dp(16), dp(7));
        editDoneBtn.setVisibility(View.GONE);
        editDoneBtn.setClickable(true);
        editDoneBtn.setOnClickListener(v -> setEditMode(false));
        topBar.addView(editDoneBtn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        dropZone = new LinearLayout(this);
        dropZone.setOrientation(LinearLayout.HORIZONTAL);
        dropZone.setGravity(Gravity.CENTER);
        dropZone.setBackgroundResource(R.drawable.drop_zone_bg);
        dropZone.setVisibility(View.GONE);
        TextView dzText = new TextView(this);
        dzText.setText("✕  Drop to Remove / Uninstall");
        dzText.setTextColor(Color.WHITE);
        dzText.setTextSize(13f);
        dzText.setTypeface(null, Typeface.BOLD);
        dropZone.addView(dzText);
        dropZone.setOnDragListener((v, event) -> handleRemoveDropZone(event));
        topBar.addView(dropZone, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(42), Gravity.CENTER));

        chrome.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // Workspace Pager (smooth 60-120Hz)
        pager = new WorkspacePagerView(this);
        pager.setTransitionMode(tm.getTransitionMode());
        pager.setOnPageScrollListener(new WorkspacePagerView.OnPageScrollListener() {
            @Override
            public void onPageScrolled(float pageOffset) {
                indicator.setPosition(pageOffset);
                float centered = pageOffset - Math.max(0, (pages.size() - 1) * 0.5f);
                wallpaperView.setPageParallax(centered);
                liveSceneView.setPageParallax(centered);
            }

            @Override
            public void onPageSettled(int pageIndex) {
                sfx.playSwipe();
            }
        });
        chrome.addView(pager, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Clean GPU Pill Page Indicator
        indicator = new PageIndicatorView(this);
        chrome.addView(indicator, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22)));

        // Floating Liquid Morph Dock (inspired by reference GIF #4) — ONE clean Settings button!
        morphDock = new MorphDockView(this);
        morphDock.setListener(new MorphDockView.Listener() {
            @Override public void onHome() {
                sfx.playTap();
                if (folderOverlay.isOpen()) folderOverlay.close();
                if (appDrawer.isOpen()) appDrawer.close();
                pager.snapToPage(0);
            }
            @Override public void onPhone() {
                sfx.playTap();
                openDialer();
            }
            @Override public void onApps() {
                sfx.playDrawer();
                if (appDrawer.isOpen()) appDrawer.close();
                else appDrawer.open(false);
            }
            @Override public void onSearch() {
                sfx.playDrawer();
                appDrawer.open(true);
            }
            @Override public void onSettings() {
                sfx.playTap();
                Intent i = new Intent(LauncherActivity.this, SettingsActivity.class);
                startActivityForResult(i, REQ_SETTINGS);
                int[] enter = tm.getOpenAnimRes();
                overridePendingTransition(enter[0], enter[1]);
            }
        });
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(86));
        dockLp.leftMargin = dp(12);
        dockLp.rightMargin = dp(12);
        chrome.addView(morphDock, dockLp);

        root.addView(chrome, matchParent());

        // Layer 4: Smooth GPU Folder Overlay
        folderOverlay = new FolderOverlayView(this);
        folderOverlay.setFolderListener(new FolderOverlayView.FolderListener() {
            @Override public void onAppClick(LauncherItem item, IconView view) {
                launchAppWithAnimation(item, view);
            }
            @Override public void onRemoveFromFolder(LauncherItem folder, LauncherItem child) {
                sfx.playDrop();
                folder.children.remove(child);
                addItemToFirstFreeSlot(child);
                if (folder.children.size() == 1) replaceWorkspaceItem(folder, folder.children.get(0));
                else if (folder.children.isEmpty()) removeWorkspaceItem(folder);
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
            }
            @Override public void onFolderRenamed(LauncherItem folder, String newName) {
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
            }
        });
        root.addView(folderOverlay, matchParent());

        // Layer 5: Smooth GPU App Drawer
        appDrawer = new AppDrawerView(this);
        appDrawer.setDrawerListener(new AppDrawerView.DrawerListener() {
            @Override public void onAppClicked(LauncherItem item, IconView sourceView) {
                launchAppWithAnimation(item, sourceView);
            }
            @Override public void onAddToHome(LauncherItem item) {
                sfx.playDrop();
                addItemToFirstFreeSlot(item);
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
                pager.snapToPage(pages.size() - 1);
                Toast.makeText(LauncherActivity.this, "Added " + item.title + " to Home", Toast.LENGTH_SHORT).show();
            }
            @Override public void onClosed() {
                morphDock.selectTab(0, true);
            }
        });
        root.addView(appDrawer, matchParent());

        // Layer 6: Complete App Opening & Closing Morph Overlay (RenderThread!)
        launchOverlay = new AppLaunchOverlayView(this);
        root.addView(launchOverlay, matchParent());

        setContentView(root);
        applyThemeAndPerfSettings();
        loadAppsAndBuildWorkspace(false);
    }

    private void applyThemeAndPerfSettings() {
        ThemeManager.ThemeSpec spec = tm.getActiveTheme();
        int accent = spec.accentColor;
        int sec = spec.secondaryColor;

        wallpaperView.setWallpaperRes(spec.wallpaperRes);
        liveSceneView.applyTheme(accent, sec);
        liveSceneView.setLiveFxEnabled(tm.isLiveFxEnabled());
        indicator.setAccentColor(accent);
        morphDock.applyTheme(accent);
        pager.setTransitionMode(tm.getTransitionMode());
        folderOverlay.applyTheme(accent, sec, tm.getIconShape());
        appDrawer.applyTheme(accent, sec, tm.getIconShape());

        GradientDrawable doneBg = new GradientDrawable();
        doneBg.setColor(Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
        doneBg.setCornerRadius(dp(18));
        doneBg.setStroke(dp(1), accent);
        editDoneBtn.setBackground(doneBg);
        editDoneBtn.setTextColor(accent);
    }

    private void configureEdgeToEdgeWindow() {
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
        }
    }

    private void loadAppsAndBuildWorkspace(boolean forceReset) {
        allApps.clear();
        allApps.addAll(repo.loadInstalledApps());

        pages.clear();
        List<List<LauncherItem>> saved = forceReset ? null : repo.loadWorkspaceLayout(allApps);
        if (saved != null && !saved.isEmpty()) {
            pages.addAll(saved);
        } else {
            List<LauncherItem> pool = new ArrayList<>(allApps);
            List<LauncherItem> page0 = new ArrayList<>();
            if (pool.size() >= 10) {
                List<LauncherItem> folderKids = new ArrayList<>();
                for (int i = 0; i < 4; i++) folderKids.add(pool.remove(0));
                page0.add(LauncherItem.createFolder("folder_starter", "Tools", 0, 0, folderKids));
            }
            while (page0.size() < PAGE0_APP_SLOTS && !pool.isEmpty()) page0.add(pool.remove(0));
            pages.add(page0);

            while (!pool.isEmpty()) {
                List<LauncherItem> page = new ArrayList<>();
                while (page.size() < PAGE_N_APP_SLOTS && !pool.isEmpty()) page.add(pool.remove(0));
                pages.add(page);
            }
            repo.saveWorkspaceLayout(pages);
        }

        appDrawer.setApps(allApps);
        rebuildWorkspaceUI();
    }

    private void rebuildWorkspaceUI() {
        int savedPage = Math.min(pager.getCurrentPage(), Math.max(0, pages.size() - 1));
        pager.removeAllViews();
        activeWorkspaceIcons.clear();

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - dp(24)) / COLS;
        boolean showLabels = tm.isShowLabels();
        int shape = tm.getIconShape();
        int accent = tm.getAccentColor();
        int sec = tm.getSecondaryColor();

        for (int p = 0; p < pages.size(); p++) {
            LinearLayout pageRoot = new LinearLayout(this);
            pageRoot.setOrientation(LinearLayout.VERTICAL);
            pageRoot.setClipChildren(false);
            pageRoot.setPadding(dp(12), dp(2), dp(12), dp(4));

            if (p == 0) {
                clockWidget = new ClockWidgetView(this);
                clockWidget.applyTheme(accent, sec);
                clockWidget.setBatteryState(batteryPct, isCharging);
                clockWidget.setClickable(true);
                clockWidget.setOnClickListener(v -> {
                    sfx.playJelly();
                    liveSceneView.triggerPulse(v.getWidth() * 0.5f, v.getHeight() * 0.5f + dp(40));
                    playElasticWave();
                });
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(194));
                cLp.bottomMargin = dp(10);
                pageRoot.addView(clockWidget, cLp);
            }

            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(COLS);
            grid.setClipChildren(false);
            grid.setClipToPadding(false);

            List<LauncherItem> pageItems = pages.get(p);
            int maxSlots = (p == 0) ? PAGE0_APP_SLOTS : PAGE_N_APP_SLOTS;

            for (int s = 0; s < Math.min(pageItems.size(), maxSlots); s++) {
                final int pageIndex = p;
                final int slotIndex = s;
                final LauncherItem item = pageItems.get(s);

                IconView iv = new IconView(this, item, showLabels, shape, accent, sec);
                iv.setEditMode(isEditMode);
                iv.setOnClickListener(v -> onWorkspaceIconClick(item, iv));
                iv.setOnDeleteClickListener(v -> deleteItem(item, iv));
                iv.setOnLongClickListener(v -> startIconDrag(item, iv, pageIndex, slotIndex));
                iv.setOnDragListener((v, event) -> handleSlotDrag(event, pageIndex, slotIndex, item, iv));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                lp.height = dp(showLabels ? 100 : 82);
                lp.bottomMargin = dp(6);
                grid.addView(iv, lp);
                activeWorkspaceIcons.add(iv);

                if (isEditMode) iv.startAnimation(ShakeAnim.createEditModeWobble(2.8f, s + p));
            }

            pageRoot.setOnClickListener(v -> { if (isEditMode) setEditMode(false); });
            pageRoot.addView(grid, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            pager.addView(pageRoot);
        }

        indicator.setPageCount(pages.size());
        indicator.setPosition(savedPage);
        pager.jumpToPage(savedPage);
    }

    private void onWorkspaceIconClick(LauncherItem item, IconView iv) {
        if (isLaunchingApp) return;
        if (isEditMode) {
            iv.playElasticPop(0);
            return;
        }
        int[] loc = new int[2];
        iv.getLocationOnScreen(loc);
        liveSceneView.triggerPulse(loc[0] + iv.getWidth() * 0.5f, loc[1] + iv.getHeight() * 0.5f);

        if (item.isFolder()) {
            sfx.playDrawer();
            folderOverlay.open(item);
        } else {
            launchAppWithAnimation(item, iv);
        }
    }

    /** Complete App Opening Animation -> real Android custom transition -> reverse on resume! */
    private void launchAppWithAnimation(LauncherItem item, View sourceView) {
        if (isLaunchingApp) return;
        isLaunchingApp = true;
        sfx.playTap();

        Rect srcRect = new Rect();
        if (sourceView != null) {
            sourceView.getGlobalVisibleRect(srcRect);
        }

        final Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setComponent(new ComponentName(item.packageName, item.activityName));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        launchOverlay.playOpen(srcRect, item.icon, tm, () -> {
            try {
                int[] anims = tm.getOpenAnimRes();
                Bundle opts = ActivityOptions.makeCustomAnimation(this, anims[0], anims[1]).toBundle();
                startActivity(intent, opts);
            } catch (Exception e) {
                launchOverlay.playClose(tm, null);
                Toast.makeText(this, "Cannot launch " + item.title, Toast.LENGTH_SHORT).show();
            } finally {
                isLaunchingApp = false;
            }
        });
    }

    private void openDialer() {
        try {
            Intent dial = new Intent(Intent.ACTION_DIAL);
            int[] anims = tm.getOpenAnimRes();
            startActivity(dial, ActivityOptions.makeCustomAnimation(this, anims[0], anims[1]).toBundle());
        } catch (Exception e) {
            Toast.makeText(this, "Phone app unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean startIconDrag(LauncherItem item, IconView iv, int pageIdx, int slotIdx) {
        draggedItem = item;
        draggedView = iv;
        draggedFromPage = pageIdx;
        draggedFromSlot = slotIdx;

        sfx.playPickup();
        setEditMode(true);
        dropZone.setVisibility(View.VISIBLE);
        editDoneBtn.setVisibility(View.GONE);
        pager.setDragLocked(true);

        ClipData data = ClipData.newPlainText("app_id", item.id);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(iv);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) iv.startDragAndDrop(data, shadow, item, 0);
        else iv.startDrag(data, shadow, item, 0);
        return true;
    }

    private boolean handleSlotDrag(DragEvent event, int targetPage, int targetSlot,
                                   LauncherItem targetItem, IconView targetView) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                if (targetItem != draggedItem) {
                    targetView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120L).start();
                }
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                targetView.animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
                return true;
            case DragEvent.ACTION_DROP:
                targetView.setScaleX(1f);
                targetView.setScaleY(1f);
                if (draggedItem != null && draggedItem != targetItem && draggedFromPage == targetPage && draggedFromSlot >= 0) {
                    List<LauncherItem> list = pages.get(targetPage);
                    if (draggedFromSlot < list.size() && targetSlot < list.size()) {
                        sfx.playDrop();
                        if (!targetItem.isFolder() && !draggedItem.isFolder()) {
                            List<LauncherItem> kids = new ArrayList<>();
                            kids.add(targetItem);
                            kids.add(draggedItem);
                            list.set(targetSlot, LauncherItem.createFolder(
                                    "folder_" + System.currentTimeMillis(), "Folder", targetPage, targetSlot, kids));
                            list.remove(draggedFromSlot);
                            Toast.makeText(this, "Folder created!", Toast.LENGTH_SHORT).show();
                        } else if (targetItem.isFolder() && !draggedItem.isFolder()) {
                            targetItem.children.add(draggedItem);
                            list.remove(draggedFromSlot);
                        } else {
                            LauncherItem moved = list.remove(draggedFromSlot);
                            list.add(Math.min(targetSlot, list.size()), moved);
                        }
                        repo.saveWorkspaceLayout(pages);
                        rebuildWorkspaceUI();
                        return true;
                    }
                }
                return false;
            case DragEvent.ACTION_DRAG_ENDED:
                dropZone.setVisibility(View.GONE);
                editDoneBtn.setVisibility(isEditMode ? View.VISIBLE : View.GONE);
                pager.setDragLocked(false);
                if (draggedView == targetView) {
                    draggedView = null;
                    draggedItem = null;
                    draggedFromPage = -1;
                    draggedFromSlot = -1;
                }
                return true;
        }
        return false;
    }

    private boolean handleRemoveDropZone(DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                dropZone.animate().scaleX(1.06f).scaleY(1.06f).setDuration(100L).start();
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                dropZone.animate().scaleX(1f).scaleY(1f).setDuration(100L).start();
                return true;
            case DragEvent.ACTION_DROP:
                dropZone.setScaleX(1f);
                dropZone.setScaleY(1f);
                if (draggedItem != null && draggedView != null) {
                    deleteItem(draggedItem, draggedView);
                    return true;
                }
                return false;
            case DragEvent.ACTION_DRAG_ENDED:
                dropZone.setVisibility(View.GONE);
                editDoneBtn.setVisibility(isEditMode ? View.VISIBLE : View.GONE);
                return true;
        }
        return false;
    }

    private void deleteItem(LauncherItem item, IconView iv) {
        sfx.playDelete();
        iv.animate().scaleX(0.05f).scaleY(0.05f).alpha(0f).setDuration(240L)
                .withEndAction(() -> {
                    removeWorkspaceItem(item);
                    repo.saveWorkspaceLayout(pages);
                    rebuildWorkspaceUI();
                    if (!item.isFolder() && !item.isSystemApp) {
                        Intent uninstall = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + item.packageName));
                        try { startActivity(uninstall); } catch (Exception ignored) {}
                    } else {
                        Toast.makeText(this, "Removed " + item.title, Toast.LENGTH_SHORT).show();
                    }
                }).start();
    }

    private void setEditMode(boolean enabled) {
        this.isEditMode = enabled;
        editDoneBtn.setVisibility(enabled ? View.VISIBLE : View.GONE);
        for (int i = 0; i < activeWorkspaceIcons.size(); i++) {
            IconView iv = activeWorkspaceIcons.get(i);
            iv.setEditMode(enabled);
            if (enabled) iv.startAnimation(ShakeAnim.createEditModeWobble(2.8f, i));
            else iv.clearAnimation();
        }
    }

    private void playElasticWave() {
        for (int i = 0; i < activeWorkspaceIcons.size(); i++) {
            activeWorkspaceIcons.get(i).playElasticPop(i * 22);
        }
    }

    private void addItemToFirstFreeSlot(LauncherItem item) {
        for (int p = 0; p < pages.size(); p++) {
            int max = (p == 0) ? PAGE0_APP_SLOTS : PAGE_N_APP_SLOTS;
            if (pages.get(p).size() < max) { pages.get(p).add(item); return; }
        }
        List<LauncherItem> np = new ArrayList<>();
        np.add(item);
        pages.add(np);
    }

    private void removeWorkspaceItem(LauncherItem target) {
        for (List<LauncherItem> page : pages) if (page.remove(target)) return;
    }

    private void replaceWorkspaceItem(LauncherItem oldItem, LauncherItem newItem) {
        for (List<LauncherItem> page : pages) {
            int idx = page.indexOf(oldItem);
            if (idx >= 0) { page.set(idx, newItem); return; }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SETTINGS) {
            int[] close = tm.getCloseAnimRes();
            overridePendingTransition(close[0], close[1]);
            morphDock.selectTab(0, true);
            if (data != null && data.getBooleanExtra(SettingsActivity.EXTRA_RESET_LAYOUT, false)) {
                repo.clearSavedLayout();
                loadAppsAndBuildWorkspace(true);
            } else {
                applyThemeAndPerfSettings();
                rebuildWorkspaceUI();
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!tm.isTiltParallax() || event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        float tx = Math.max(-1f, Math.min(1f, -event.values[0] / 7.5f));
        float ty = Math.max(-1f, Math.min(1f, (event.values[1] - 4.5f) / 7.5f));
        // Heavy low-pass filter so background never jitters
        smoothTiltX += (tx - smoothTiltX) * 0.08f;
        smoothTiltY += (ty - smoothTiltY) * 0.08f;
        wallpaperView.setTilt(smoothTiltX, smoothTiltY);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onResume() {
        super.onResume();
        isLaunchingApp = false;
        applyThemeAndPerfSettings();
        if (clockWidget != null) clockWidget.setTicking(true);
        if (liveSceneView != null) liveSceneView.setActive(true);
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sensorManager != null && accelSensor != null && tm.isTiltParallax()) {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI);
        }
        // Complete smooth closing animation back down to the exact icon!
        if (launchOverlay != null && launchOverlay.hasPendingClose()) {
            int[] close = tm.getCloseAnimRes();
            overridePendingTransition(close[0], close[1]);
            launchOverlay.playClose(tm, this::playElasticWave);
        }
    }

    @Override
    protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        if (clockWidget != null) clockWidget.setTicking(false);
        if (liveSceneView != null) liveSceneView.setActive(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (sfx != null) sfx.release();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (folderOverlay.isOpen()) folderOverlay.close();
        else if (appDrawer.isOpen()) appDrawer.close();
        else if (isEditMode) setEditMode(false);
        else pager.snapToPage(0);
    }

    private FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }

    private int getNavBarHeight() {
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(16);
    }
}
