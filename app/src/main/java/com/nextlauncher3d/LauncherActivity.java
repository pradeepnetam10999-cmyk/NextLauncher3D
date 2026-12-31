package com.nextlauncher3d;

import android.app.Activity;
import android.app.ActivityOptions;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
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
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.animations.ShakeAnim;
import com.nextlauncher3d.audio.SoundFXManager;
import com.nextlauncher3d.model.AppRepository;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.notif.LauncherNotificationService;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.AppActionMenuView;
import com.nextlauncher3d.ui.AppDrawerView;
import com.nextlauncher3d.ui.AppLaunchOverlayView;
import com.nextlauncher3d.ui.AppPickerOverlayView;
import com.nextlauncher3d.ui.BuiltInWidgets;
import com.nextlauncher3d.ui.ClockWidgetView;
import com.nextlauncher3d.ui.FolderOverlayView;
import com.nextlauncher3d.ui.HomeLongPressSheet;
import com.nextlauncher3d.ui.IconView;
import com.nextlauncher3d.ui.LiveSceneView;
import com.nextlauncher3d.ui.MorphDockView;
import com.nextlauncher3d.ui.PageIndicatorView;
import com.nextlauncher3d.ui.WallpaperBackdropView;
import com.nextlauncher3d.ui.WidgetPickerOverlayView;
import com.nextlauncher3d.ui.WindowsActionCenterView;
import com.nextlauncher3d.ui.WorkspacePagerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Next Launcher 3D v4.0 ("True 3D Fluid"):
 * - True perspective 3D Page Transitions (7 modes, fixed cameraDistance!)
 * - Real Android AppWidgetHost + Built-in Widgets (RAM Monitor, Quick Controls)
 * - Custom Gallery Wallpaper & System/Live Wallpaper + 8 HD 3D Themes
 * - Crisp Original Icons (default) + 4 optional 3D shapes
 * - Lush 1.0s exact-origin App Opening & Closing animations + origin animations on Folders & Drawer
 * - Dedicated SettingsActivity (single clean button inside Liquid Morph Dock!)
 */
public class LauncherActivity extends Activity implements SensorEventListener {
    private static final int REQ_SETTINGS = 3001;
    private static final int REQ_BIND_WIDGET = 3002;
    private static final int REQ_CONFIG_WIDGET = 3003;
    private static final int APPWIDGET_HOST_ID = 1024;

    private static final int COLS = 4;
    private static final int PAGE0_APP_SLOTS = 8;
    private static final int PAGE_N_APP_SLOTS = 12;

    private ThemeManager tm;
    private SoundFXManager sfx;
    private AppRepository repo;
    private SensorManager sensorManager;
    private Sensor accelSensor;
    private AppWidgetManager appWidgetManager;
    private AppWidgetHost appWidgetHost;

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
    private WidgetPickerOverlayView widgetPicker;
    private AppPickerOverlayView dockAppPicker;
    private WindowsActionCenterView windowsShade;
    private HomeLongPressSheet longPressSheet;
    private AppLaunchOverlayView launchOverlay;
    private View topPullHandle;
    private View statusScrim;
    private AppActionMenuView appActionMenu;

    private final List<LauncherItem> allApps = new ArrayList<>();
    private final List<List<LauncherItem>> pages = new ArrayList<>();
    private final List<IconView> activeWorkspaceIcons = new ArrayList<>();
    private final List<WidgetEntry> widgetEntries = new ArrayList<>();

    private boolean isEditMode = false;
    private boolean isActivityPaused = false;
    private long lastLaunchTapMs = 0L;
    private int liveTopInset = 0;
    private int liveBottomInset = 0;
    private int batteryPct = 100;
    private boolean isCharging = false;

    private float pullDownX = 0f, pullDownY = 0f;
    private boolean pullingShade = false;
    private int touchSlopPx = 24;
    private VelocityTracker pullVelocity;

    private IconView draggedView = null;
    private LauncherItem draggedItem = null;
    private int draggedFromPage = -1;
    private int draggedFromSlot = -1;
    private float smoothTiltX = 0f, smoothTiltY = 0f;

    private static final class WidgetEntry {
        final String type; // "builtin_ram", "builtin_quick", or "system"
        final int appWidgetId;
        WidgetEntry(String type, int appWidgetId) {
            this.type = type;
            this.appWidgetId = appWidgetId;
        }
    }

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
        appWidgetManager = AppWidgetManager.getInstance(this);
        appWidgetHost = new AppWidgetHost(this, APPWIDGET_HOST_ID);
        loadSavedWidgets();

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        touchSlopPx = ViewConfiguration.get(this).getScaledTouchSlop();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setClipChildren(false);

