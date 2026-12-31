package com.nextlauncher3d;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.animations.ClickIconAnim;
import com.nextlauncher3d.animations.DeleteIconAnim;
import com.nextlauncher3d.animations.JellyShakeAnimation;
import com.nextlauncher3d.animations.LongClickBackAnimCreator;
import com.nextlauncher3d.animations.LongClickIconAnim;
import com.nextlauncher3d.animations.ShakeAnim;
import com.nextlauncher3d.animations.TranslateValueAnimation;
import com.nextlauncher3d.audio.SoundFXManager;
import com.nextlauncher3d.gl.GLBackdropView;
import com.nextlauncher3d.model.AppRepository;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.AppDrawerView;
import com.nextlauncher3d.ui.ClockWidgetView;
import com.nextlauncher3d.ui.FolderOverlayView;
import com.nextlauncher3d.ui.IconView;
import com.nextlauncher3d.ui.LauncherMenuView;
import com.nextlauncher3d.ui.PageIndicatorView;
import com.nextlauncher3d.ui.QuickControlBar;
import com.nextlauncher3d.ui.TouchRippleView;
import com.nextlauncher3d.ui.WallpaperBackdropView;
import com.nextlauncher3d.ui.WorkspacePagerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Next Launcher 3D v2.0 Primary Home Activity:
 * - HD 3D Wallpaper layer + Transparent OpenGL ES 2.0 3D overlay + Touch Ripple shockwaves
 * - Gyro/Accelerometer 3D parallax camera tilt
 * - Live Battery % orbital clock HUD + Quick Control Bar (Search, Torch, Wi-Fi, Sound, Themes)
 * - 8 HD Themes, 6 3D Transitions, 4 GL Scenes, 5 Icon Shapes, Sci-Fi Sound FX
 * - Gestures: Swipe Up -> Drawer, Swipe Down -> Search, Double-Tap -> Jelly Wave
 * - Full JSON layout persistence + inline folder renaming + drag-to-folder/reorder/uninstall
 */
public class LauncherActivity extends Activity implements SensorEventListener {
    private static final int COLS = 4;
    private static final int PAGE0_APP_SLOTS = 8;
    private static final int PAGE_N_APP_SLOTS = 16;

    private ThemeManager themeManager;
    private SoundFXManager sfx;
    private AppRepository repo;
    private SensorManager sensorManager;
    private Sensor accelSensor;

    private WallpaperBackdropView wallpaperView;
    private GLBackdropView glBackdrop;
    private TouchRippleView rippleView;
    private WorkspacePagerView pager;
    private PageIndicatorView indicator;
    private LinearLayout dockBar;
    private ClockWidgetView clockWidget;
    private QuickControlBar quickControls;
    private LinearLayout dropZone;
    private TextView editDoneBtn;
    private TextView menuBtn;
    private TextView themesBtn;
    private FolderOverlayView folderOverlay;
    private AppDrawerView appDrawer;
    private LauncherMenuView menuOverlay;
    private GestureDetector gestureDetector;

    private final List<LauncherItem> allApps = new ArrayList<>();
    private final List<List<LauncherItem>> pages = new ArrayList<>();
    private final List<LauncherItem> dockApps = new ArrayList<>();
    private final List<IconView> activeWorkspaceIcons = new ArrayList<>();

    private boolean isEditMode = false;
    private boolean torchOn = false;
    private int batteryPct = 100;
    private boolean isCharging = false;