        wallpaperView = new WallpaperBackdropView(this);
        root.addView(wallpaperView, matchParent());

        liveSceneView = new LiveSceneView(this);
        root.addView(liveSceneView, matchParent());

        // Subtle dark gradient scrim directly behind system status bar so clock/network/battery % stay crystal-clear
        liveTopInset = getStatusBarHeight();
        liveBottomInset = getNavBarHeight();
        statusScrim = new View(this);
        GradientDrawable scrimBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(145, 0, 0, 0), Color.TRANSPARENT});
        statusScrim.setBackground(scrimBg);
        root.addView(statusScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, liveTopInset + dp(22), Gravity.TOP));

        LinearLayout chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        chrome.setClipChildren(false);
        chrome.setPadding(0, liveTopInset + dp(4), 0, liveBottomInset + dp(8));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = getStatusBarHeight();
            int bot = getNavBarHeight();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
                top = sys.top;
                bot = sys.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bot = insets.getSystemWindowInsetBottom();
            }
            if (!tm.isHideSystemStatusBar() && top <= 0) top = getStatusBarHeight();
            liveTopInset = Math.max(0, top);
            liveBottomInset = Math.max(0, bot);
            chrome.setPadding(0, liveTopInset + dp(4), 0, liveBottomInset + dp(8));
            if (statusScrim != null && statusScrim.getLayoutParams() != null) {
                statusScrim.getLayoutParams().height = liveTopInset + dp(22);
                statusScrim.requestLayout();
            }
            return insets;
        });

        FrameLayout topBar = new FrameLayout(this);
        topBar.setPadding(dp(14), dp(2), dp(14), dp(2));

        // Generous invisible touch zone wrapping a sleek centered pill bar for opening Windows Shade
        FrameLayout pullZone = new FrameLayout(this);
        pullZone.setClickable(true);
        pullZone.setOnClickListener(v -> {
            if (tm.isWindowsShadeEnabled()) {
                sfx.playDrawer();
                windowsShade.open();
            }
        });
        View pillVisual = new View(this);
        GradientDrawable phBg = new GradientDrawable();
        phBg.setColor(Color.argb(170, 255, 255, 255));
        phBg.setCornerRadius(dp(4));
        pillVisual.setBackground(phBg);
        pullZone.addView(pillVisual, new FrameLayout.LayoutParams(dp(48), dp(4), Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL));
        topPullHandle = pullZone;
        topBar.addView(topPullHandle, new FrameLayout.LayoutParams(dp(150), dp(30), Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL));

        editDoneBtn = new TextView(this);
        editDoneBtn.setText("✓  DONE EDITING");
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
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        pager = new WorkspacePagerView(this);
        pager.setTransitionMode(tm.getTransitionMode());
        pager.setOnPageScrollListener(new WorkspacePagerView.OnPageScrollListener() {
            @Override public void onPageScrolled(float pageOffset) {
                indicator.setPosition(pageOffset);
                float centered = pageOffset - Math.max(0, (pages.size() - 1) * 0.5f);
                wallpaperView.setPageParallax(centered);
                liveSceneView.setPageParallax(centered);
            }
            @Override public void onPageSettled(int pageIndex) {
                sfx.playSwipe();
            }
        });
        chrome.addView(pager, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        indicator = new PageIndicatorView(this);
        chrome.addView(indicator, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22)));

        morphDock = new MorphDockView(this);
        morphDock.setListener(new MorphDockView.Listener() {
            @Override public void onDefaultSlotTap(int slotIndex) {
                if (slotIndex == 0) {
                    sfx.playTap();
                    if (folderOverlay.isOpen()) folderOverlay.close();
                    if (appDrawer.isOpen()) appDrawer.close();
                    pager.snapToPage(0);
                } else if (slotIndex == 1) {
                    sfx.playTap();
                    openDialer();
                } else if (slotIndex == 2) {
                    sfx.playDrawer();
                    if (appDrawer.isOpen()) appDrawer.close();
                    else appDrawer.open(false, rectOf(morphDock.getTabView(2)));
                } else if (slotIndex == 3) {
                    sfx.playDrawer();
                    appDrawer.open(true, rectOf(morphDock.getTabView(3)));
                } else {
                    sfx.playTap();
                    openSettings();
                }
            }
            @Override public void onCustomAppTap(LauncherItem item, View sourceView) {
                launchAppWithAnimation(item, sourceView);
            }
            @Override public void onSlotLongPress(int slotIndex) {
                sfx.playPickup();
                dockAppPicker.open(slotIndex, allApps);
            }
        });
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(86));
        dockLp.leftMargin = dp(12);
        dockLp.rightMargin = dp(12);
        chrome.addView(morphDock, dockLp);

        root.addView(chrome, matchParent());

        // Overlays (ALL fluid origin/spring animated!)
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

        longPressSheet = new HomeLongPressSheet(this);
        longPressSheet.setListener(new HomeLongPressSheet.Listener() {
            @Override public void onAddWidget() { widgetPicker.open(); }
            @Override public void onWallpaper() { openSettings(); }
            @Override public void onSettings() { openSettings(); }
        });
        root.addView(longPressSheet, matchParent());

        widgetPicker = new WidgetPickerOverlayView(this);
        widgetPicker.setListener(new WidgetPickerOverlayView.Listener() {
            @Override public void onBuiltInSelected(String type) {
                widgetEntries.add(new WidgetEntry(type, -1));
                saveWidgets();
                rebuildWorkspaceUI();
                pager.snapToPage(0);
                Toast.makeText(LauncherActivity.this, "Widget added! Long-press to remove.", Toast.LENGTH_SHORT).show();
            }
            @Override public void onSystemWidgetSelected(AppWidgetProviderInfo info) {
                bindOrConfigureWidget(info);
            }
        });
        root.addView(widgetPicker, matchParent());

        dockAppPicker = new AppPickerOverlayView(this);
        dockAppPicker.setListener((slotIndex, item) -> {
            tm.setDockSlotAppId(slotIndex, item == null ? null : item.id);
            applyDockCustomApps();
            Toast.makeText(this, item == null ? "Slot restored to default" : "Dock updated: " + item.title, Toast.LENGTH_SHORT).show();
        });
        root.addView(dockAppPicker, matchParent());

        appActionMenu = new AppActionMenuView(this);
        appActionMenu.setListener(new AppActionMenuView.Listener() {
            @Override public void onMoveDragMode(LauncherItem item, View sourceView) {
                setEditMode(true);
                Toast.makeText(LauncherActivity.this, "Edit Mode: hold & drag any icon to move", Toast.LENGTH_SHORT).show();
            }
            @Override public void onMoveStep(LauncherItem item, int direction) {
                moveItemByStep(item, direction);
            }
            @Override public void onRemoveFromHome(LauncherItem item, View sourceView) {
                removeFromHomeOnly(item, sourceView);
            }
            @Override public void onAppInfo(LauncherItem item) {
                openAppInfo(item);
            }
            @Override public void onUninstall(LauncherItem item) {
                uninstallApp(item);
            }
            @Override public void onOpenFolder(LauncherItem folder, Rect sourceRect) {
                sfx.playDrawer();
                folderOverlay.open(folder, sourceRect);
            }
        });
        root.addView(appActionMenu, matchParent());

        windowsShade = new WindowsActionCenterView(this);
        windowsShade.setCallback(new WindowsActionCenterView.Callback() {
            @Override public void onOpenAllSettings() { openSettings(); }
            @Override public void onClosed() {}
        });
        root.addView(windowsShade, matchParent());

        LauncherNotificationService.setListener(() -> runOnUiThread(() -> {
            if (windowsShade != null && windowsShade.isOpen()) {
                windowsShade.refreshNotifications(false);
            }
        }));

        launchOverlay = new AppLaunchOverlayView(this);
        root.addView(launchOverlay, matchParent());

        setContentView(root);
        applyThemeAndPerfSettings();
        loadAppsAndBuildWorkspace(false);
    }

    private void openSettings() {
        try {
            Intent i = new Intent(this, SettingsActivity.class);
            startActivityForResult(i, REQ_SETTINGS);
            int[] enter = tm.getOpenAnimRes();
            overridePendingTransition(enter[0], enter[1]);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open Settings: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private Rect rectOf(View v) {
        Rect r = new Rect();
        if (v != null) v.getGlobalVisibleRect(r);
        return r;
    }

    private void bindOrConfigureWidget(AppWidgetProviderInfo info) {
        try {
            int widgetId = appWidgetHost.allocateAppWidgetId();
            boolean allowed = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider);
            if (!allowed) {
                Intent bindIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
                startActivityForResult(bindIntent, REQ_BIND_WIDGET);
                return;
            }
            finishAddingWidget(widgetId, info);
        } catch (Exception e) {
            Toast.makeText(this, "Could not add widget", Toast.LENGTH_SHORT).show();
        }
    }

    private void finishAddingWidget(int widgetId, AppWidgetProviderInfo info) {
        if (info != null && info.configure != null) {
            try {
                Intent cfg = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
                cfg.setComponent(info.configure);
                cfg.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                startActivityForResult(cfg, REQ_CONFIG_WIDGET);
                return;
            } catch (Exception ignored) {}
        }
        widgetEntries.add(new WidgetEntry("system", widgetId));
        saveWidgets();
        rebuildWorkspaceUI();
        Toast.makeText(this, "Widget added! Long-press to remove.", Toast.LENGTH_SHORT).show();
    }

    private void applyThemeAndPerfSettings() {
        ThemeManager.ThemeSpec spec = tm.getActiveTheme();
        int accent = spec.accentColor;
        int sec = spec.secondaryColor;

        wallpaperView.applyThemeManager(tm);
        liveSceneView.applyTheme(accent, sec);
        liveSceneView.setLiveFxEnabled(tm.isLiveFxEnabled());
        indicator.setAccentColor(accent);
        morphDock.applyConfig(accent, tm.getDockStyle(), tm.getDockGlassAlpha(), tm.getDockRadiusDp());
        pager.setTransitionMode(tm.getTransitionMode());
        folderOverlay.applyTheme(accent, sec, tm.getIconShape());
        appDrawer.applyTheme(accent, sec, tm.getIconShape());
        widgetPicker.applyTheme(accent);
        dockAppPicker.applyTheme(accent);
        if (appActionMenu != null) appActionMenu.applyTheme(accent);
        windowsShade.applyTheme(accent);
        windowsShade.setBatteryPct(batteryPct);
        topPullHandle.setVisibility(tm.isWindowsShadeEnabled() ? View.VISIBLE : View.GONE);
        longPressSheet.applyTheme(accent);
        applyStatusBarVisibility();
        syncGlobalShadeService();

        GradientDrawable doneBg = new GradientDrawable();
        doneBg.setColor(Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
        doneBg.setCornerRadius(dp(18));
        doneBg.setStroke(dp(1), accent);
        editDoneBtn.setBackground(doneBg);
        editDoneBtn.setTextColor(accent);
    }

    private void applyStatusBarVisibility() {
        try {
            Window window = getWindow();
            View decor = window.getDecorView();
            boolean hide = tm.isHideSystemStatusBar();

            if (statusScrim != null) {
                statusScrim.setVisibility(hide ? View.GONE : View.VISIBLE);
            }

            if (hide) {
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && window.peekDecorView() != null) {
                    window.setDecorFitsSystemWindows(false);
                    android.view.WindowInsetsController ctrl = window.getInsetsController();
                    if (ctrl != null) {
                        ctrl.hide(android.view.WindowInsets.Type.statusBars());
                        ctrl.setSystemBarsBehavior(
                                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    }
                } else {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                }
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                    window.setStatusBarColor(Color.TRANSPARENT);
                    window.setNavigationBarColor(Color.TRANSPARENT);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && window.peekDecorView() != null) {
                    window.setDecorFitsSystemWindows(false);
                    android.view.WindowInsetsController ctrl = window.getInsetsController();
                    if (ctrl != null) {
                        ctrl.show(android.view.WindowInsets.Type.statusBars()
                                | android.view.WindowInsets.Type.navigationBars());
                        // Crisp white icons (clock, network, Wi-Fi, battery %) on dark launcher backdrop
                        ctrl.setSystemBarsAppearance(0,
                                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    }
                } else {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                }
            }
        } catch (Throwable ignored) {}
    }

    private void syncGlobalShadeService() {
        Intent svc = new Intent(this, com.nextlauncher3d.notif.WindowsShadeOverlayService.class);
        boolean canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || android.provider.Settings.canDrawOverlays(this);
        try {
            if (tm.isGlobalShadeEnabled() && canOverlay) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
                else startService(svc);
            } else {
                stopService(svc);
            }
        } catch (Exception ignored) {}
    }

    private void configureEdgeToEdgeWindow() {
        Window window = getWindow();
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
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

        // Guarantee at least 2 swipeable pages so 3D page transitions ALWAYS work!
        if (pages.size() < 2) {
            pages.add(new ArrayList<>());
        }

        appDrawer.setApps(allApps);
        applyDockCustomApps();
        rebuildWorkspaceUI();
    }

    private void applyDockCustomApps() {
        LauncherItem[] slots = new LauncherItem[5];
        for (int i = 0; i < 5; i++) {
            String savedId = tm.getDockSlotAppId(i);
            if (savedId != null && !savedId.isEmpty()) {
                for (LauncherItem app : allApps) {
                    if (savedId.equals(app.id)) {
                        slots[i] = app;
                        break;
                    }
                }
            }
        }
        morphDock.setCustomItems(slots);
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
            pageRoot.setClipToPadding(false);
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
                clockWidget.setOnLongClickListener(v -> { longPressSheet.open(); return true; });
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(164));
                cLp.bottomMargin = dp(8);
                pageRoot.addView(clockWidget, cLp);

                // Render added widgets (built-in or real Android AppWidgetHostView!)
                for (int wi = 0; wi < widgetEntries.size(); wi++) {
                    final WidgetEntry entry = widgetEntries.get(wi);
                    View wView = createWidgetView(entry, accent);
                    if (wView != null) {
                        final int wIdx = wi;
                        wView.setOnLongClickListener(v -> {
                            removeWidgetAt(wIdx);
                            return true;
                        });
                        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                entry.type.equals("system") ? dp(110) : LinearLayout.LayoutParams.WRAP_CONTENT);
                        wLp.bottomMargin = dp(8);
                        pageRoot.addView(wView, wLp);
                    }
                }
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
                iv.setOnDeleteClickListener(v -> removeFromHomeOnly(item, iv));
                iv.setOnLongClickListener(v -> {
                    if (isEditMode) {
                        return startIconDrag(item, iv, pageIndex, slotIndex);
                    }
                    sfx.playPickup();
                    boolean canLeft = (pageIndex > 0) || (slotIndex > 0);
                    boolean canRight = (pageIndex < pages.size() - 1) || (slotIndex < pages.get(pageIndex).size() - 1);
                    appActionMenu.showForItem(item, iv, rectOf(iv), canLeft, canRight);
                    return true;
                });
                iv.setOnDragListener((v, event) -> handleSlotDrag(event, pageIndex, slotIndex, item, iv));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                lp.height = dp(showLabels ? 96 : 78);
                lp.bottomMargin = dp(6);
                grid.addView(iv, lp);
                activeWorkspaceIcons.add(iv);

                if (isEditMode) iv.startAnimation(ShakeAnim.createEditModeWobble(2.8f, s + p));
            }

            if (p == 1 && pageItems.isEmpty()) {
                TextView emptyHint = new TextView(this);
                emptyHint.setText("Swipe left/right to enjoy 3D transitions!\n\nLong-press anywhere to add Widgets,\nchange Wallpaper, or open Settings.");
                emptyHint.setTextColor(Color.parseColor("#B8D4F0"));
                emptyHint.setTextSize(13f);
                emptyHint.setGravity(Gravity.CENTER);
                emptyHint.setPadding(dp(24), dp(80), dp(24), dp(40));
                pageRoot.addView(emptyHint, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }

            pageRoot.setOnClickListener(v -> { if (isEditMode) setEditMode(false); });
            pageRoot.setOnLongClickListener(v -> {
                sfx.playTap();
                longPressSheet.open();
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

    private View createWidgetView(WidgetEntry entry, int accent) {
        if (WidgetPickerOverlayView.BUILTIN_RAM.equals(entry.type)) {
            return BuiltInWidgets.createRamWidget(this, accent);
        }
        if (WidgetPickerOverlayView.BUILTIN_QUICK.equals(entry.type)) {
            return BuiltInWidgets.createQuickControlsWidget(this, accent,
                    () -> appDrawer.open(true, rectOf(morphDock.getTabView(3))),
                    this::openSettings);
        }
        if ("system".equals(entry.type) && entry.appWidgetId >= 0) {
            try {
                AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(entry.appWidgetId);
                if (info == null) return null;
                AppWidgetHostView hostView = appWidgetHost.createView(this, entry.appWidgetId, info);
                hostView.setAppWidget(entry.appWidgetId, info);
                return hostView;
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private void removeWidgetAt(int idx) {
        if (idx < 0 || idx >= widgetEntries.size()) return;
        WidgetEntry removed = widgetEntries.remove(idx);
        if ("system".equals(removed.type) && removed.appWidgetId >= 0) {
            try { appWidgetHost.deleteAppWidgetId(removed.appWidgetId); } catch (Exception ignored) {}
        }
        saveWidgets();
        rebuildWorkspaceUI();
        Toast.makeText(this, "Widget removed", Toast.LENGTH_SHORT).show();
    }

    private void saveWidgets() {
        try {
            JSONArray arr = new JSONArray();
            for (WidgetEntry e : widgetEntries) {
                JSONObject o = new JSONObject();
                o.put("type", e.type);
                o.put("id", e.appWidgetId);
                arr.put(o);
            }
            tm.setSavedWidgetsJson(arr.toString());
        } catch (Exception ignored) {}
    }

    private void loadSavedWidgets() {
        widgetEntries.clear();
        String raw = tm.getSavedWidgetsJson();
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                widgetEntries.add(new WidgetEntry(o.optString("type"), o.optInt("id", -1)));
            }
        } catch (Exception ignored) {}
    }

    private void onWorkspaceIconClick(LauncherItem item, IconView iv) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastLaunchTapMs < 260L) return;
        if (isEditMode) { iv.playElasticPop(0); return; }

        Rect r = rectOf(iv);
        if (liveSceneView != null) liveSceneView.triggerPulse(r.exactCenterX(), r.exactCenterY());

        if (item.isFolder()) {
            lastLaunchTapMs = now;
            sfx.playDrawer();
            folderOverlay.open(item, r);
        } else {
            launchAppWithAnimation(item, iv);
        }
    }

    private void launchAppWithAnimation(LauncherItem item, View sourceView) {
        if (item == null) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastLaunchTapMs < 260L) return;
        lastLaunchTapMs = now;

        sfx.playTap();
        Rect srcRect = rectOf(sourceView);
        long openDur = tm.getAppOpenDurationMs();

        launchOverlay.playOpen(srcRect, item.icon, tm, () -> {
            boolean started = false;
            int[] anims = tm.getOpenAnimRes();
            Bundle opts = null;
            try {
                opts = ActivityOptions.makeCustomAnimation(this, anims[0], anims[1]).toBundle();
            } catch (Exception ignored) {}

            // 1. Explicit component launch (fastest & works for multi-activity apps)
            if (item.packageName != null && item.activityName != null && !item.activityName.isEmpty()) {
                try {
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setComponent(new ComponentName(item.packageName, item.activityName));
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    startActivity(intent, opts);
                    started = true;
                } catch (Exception ignored) {}
            }
            // 2. Fallback: Explicit component without ActivityOptions
            if (!started && item.packageName != null && item.activityName != null && !item.activityName.isEmpty()) {
                try {
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setComponent(new ComponentName(item.packageName, item.activityName));
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    startActivity(intent);
                    started = true;
                } catch (Exception ignored) {}
            }
            // 3. Fallback: PackageManager default launch intent
            if (!started && item.packageName != null) {
                try {
                    Intent fallback = getPackageManager().getLaunchIntentForPackage(item.packageName);
                    if (fallback != null) {
                        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(fallback);
                        started = true;
                    }
                } catch (Exception ignored) {}
            }

            if (!started) {
                launchOverlay.forceHide();
                Toast.makeText(this, "Cannot open " + item.title, Toast.LENGTH_SHORT).show();
            } else {
                // If target app failed to take foreground for any OS reason, auto-clear overlay cleanly
                launchOverlay.scheduleSafetyAutoHide(Math.max(1200L, openDur + 600L), () -> !isActivityPaused);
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
                if (targetItem != draggedItem) targetView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120L).start();
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                targetView.animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
                return true;
            case DragEvent.ACTION_DROP:
                targetView.setScaleX(1f); targetView.setScaleY(1f);
                if (draggedItem != null && draggedItem != targetItem && draggedFromPage == targetPage && draggedFromSlot >= 0) {
                    List<LauncherItem> list = pages.get(targetPage);
                    if (draggedFromSlot < list.size() && targetSlot < list.size()) {
                        sfx.playDrop();
                        if (!targetItem.isFolder() && !draggedItem.isFolder()) {
                            List<LauncherItem> kids = new ArrayList<>();
                            kids.add(targetItem); kids.add(draggedItem);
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
                    draggedView = null; draggedItem = null;
                    draggedFromPage = -1; draggedFromSlot = -1;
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
                dropZone.setScaleX(1f); dropZone.setScaleY(1f);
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

    private void moveItemByStep(LauncherItem item, int direction) {
        int foundPage = -1, foundSlot = -1;
        for (int p = 0; p < pages.size(); p++) {
            int idx = pages.get(p).indexOf(item);
            if (idx >= 0) { foundPage = p; foundSlot = idx; break; }
        }
        if (foundPage < 0) return;
        List<LauncherItem> curList = pages.get(foundPage);
        int targetSlot = foundSlot + direction;

        if (targetSlot >= 0 && targetSlot < curList.size()) {
            curList.remove(foundSlot);
            curList.add(targetSlot, item);
            sfx.playDrop();
            repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI();
            return;
        }
        // Move across pages seamlessly if at start/end of current page
        int targetPage = foundPage + direction;
        if (targetPage >= 0 && targetPage < pages.size()) {
            curList.remove(foundSlot);
            List<LauncherItem> dstList = pages.get(targetPage);
            if (direction < 0) dstList.add(item);
            else dstList.add(0, item);
            sfx.playDrop();
            repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI();
            pager.snapToPage(targetPage);
        }
    }

    private void removeFromHomeOnly(LauncherItem item, View iv) {
        sfx.playDelete();
        if (iv != null) {
            iv.animate().scaleX(0.05f).scaleY(0.05f).alpha(0f).setDuration(220L)
                    .withEndAction(() -> {
                        removeWorkspaceItem(item);
                        repo.saveWorkspaceLayout(pages);
                        rebuildWorkspaceUI();
                        Toast.makeText(this, "Removed " + item.title + " from Home", Toast.LENGTH_SHORT).show();
                    }).start();
        } else {
            removeWorkspaceItem(item);
            repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI();
            Toast.makeText(this, "Removed " + item.title + " from Home", Toast.LENGTH_SHORT).show();
        }
    }

    private void openAppInfo(LauncherItem item) {
        if (item == null || item.packageName == null || item.packageName.isEmpty()) return;
        try {
            Intent info = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + item.packageName));
            info.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(info);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open App Info", Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstallApp(LauncherItem item) {
        if (item == null || item.isFolder() || item.packageName == null) return;
        try {
            Intent uninstall = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + item.packageName));
            uninstall.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(uninstall);
        } catch (Exception e) {
            Toast.makeText(this, "Could not launch uninstall", Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteItem(LauncherItem item, IconView iv) {
        sfx.playDelete();
        iv.animate().scaleX(0.05f).scaleY(0.05f).alpha(0f).setDuration(240L)
                .withEndAction(() -> {
                    removeWorkspaceItem(item);
                    repo.saveWorkspaceLayout(pages);
                    rebuildWorkspaceUI();
                    if (!item.isFolder() && !item.isSystemApp) {
                        uninstallApp(item);
                    } else {
                        Toast.makeText(this, "Removed " + item.title, Toast.LENGTH_SHORT).show();
                    }
                }).start();
    }

    private void setEditMode(boolean enabled) {
        this.isEditMode = enabled;
        editDoneBtn.setText(enabled ? "✓  DONE  (Hold & Drag to Move)" : "✓  DONE EDITING");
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
                widgetEntries.clear();
                saveWidgets();
                loadAppsAndBuildWorkspace(true);
            } else {
                applyThemeAndPerfSettings();
                rebuildWorkspaceUI();
            }
            if (data != null && data.getBooleanExtra(SettingsActivity.EXTRA_OPEN_WIDGETS, false)) {
                pager.postDelayed(() -> widgetPicker.open(), 220L);
            }
        } else if (requestCode == REQ_BIND_WIDGET && data != null) {
            int wid = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (resultCode == RESULT_OK && wid >= 0) {
                finishAddingWidget(wid, appWidgetManager.getAppWidgetInfo(wid));
            } else if (wid >= 0) {
                appWidgetHost.deleteAppWidgetId(wid);
            }
        } else if (requestCode == REQ_CONFIG_WIDGET && data != null) {
            int wid = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (resultCode == RESULT_OK && wid >= 0) {
                widgetEntries.add(new WidgetEntry("system", wid));
                saveWidgets();
                rebuildWorkspaceUI();
            } else if (wid >= 0) {
                appWidgetHost.deleteAppWidgetId(wid);
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!tm.isTiltParallax() || event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        float tx = Math.max(-1f, Math.min(1f, -event.values[0] / 7.5f));
        float ty = Math.max(-1f, Math.min(1f, (event.values[1] - 4.5f) / 7.5f));
        smoothTiltX += (tx - smoothTiltX) * 0.08f;
        smoothTiltY += (ty - smoothTiltY) * 0.08f;
        wallpaperView.setTilt(smoothTiltX, smoothTiltY);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onStart() {
        super.onStart();
        try { appWidgetHost.startListening(); } catch (Exception ignored) {}
    }

    @Override
    protected void onStop() {
        try { appWidgetHost.stopListening(); } catch (Exception ignored) {}
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isActivityPaused = false;
        try { applyThemeAndPerfSettings(); } catch (Exception ignored) {}
        if (allApps.isEmpty()) {
            try { loadAppsAndBuildWorkspace(false); } catch (Exception ignored) {}
        } else {
            applyDockCustomApps();
        }
        if (clockWidget != null) clockWidget.setTicking(true);
        if (liveSceneView != null) liveSceneView.setActive(true);
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(batteryReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(batteryReceiver, f);
            }
        } catch (Exception ignored) {}
        try {
            if (sensorManager != null && accelSensor != null && tm.isTiltParallax()) {
                sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI);
            }
        } catch (Exception ignored) {}
        if (launchOverlay != null && launchOverlay.hasPendingClose()) {
            int[] close = tm.getCloseAnimRes();
            try { overridePendingTransition(close[0], close[1]); } catch (Exception ignored) {}
            launchOverlay.playClose(tm, this::playElasticWave);
        } else if (launchOverlay != null && launchOverlay.getVisibility() == View.VISIBLE) {
            launchOverlay.forceHide();
        }
    }

    @Override
    protected void onPause() {
        isActivityPaused = true;
        if (sensorManager != null) {
            try { sensorManager.unregisterListener(this); } catch (Exception ignored) {}
        }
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
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // ONLY intercept Windows Shade pull-down when the finger STARTS in the very top strip!
        // Normal taps & gestures on app icons, widgets, and dock buttons pass through 100% untouched.
        if (tm != null && tm.isWindowsShadeEnabled()
                && windowsShade != null && !windowsShade.isOpen()
                && !appDrawer.isOpen() && !folderOverlay.isOpen()
                && !widgetPicker.isOpen() && !dockAppPicker.isOpen()
                && !longPressSheet.isOpen() && !appActionMenu.isOpen() && !isEditMode) {
            int topStripLimit = Math.max(dp(44), liveTopInset + dp(40));
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pullDownX = ev.getRawX();
                    pullDownY = ev.getRawY();
                    pullingShade = false;
                    if (pullVelocity != null) {
                        pullVelocity.recycle();
                        pullVelocity = null;
                    }
                    if (pullDownY <= topStripLimit) {
                        pullVelocity = VelocityTracker.obtain();
                        pullVelocity.addMovement(ev);
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (pullDownY <= topStripLimit) {
                        if (pullVelocity != null) pullVelocity.addMovement(ev);
                        float dx = Math.abs(ev.getRawX() - pullDownX);
                        float dy = ev.getRawY() - pullDownY;
                        if (!pullingShade && dy > dp(24) && dy > dx * 1.8f) {
                            pullingShade = true;
                            windowsShade.beginPullDrag();
                            MotionEvent cancel = MotionEvent.obtain(ev);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                        }
                        if (pullingShade) {
                            windowsShade.updatePullDrag(dy);
                            return true;
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (pullingShade) {
                        float vy = 0f;
                        if (pullVelocity != null) {
                            pullVelocity.addMovement(ev);
                            pullVelocity.computeCurrentVelocity(1000);
                            vy = pullVelocity.getYVelocity();
                            pullVelocity.recycle();
                            pullVelocity = null;
                        }
                        windowsShade.endPullDrag(ev.getRawY() - pullDownY, vy);
                        pullingShade = false;
                        return true;
                    }
                    if (pullVelocity != null) {
                        pullVelocity.recycle();
                        pullVelocity = null;
                    }
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onBackPressed() {
        if (appActionMenu != null && appActionMenu.isOpen()) appActionMenu.close();
        else if (windowsShade.isOpen()) windowsShade.close();
        else if (dockAppPicker.isOpen()) dockAppPicker.close();
        else if (widgetPicker.isOpen()) widgetPicker.close();
        else if (longPressSheet.isOpen()) longPressSheet.close();
        else if (folderOverlay.isOpen()) folderOverlay.close();
        else if (appDrawer.isOpen()) appDrawer.close();
        else if (isEditMode) setEditMode(false);
        else pager.snapToPage(0);
    }

    private FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }

    private int getNavBarHeight() {
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(16);
    }
}