    private IconView draggedView = null;
    private LauncherItem draggedItem = null;
    private int draggedFromPage = -1;
    private int draggedFromSlot = -1;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (level >= 0 && scale > 0) {
                batteryPct = Math.round(level * 100f / scale);
                isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
                if (clockWidget != null) {
                    clockWidget.setBatteryState(batteryPct, isCharging);
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureEdgeToEdgeWindow();

        themeManager = new ThemeManager(this);
        sfx = new SoundFXManager(this, themeManager);
        repo = new AppRepository(this);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        setupGestureDetector();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#040914"));
        root.setClipChildren(false);

        // Layer 1: HD 3D Wallpaper with swipe + tilt parallax
        wallpaperView = new WallpaperBackdropView(this);
        root.addView(wallpaperView, matchParent());

        // Layer 2: Transparent OpenGL ES 2.0 3D engine overlay
        glBackdrop = new GLBackdropView(this);
        root.addView(glBackdrop, matchParent());

        // Layer 3: Main chrome UI
        LinearLayout chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        chrome.setClipChildren(false);
        chrome.setPadding(0, getStatusBarHeight() + dp(4), 0, getNavBarHeight() + dp(10));

        // Top action / drop zone bar
        FrameLayout topBar = new FrameLayout(this);
        topBar.setPadding(dp(14), dp(2), dp(14), dp(2));

        themesBtn = makeTopPill("◈ THEMES");
        themesBtn.setOnClickListener(v -> {
            sfx.playTap();
            menuOverlay.openAtTab(0);
        });
        topBar.addView(themesBtn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL));

        editDoneBtn = makeTopPill("✓ DONE");
        editDoneBtn.setVisibility(View.GONE);
        editDoneBtn.setOnClickListener(v -> setEditMode(false));
        topBar.addView(editDoneBtn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL));

        menuBtn = makeTopPill("✦ 3D FX");
        menuBtn.setOnClickListener(v -> {
            sfx.playTap();
            menuOverlay.openAtTab(1);
        });
        topBar.addView(menuBtn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL));

        dropZone = new LinearLayout(this);
        dropZone.setOrientation(LinearLayout.HORIZONTAL);
        dropZone.setGravity(Gravity.CENTER);
        dropZone.setBackgroundResource(R.drawable.drop_zone_bg);
        dropZone.setVisibility(View.GONE);
        TextView dzText = new TextView(this);
        dzText.setText("✕  Drop to Remove / Uninstall");
        dzText.setTextColor(Color.WHITE);
        dzText.setTextSize(13f);
        dzText.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        dropZone.addView(dzText);
        dropZone.setOnDragListener((v, event) -> handleRemoveDropZone(event));
        topBar.addView(dropZone, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(42), Gravity.CENTER));

        chrome.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        // 3D Workspace Pager
        pager = new WorkspacePagerView(this);
        pager.setTransitionMode(themeManager.getTransitionMode());
        pager.setOnPageScrollListener(new WorkspacePagerView.OnPageScrollListener() {
            @Override
            public void onPageScrolled(float pageOffset) {
                indicator.setPosition(pageOffset);
                float centered = pageOffset - Math.max(0, (pages.size() - 1) * 0.5f);
                glBackdrop.setPageOffset(centered);
                wallpaperView.setPageParallax(centered);
            }

            @Override
            public void onPageSettled(int pageIndex) {
                sfx.playSwipe();
            }
        });
        chrome.addView(pager, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Glowing Page Dots
        indicator = new PageIndicatorView(this);
        chrome.addView(indicator, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22)));

        // Curved Glass Dock
        dockBar = new LinearLayout(this);
        dockBar.setOrientation(LinearLayout.HORIZONTAL);
        dockBar.setGravity(Gravity.CENTER);
        dockBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(78));
        dockLp.leftMargin = dp(12);
        dockLp.rightMargin = dp(12);
        chrome.addView(dockBar, dockLp);

        root.addView(chrome, matchParent());

        // Layer 4: Touch ripple energy shockwave overlay (non-blocking)
        rippleView = new TouchRippleView(this);
        root.addView(rippleView, matchParent());

        // Layer 5: Folder Overlay
        folderOverlay = new FolderOverlayView(this);
        folderOverlay.setFolderListener(new FolderOverlayView.FolderListener() {
            @Override
            public void onAppClick(LauncherItem item, IconView view) {
                sfx.playTap();
                launchApp(item);
            }

            @Override
            public void onRemoveFromFolder(LauncherItem folder, LauncherItem child) {
                sfx.playDrop();
                folder.children.remove(child);
                addItemToFirstFreeSlot(child);
                if (folder.children.size() == 1) {
                    replaceWorkspaceItem(folder, folder.children.get(0));
                } else if (folder.children.isEmpty()) {
                    removeWorkspaceItem(folder);
                }
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
            }

            @Override
            public void onFolderRenamed(LauncherItem folder, String newName) {
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
            }
        });
        root.addView(folderOverlay, matchParent());

        // Layer 6: Smart App Drawer
        appDrawer = new AppDrawerView(this);
        appDrawer.setDrawerListener(new AppDrawerView.DrawerListener() {
            @Override
            public void onAppLaunched(LauncherItem item) {
                sfx.playTap();
                launchApp(item);
            }

            @Override
            public void onAddToHome(LauncherItem item) {
                sfx.playDrop();
                addItemToFirstFreeSlot(item);
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
                pager.snapToPage(pages.size() - 1);
                Toast.makeText(LauncherActivity.this, "Added " + item.title + " to Home", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onClosed() {
                sfx.playSwipe();
            }
        });
        root.addView(appDrawer, matchParent());

        // Layer 7: 4-Tab 3D Command Center
        menuOverlay = new LauncherMenuView(this, themeManager);
        menuOverlay.setMenuListener(new LauncherMenuView.MenuListener() {
            @Override
            public void onThemeSelected(int themeIndex) {
                themeManager.setThemeIndex(themeIndex);
                sfx.playJelly();
                glBackdrop.triggerPulse();
                applyActiveTheme();
                rebuildDockUI();
                rebuildWorkspaceUI();
                Toast.makeText(LauncherActivity.this,
                        "Theme: " + themeManager.getActiveTheme().name, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onTransitionSelected(int mode) {
                themeManager.setTransitionMode(mode);
                pager.setTransitionMode(mode);
                sfx.playTap();
                glBackdrop.triggerPulse();
            }

            @Override
            public void onSceneSelected(int sceneMode) {
                themeManager.setSceneMode(sceneMode);
                glBackdrop.setSceneMode(sceneMode);
                sfx.playTap();
                glBackdrop.triggerPulse();
            }

            @Override
            public void onIconShapeSelected(int shape) {
                themeManager.setIconShape(shape);
                sfx.playTap();
                applyActiveTheme();
                rebuildDockUI();
                rebuildWorkspaceUI();
            }

            @Override
            public void onToggleEditMode() {
                setEditMode(!isEditMode);
            }

            @Override
            public void onPlayJellyDemo() {
                sfx.playJelly();
                glBackdrop.triggerPulse();
                playJellyShakeOnAllIcons();
            }

            @Override
            public void onToggleSound() {
                boolean next = !themeManager.isSoundEnabled();
                themeManager.setSoundEnabled(next);
                if (next) sfx.playTap();
                refreshQuickControls();
            }

            @Override
            public void onToggleLabels() {
                themeManager.setShowLabels(!themeManager.isShowLabels());
                rebuildWorkspaceUI();
            }

            @Override
            public void onToggleTilt() {
                boolean next = !themeManager.isTiltParallax();
                themeManager.setTiltParallax(next);
                if (!next) {
                    wallpaperView.setTilt(0f, 0f);
                    glBackdrop.setTilt(0f, 0f);
                }
            }

            @Override
            public void onSetDefaultHome() {
                openDefaultHomeChooser();
            }

            @Override
            public void onResetLayout() {
                repo.clearSavedLayout();
                loadAppsAndBuildWorkspace(true);
                Toast.makeText(LauncherActivity.this, "Layout reset!", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(menuOverlay, matchParent());

        setContentView(root);
        applyActiveTheme();
        loadAppsAndBuildWorkspace(false);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (rippleView != null) {
                rippleView.spawn(ev.getRawX(), ev.getRawY());
            }
            if (glBackdrop != null && !appDrawer.isOpen() && !menuOverlay.isOpen()) {
                glBackdrop.triggerPulse();
            }
        }
        if (!appDrawer.isOpen() && !folderOverlay.isOpen() && !menuOverlay.isOpen() && !isEditMode) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupGestureDetector() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                sfx.playJelly();
                glBackdrop.triggerPulse();
                playJellyShakeOnAllIcons();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = Math.abs(e2.getX() - e1.getX());
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dy) > dp(75) && Math.abs(dy) > dx * 1.6f) {
                    if (dy < 0) {
                        // Swipe Up -> Open Smart App Drawer
                        sfx.playDrawer();
                        appDrawer.open(false);
                        return true;
                    } else {
                        // Swipe Down -> Open Search inside App Drawer
                        sfx.playDrawer();
                        appDrawer.open(true);
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private void applyActiveTheme() {
        ThemeManager.ThemeSpec spec = themeManager.getActiveTheme();
        int accent = spec.accentColor;
        int secondary = spec.secondaryColor;

        wallpaperView.setWallpaperRes(spec.wallpaperRes);
        glBackdrop.setThemeColors(accent, secondary);
        glBackdrop.setSceneMode(themeManager.getSceneMode());
        rippleView.setAccentColor(accent);
        indicator.setAccentColor(accent);
        folderOverlay.applyTheme(accent, secondary, themeManager.getIconShape());
        appDrawer.applyTheme(accent, secondary, themeManager.getIconShape());

        // Dynamic dock glass styling
        GradientDrawable dockBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(190, 14, 24, 42), Color.argb(225, 6, 12, 22)});
        dockBg.setCornerRadius(dp(28));
        dockBg.setStroke(Math.max(2, dp(1)), Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent)));
        dockBar.setBackground(dockBg);

        styleTopPill(themesBtn, accent);
        styleTopPill(menuBtn, accent);
        styleTopPill(editDoneBtn, accent);
        refreshQuickControls();
    }

    private void refreshQuickControls() {
        if (quickControls != null) {
            quickControls.applyTheme(themeManager.getAccentColor(), themeManager.isSoundEnabled(), torchOn);
        }
    }

    private TextView makeTopPill(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        tv.setPadding(dp(13), dp(6), dp(13), dp(6));
        return tv;
    }

    private void styleTopPill(TextView tv, int accent) {
        tv.setTextColor(accent);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)));
        gd.setCornerRadius(dp(18));
        gd.setStroke(Math.max(2, dp(1)), Color.argb(165, Color.red(accent), Color.green(accent), Color.blue(accent)));
        tv.setBackground(gd);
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
        dockApps.clear();
        dockApps.addAll(repo.pickDockApps(allApps));

        pages.clear();
        List<List<LauncherItem>> saved = forceReset ? null : repo.loadWorkspaceLayout(allApps);
        if (saved != null && !saved.isEmpty()) {
            pages.addAll(saved);
        } else {
            Set<String> dockIds = new HashSet<>();
            for (LauncherItem d : dockApps) dockIds.add(d.id);

            List<LauncherItem> pool = new ArrayList<>();
            for (LauncherItem app : allApps) {
                if (!dockIds.contains(app.id)) pool.add(app);
            }

            List<LauncherItem> page0 = new ArrayList<>();
            if (pool.size() >= 10) {
                List<LauncherItem> folderKids = new ArrayList<>();
                for (int i = 0; i < 4; i++) folderKids.add(pool.remove(0));
                page0.add(LauncherItem.createFolder("folder_starter", "Tools 3D", 0, 0, folderKids));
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
        rebuildDockUI();
        rebuildWorkspaceUI();
    }

    private void rebuildDockUI() {
        dockBar.removeAllViews();
        int leftCount = Math.min(2, dockApps.size());
        for (int i = 0; i < leftCount; i++) addDockIcon(dockApps.get(i));

        // Signature High-Res 3D Orb Center Button
        ImageView orb = new ImageView(this);
        orb.setImageResource(R.drawable.ic_orb_3d);
        orb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        orb.setPadding(dp(2), dp(2), dp(2), dp(2));
        orb.setOnClickListener(v -> {
            sfx.playDrawer();
            glBackdrop.triggerPulse();
            v.startAnimation(LongClickIconAnim.createReleaseAnim());
            appDrawer.open(false);
        });
        orb.setOnLongClickListener(v -> {
            sfx.playJelly();
            v.startAnimation(new ShakeAnim(12f, -12f));
            menuOverlay.openAtTab(0);
            return true;
        });
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(dp(60), dp(60));
        orbLp.leftMargin = dp(4);
        orbLp.rightMargin = dp(4);
        dockBar.addView(orb, orbLp);

        for (int i = 2; i < Math.min(4, dockApps.size()); i++) addDockIcon(dockApps.get(i));
    }

    private void addDockIcon(LauncherItem item) {
        IconView iv = new IconView(this, item, false, themeManager.getIconShape(),
                themeManager.getAccentColor(), themeManager.getSecondaryColor());
        iv.setOnClickListener(v -> onIconTapped(item, iv));
        iv.setOnLongClickListener(v -> {
            sfx.playJelly();
            iv.startAnimation(new ShakeAnim(14f, -12f));
            iv.playJellyShake(JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);
            return true;
        });
        dockBar.addView(iv, new LinearLayout.LayoutParams(0, dp(64), 1f));
    }

    private void rebuildWorkspaceUI() {
        int savedPage = Math.min(pager.getCurrentPage(), Math.max(0, pages.size() - 1));
        pager.removeAllViews();
        activeWorkspaceIcons.clear();

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - dp(24)) / COLS;
        boolean showLabels = themeManager.isShowLabels();
        int shape = themeManager.getIconShape();
        int accent = themeManager.getAccentColor();
        int sec = themeManager.getSecondaryColor();

        for (int p = 0; p < pages.size(); p++) {
            LinearLayout pageRoot = new LinearLayout(this);
            pageRoot.setOrientation(LinearLayout.VERTICAL);
            pageRoot.setClipChildren(false);
            pageRoot.setPadding(dp(12), dp(2), dp(12), dp(4));

            if (p == 0) {
                clockWidget = new ClockWidgetView(this);
                clockWidget.applyTheme(accent, sec);
                clockWidget.setBatteryState(batteryPct, isCharging);
                clockWidget.setOnClickListener(v -> {
                    sfx.playJelly();
                    glBackdrop.triggerPulse();
                    v.startAnimation(LongClickIconAnim.createReleaseAnim());
                    playJellyShakeOnAllIcons();
                });
                pageRoot.addView(clockWidget, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(186)));

                quickControls = new QuickControlBar(this);
                quickControls.applyTheme(accent, themeManager.isSoundEnabled(), torchOn);
                quickControls.setListener(new QuickControlBar.Listener() {
                    @Override public void onSearch() { sfx.playDrawer(); appDrawer.open(true); }
                    @Override public void onToggleTorch() { toggleTorch(); }
                    @Override public void onWifiSettings() { openWifiSettings(); }
                    @Override public void onToggleSound() {
                        boolean next = !themeManager.isSoundEnabled();
                        themeManager.setSoundEnabled(next);
                        if (next) sfx.playTap();
                        refreshQuickControls();
                    }
                    @Override public void onOpenThemes() { sfx.playTap(); menuOverlay.openAtTab(0); }
                });
                LinearLayout.LayoutParams qcLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                qcLp.bottomMargin = dp(8);
                pageRoot.addView(quickControls, qcLp);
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
                iv.setOnClickListener(v -> onIconTapped(item, iv));
                iv.setOnDeleteClickListener(v -> deleteItemWithAnimation(item, iv));
                iv.setOnLongClickListener(v -> startIconDrag(item, iv, pageIndex, slotIndex));
                iv.setOnDragListener((v, event) -> handleSlotDrag(event, pageIndex, slotIndex, item, iv));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                lp.height = dp(showLabels ? 98 : 80);
                lp.bottomMargin = dp(6);
                grid.addView(iv, lp);
                activeWorkspaceIcons.add(iv);

                if (isEditMode) iv.startAnimation(ShakeAnim.createEditModeWobble(3.2f, s + p));
            }

            pageRoot.setOnClickListener(v -> { if (isEditMode) setEditMode(false); });
            pageRoot.setOnLongClickListener(v -> {
                sfx.playTap();
                menuOverlay.openAtTab(0);
                return true;
            });

            pageRoot.addView(grid, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            pager.addView(pageRoot);
        }

        indicator.setPageCount(pages.size());
        indicator.setPosition(savedPage);
        pager.jumpToPage(savedPage);
    }

    private void onIconTapped(LauncherItem item, IconView iv) {
        if (isEditMode) {
            sfx.playJelly();
            iv.playJellyShake(JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);
            return;
        }
        sfx.playTap();
        glBackdrop.triggerPulse();
        iv.playJellyShake(JellyShakeAnimation.MODE_TOP_TWO_CORNERS);
        ClickIconAnim clickAnim = new ClickIconAnim(iv);
        clickAnim.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                iv.setAlpha(1f);
                if (item.isFolder()) {
                    sfx.playDrawer();
                    folderOverlay.open(item);
                } else {
                    launchApp(item);
                }
            }
        });
        iv.startAnimation(clickAnim);
    }

    private boolean startIconDrag(LauncherItem item, IconView iv, int pageIdx, int slotIdx) {
        draggedItem = item;
        draggedView = iv;
        draggedFromPage = pageIdx;
        draggedFromSlot = slotIdx;

        sfx.playPickup();
        iv.startAnimation(new LongClickIconAnim(true));
        iv.playJellyShake(JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);

        setEditMode(true);
        dropZone.setVisibility(View.VISIBLE);
        menuBtn.setVisibility(View.GONE);
        themesBtn.setVisibility(View.GONE);
        editDoneBtn.setVisibility(View.GONE);
        pager.setDragLocked(true);

        ClipData data = ClipData.newPlainText("app_id", item.id);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(iv);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            iv.startDragAndDrop(data, shadow, item, 0);
        } else {
            iv.startDrag(data, shadow, item, 0);
        }
        return true;
    }

    private boolean handleSlotDrag(DragEvent event, int targetPage, int targetSlot,
                                   LauncherItem targetItem, IconView targetView) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                if (targetItem != draggedItem) targetView.startAnimation(new ShakeAnim(8f, -8f));
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                if (isEditMode && targetItem != draggedItem) {
                    targetView.startAnimation(ShakeAnim.createEditModeWobble(3.2f, targetSlot));
                }
                return true;
            case DragEvent.ACTION_DROP:
                if (draggedItem != null && draggedItem != targetItem && draggedFromPage == targetPage && draggedFromSlot >= 0) {
                    List<LauncherItem> list = pages.get(targetPage);
                    if (draggedFromSlot < list.size() && targetSlot < list.size()) {
                        sfx.playDrop();
                        if (!targetItem.isFolder() && !draggedItem.isFolder()) {
                            List<LauncherItem> kids = new ArrayList<>();
                            kids.add(targetItem);
                            kids.add(draggedItem);
                            LauncherItem folder = LauncherItem.createFolder(
                                    "folder_" + System.currentTimeMillis(), "Folder", targetPage, targetSlot, kids);
                            list.set(targetSlot, folder);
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
                menuBtn.setVisibility(View.VISIBLE);
                themesBtn.setVisibility(isEditMode ? View.GONE : View.VISIBLE);
                editDoneBtn.setVisibility(isEditMode ? View.VISIBLE : View.GONE);
                pager.setDragLocked(false);
                if (draggedView == targetView && draggedView != null) {
                    draggedView.startAnimation(LongClickBackAnimCreator.createBounceBackAnim());
                    draggedView = null;
                    draggedItem = null;
                    draggedFromPage = -1;
                    draggedFromSlot = -1;
                } else if (targetView != null && isEditMode && !event.getResult()) {
                    TranslateValueAnimation tva = new TranslateValueAnimation(0f, 0f, -6f, 0f, 200L);
                    tva.retargetWithRemaining(0f, 0f);
                    tva.setAnimationListener(new Animation.AnimationListener() {
                        @Override public void onAnimationStart(Animation a) {}
                        @Override public void onAnimationRepeat(Animation a) {}
                        @Override public void onAnimationEnd(Animation a) {
                            if (isEditMode) targetView.startAnimation(ShakeAnim.createEditModeWobble(3.2f, targetSlot));
                        }
                    });
                    targetView.startAnimation(tva);
                }
                return true;
        }
        return false;
    }

    private boolean handleRemoveDropZone(DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                dropZone.setScaleX(1.06f);
                dropZone.setScaleY(1.06f);
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                dropZone.setScaleX(1.0f);
                dropZone.setScaleY(1.0f);
                return true;
            case DragEvent.ACTION_DROP:
                dropZone.setScaleX(1.0f);
                dropZone.setScaleY(1.0f);
                if (draggedItem != null && draggedView != null) {
                    deleteItemWithAnimation(draggedItem, draggedView);
                    return true;
                }
                return false;
            case DragEvent.ACTION_DRAG_ENDED:
                dropZone.setScaleX(1.0f);
                dropZone.setScaleY(1.0f);
                dropZone.setVisibility(View.GONE);
                menuBtn.setVisibility(View.VISIBLE);
                return true;
        }
        return false;
    }

    private void deleteItemWithAnimation(LauncherItem item, IconView iv) {
        sfx.playDelete();
        DeleteIconAnim del = new DeleteIconAnim(iv);
        del.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                removeWorkspaceItem(item);
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI();
                if (!item.isFolder() && !item.isSystemApp) {
                    Intent uninstall = new Intent(Intent.ACTION_DELETE);
                    uninstall.setData(Uri.parse("package:" + item.packageName));
                    try { startActivity(uninstall); } catch (Exception ignored) {}
                } else {
                    Toast.makeText(LauncherActivity.this, "Removed " + item.title, Toast.LENGTH_SHORT).show();
                }
            }
        });
        iv.startAnimation(del);
    }

    private void setEditMode(boolean enabled) {
        this.isEditMode = enabled;
        editDoneBtn.setVisibility(enabled ? View.VISIBLE : View.GONE);
        themesBtn.setVisibility(enabled ? View.GONE : View.VISIBLE);
        for (int i = 0; i < activeWorkspaceIcons.size(); i++) {
            IconView iv = activeWorkspaceIcons.get(i);
            iv.setEditMode(enabled);
            if (enabled) iv.startAnimation(ShakeAnim.createEditModeWobble(3.2f, i));
            else {
                iv.clearAnimation();
                iv.startAnimation(LongClickIconAnim.createReleaseAnim());
            }
        }
    }

    private void playJellyShakeOnAllIcons() {
        for (int i = 0; i < activeWorkspaceIcons.size(); i++) {
            activeWorkspaceIcons.get(i).playJellyShake(
                    (i % 2 == 0) ? JellyShakeAnimation.MODE_ALL_FOUR_CORNERS : JellyShakeAnimation.MODE_TOP_TWO_CORNERS);
        }
    }

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    sfx.playTap();
                    refreshQuickControls();
                    return;
                }
            }
            Toast.makeText(this, "No flashlight available", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Flashlight unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void openWifiSettings() {
        sfx.playTap();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startActivity(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
            } else {
                startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
            }
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open Wi-Fi panel", Toast.LENGTH_SHORT).show();
        }
    }

    private void addItemToFirstFreeSlot(LauncherItem item) {
        for (int p = 0; p < pages.size(); p++) {
            int max = (p == 0) ? PAGE0_APP_SLOTS : PAGE_N_APP_SLOTS;
            if (pages.get(p).size() < max) {
                pages.get(p).add(item);
                return;
            }
        }
        List<LauncherItem> newPage = new ArrayList<>();
        newPage.add(item);
        pages.add(newPage);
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

    private void launchApp(LauncherItem item) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(item.packageName, item.activityName));
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot launch " + item.title, Toast.LENGTH_SHORT).show();
        }
    }

    private void openDefaultHomeChooser() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e) {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            startActivity(Intent.createChooser(home, "Choose Default Home Launcher"));
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!themeManager.isTiltParallax() || event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        float tx = Math.max(-1f, Math.min(1f, -event.values[0] / 6.5f));
        float ty = Math.max(-1f, Math.min(1f, (event.values[1] - 4.0f) / 6.5f));
        wallpaperView.setTilt(tx, ty);
        glBackdrop.setTilt(tx, ty);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onResume() {
        super.onResume();
        if (glBackdrop != null) glBackdrop.onResume();
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sensorManager != null && accelSensor != null) {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        if (glBackdrop != null) glBackdrop.onPause();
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
        else if (menuOverlay.isOpen()) menuOverlay.close();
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
