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
import android.widget.ScrollView;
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
import com.nextlauncher3d.ui.DiscoverPageView;
import com.nextlauncher3d.ui.FolderOverlayView;
import com.nextlauncher3d.ui.HomeLongPressSheet;
import com.nextlauncher3d.ui.IconView;
import com.nextlauncher3d.ui.LiveSceneView;
import com.nextlauncher3d.ui.MorphDockView;
import com.nextlauncher3d.ui.PageIndicatorView;
import com.nextlauncher3d.ui.PageOverviewOverlayView;
import com.nextlauncher3d.ui.WallpaperBackdropView;
import com.nextlauncher3d.ui.WidgetEditFrame;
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
    private static final int REQ_PICK_WALLPAPER_DIRECT = 3004;
    private static final int REQ_CROP_WALLPAPER = 3005;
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
    private PageOverviewOverlayView pageOverview;
    private DiscoverPageView discoverPage;

    private final List<LauncherItem> allApps = new ArrayList<>();
    private final List<List<LauncherItem>> pages = new ArrayList<>();
    private final List<IconView> activeWorkspaceIcons = new ArrayList<>();
    private final List<ClockWidgetView> activeClockWidgets = new ArrayList<>();
    private final List<WidgetEntry> widgetEntries = new ArrayList<>();

    private boolean isEditMode = false;
    private boolean isActivityPaused = false;
    private boolean hasJumpedToDefault = false;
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
    private volatile boolean syncingApps = false;
    private WidgetEditFrame activeWidgetEdit = null;
    private long lastDragEdgeFlipMs = 0L;
    private boolean dragDropped = false;
    private boolean dragMovedFar = false;
    private float dragStartRawX = 0f, dragStartRawY = 0f;

    private static final class WidgetEntry {
        final String type; // "builtin_clock", "builtin_ram", "builtin_quick", or "system"
        final int appWidgetId;
        int pageIndex;
        float offsetXDp = 0f;
        float offsetYDp = 0f;
        int widthDp = 0;   // 0 = full width default
        int heightDp = 0;  // 0 = auto default height
        WidgetEntry(String type, int appWidgetId, int pageIndex) {
            this.type = type;
            this.appWidgetId = appWidgetId;
            this.pageIndex = Math.max(0, pageIndex);
        }
    }

    private void exitActiveWidgetEdit() {
        if (activeWidgetEdit != null) {
            activeWidgetEdit.setEditing(false);
            activeWidgetEdit = null;
            if (pager != null) pager.setDragLocked(isEditMode);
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
                for (ClockWidgetView cw : activeClockWidgets) cw.setBatteryState(batteryPct, isCharging);
            }
        }
    };

    private final BroadcastReceiver packageChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getData() == null) return;
            String pkg = intent.getData().getSchemeSpecificPart();
            String action = intent.getAction();
            boolean replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false);
            if ((Intent.ACTION_PACKAGE_REMOVED.equals(action) || Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(action)) && !replacing) {
                pruneRemovedPackage(pkg);
            } else if (Intent.ACTION_PACKAGE_ADDED.equals(action) || Intent.ACTION_PACKAGE_REPLACED.equals(action)) {
                syncInstalledAppsLive();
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
        pager.setScrollStateCallbacks(
                () -> { if (liveSceneView != null) liveSceneView.setPausedByInteraction(true); },
                () -> {
                    if (liveSceneView != null) {
                        boolean onDiscover = (discoverOffset() == 1 && pager.getCurrentPage() == 0);
                        liveSceneView.setPausedByInteraction(onDiscover);
                    }
                });
        pager.setOnPageScrollListener(new WorkspacePagerView.OnPageScrollListener() {
            @Override public void onPageScrolled(float pageOffset) {
                indicator.setPosition(pageOffset);
                float total = Math.max(1, pages.size() + discoverOffset());
                float centered = pageOffset - (total - 1) * 0.5f;
                wallpaperView.setPageParallax(centered);
                liveSceneView.setPageParallax(centered);
            }
            @Override public void onPageSettled(int pageIndex) {
                sfx.playSwipe();
                boolean onDiscover = (discoverOffset() == 1 && pageIndex == 0);
                if (liveSceneView != null) liveSceneView.setPausedByInteraction(onDiscover);
                if (onDiscover && discoverPage != null) {
                    discoverPage.ensureLoaded();
                }
            }
        });
        chrome.addView(pager, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        indicator = new PageIndicatorView(this);
        indicator.setClickable(true);
        indicator.setFocusable(true);
        indicator.setContentDescription("Manage Home Pages");
        indicator.setOnClickListener(v -> {
            sfx.playTap();
            openPageOverview();
        });
        chrome.addView(indicator, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(26)));

        morphDock = new MorphDockView(this);
        morphDock.setListener(new MorphDockView.Listener() {
            @Override public void onDefaultSlotTap(int slotIndex) {
                if (slotIndex == 0) {
                    sfx.playTap();
                    if (folderOverlay.isOpen()) folderOverlay.close();
                    if (appDrawer.isOpen()) appDrawer.close();
                    if (pageOverview != null && pageOverview.isOpen()) pageOverview.close();
                    snapToUserPage(safeDefaultPage());
                } else if (slotIndex == 1) {
                    sfx.playTap();
                    openDialer();
                } else if (slotIndex == 2) {
                    if (tm.getHomeMode() == ThemeManager.HOME_MODE_ALL_ON_HOME) {
                        sfx.playTap();
                        openPageOverview();
                    } else {
                        sfx.playDrawer();
                        if (appDrawer.isOpen()) appDrawer.close();
                        else appDrawer.open(false, rectOf(morphDock.getTabView(2)));
                    }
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
                addItemToPageOrNext(child, currentUserPage());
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
                int target = addItemToPageOrNext(item, currentUserPage());
                repo.saveWorkspaceLayout(pages);
                rebuildWorkspaceUI(target);
                if (appDrawer != null && appDrawer.isOpen()) appDrawer.close();
                Toast.makeText(LauncherActivity.this, "Added " + item.title + " to Page " + (target + 1), Toast.LENGTH_SHORT).show();
            }
            @Override public void onClosed() {
                morphDock.selectTab(0, true);
            }
        });
        root.addView(appDrawer, matchParent());

        longPressSheet = new HomeLongPressSheet(this);
        longPressSheet.setListener(new HomeLongPressSheet.Listener() {
            @Override public void onPages() { openPageOverview(); }
            @Override public void onAddWidget() { openWidgetPickerSafely(); }
            @Override public void onWallpaper() { pickGalleryWallpaperDirect(); }
            @Override public void onSettings() { openSettings(); }
        });
        root.addView(longPressSheet, matchParent());

        widgetPicker = new WidgetPickerOverlayView(this);
        widgetPicker.setListener(new WidgetPickerOverlayView.Listener() {
            @Override public void onBuiltInSelected(String type) {
                int targetPage = currentUserPage();
                widgetEntries.add(new WidgetEntry(type, -1, targetPage));
                saveWidgets();
                rebuildWorkspaceUI(targetPage);
                Toast.makeText(LauncherActivity.this, "Widget added to Page " + (targetPage + 1) + "! Long-press to remove.", Toast.LENGTH_SHORT).show();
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
            @Override public void onMoveToPage(LauncherItem item, int targetPage) {
                moveItemToPage(item, targetPage);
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

        pageOverview = new PageOverviewOverlayView(this);
        pageOverview.setListener(new PageOverviewOverlayView.Listener() {
            @Override public void onJumpToPage(int pageIndex) {
                snapToUserPage(pageIndex);
            }
            @Override public void onSetDefaultPage(int pageIndex) {
                tm.setDefaultHomePage(pageIndex);
                indicator.setDefaultPage(safeDefaultPage() + discoverOffset());
                refreshPageOverview();
                Toast.makeText(LauncherActivity.this, "Page " + (pageIndex + 1) + " set as Default Home 🏠", Toast.LENGTH_SHORT).show();
            }
            @Override public void onDeletePage(int pageIndex) {
                deleteHomePage(pageIndex);
            }
            @Override public void onAddNewPage() {
                addNewHomePage();
            }
        });
        root.addView(pageOverview, matchParent());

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

        try {
            IntentFilter pkgFilter = new IntentFilter();
            pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
            pkgFilter.addDataScheme("package");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(packageChangeReceiver, pkgFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(packageChangeReceiver, pkgFilter);
            }
        } catch (Exception ignored) {}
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

    private void openWidgetPickerSafely() {
        try {
            if (widgetPicker == null) {
                Toast.makeText(this, "Widget picker unavailable", Toast.LENGTH_SHORT).show();
                return;
            }
            widgetPicker.bringToFront();
            widgetPicker.open();
        } catch (Throwable t) {
            Toast.makeText(this, "Unable to open Widgets: " + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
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
        int targetPage = currentUserPage();
        widgetEntries.add(new WidgetEntry("system", widgetId, targetPage));
        saveWidgets();
        rebuildWorkspaceUI(targetPage);
        Toast.makeText(this, "Widget added to Page " + (targetPage + 1) + "! Long-press to remove.", Toast.LENGTH_SHORT).show();
    }

    private void applyThemeAndPerfSettings() {
        ThemeManager.ThemeSpec spec = tm.getActiveTheme();
        int accent = spec.accentColor;
        int sec = spec.secondaryColor;

        wallpaperView.applyThemeManager(tm);
        liveSceneView.applyTheme(accent, sec);
        liveSceneView.setLiveFxEnabled(tm.isLiveFxEnabled());
        indicator.setAccentColor(accent);
        indicator.setHasDiscoverPage(tm.isDiscoverPageEnabled());
        indicator.setDefaultPage(safeDefaultPage() + discoverOffset());
        morphDock.setDrawerModeEnabled(tm.getHomeMode() == ThemeManager.HOME_MODE_DRAWER);
        morphDock.applyConfig(accent, tm.getDockStyle(), tm.getDockGlassAlpha(), tm.getDockRadiusDp());
        pager.setTransitionMode(tm.getTransitionMode());
        folderOverlay.applyTheme(accent, sec, tm.getIconShape());
        appDrawer.applyTheme(accent, sec, tm.getIconShape());
        widgetPicker.applyTheme(accent);
        dockAppPicker.applyTheme(accent);
        if (appActionMenu != null) appActionMenu.applyTheme(accent);
        if (pageOverview != null) pageOverview.applyTheme(accent);
        if (discoverPage != null) discoverPage.applyTheme(accent);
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
        } else if (tm.getHomeMode() == ThemeManager.HOME_MODE_ALL_ON_HOME) {
            // No App Drawer Mode: neatly group ALL installed apps into category folders on Page 2+
            // while keeping Page 1 as a clean empty Default Home!
            pages.addAll(repo.buildSmartGroupedPages(allApps));
            tm.setDefaultHomePage(0);
            repo.saveWorkspaceLayout(pages);
            widgetEntries.clear();
            widgetEntries.add(new WidgetEntry(WidgetPickerOverlayView.BUILTIN_CLOCK, -1, 1));
            saveWidgets();
        } else {
            // Standard Mode (With App Drawer):
            // Page 1 (Default Home): 100% EMPTY clean canvas for your wallpaper!
            // Page 2: Removable Orbital Clock HUD widget + 4 starter apps
            List<LauncherItem> page0 = new ArrayList<>();
            List<LauncherItem> page1 = new ArrayList<>();
            for (int i = 0; i < Math.min(4, allApps.size()); i++) {
                page1.add(allApps.get(i));
            }
            pages.add(page0);
            pages.add(page1);
            tm.setDefaultHomePage(0);
            repo.saveWorkspaceLayout(pages);

            widgetEntries.clear();
            widgetEntries.add(new WidgetEntry(WidgetPickerOverlayView.BUILTIN_CLOCK, -1, 1));
            saveWidgets();
        }

        if (pages.isEmpty()) {
            pages.add(new ArrayList<>());
        }
        int def = safeDefaultPage();
        tm.setDefaultHomePage(def);

        appDrawer.setApps(allApps);
        applyDockCustomApps();
        rebuildWorkspaceUI();

        if (!hasJumpedToDefault || forceReset) {
            hasJumpedToDefault = true;
            int rawTarget = def + discoverOffset();
            pager.jumpToPage(rawTarget);
            indicator.setPosition(rawTarget);
        }
    }

    private void pruneRemovedPackage(String removedPkg) {
        if (removedPkg == null || removedPkg.isEmpty()) return;
        runOnUiThread(() -> {
            allApps.removeIf(it -> removedPkg.equals(it.packageName));
            boolean layoutChanged = false;
            for (List<LauncherItem> page : pages) {
                for (int i = page.size() - 1; i >= 0; i--) {
                    LauncherItem it = page.get(i);
                    if (it.isFolder()) {
                        if (it.children.removeIf(c -> removedPkg.equals(c.packageName))) {
                            layoutChanged = true;
                            if (it.children.size() == 1) page.set(i, it.children.get(0));
                            else if (it.children.isEmpty()) page.remove(i);
                        }
                    } else if (removedPkg.equals(it.packageName)) {
                        page.remove(i);
                        layoutChanged = true;
                    }
                }
            }
            // Clear from any custom Dock slot
            for (int s = 0; s < 5; s++) {
                String slotId = tm.getDockSlotAppId(s);
                if (slotId != null && slotId.startsWith(removedPkg + "/")) {
                    tm.setDockSlotAppId(s, null);
                }
            }
            com.nextlauncher3d.perf.PerformanceEngine.get().clearCaches();
            appDrawer.setApps(allApps);
            applyDockCustomApps();
            if (layoutChanged) repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI();
        });
    }

    private void syncInstalledAppsLive() {
        if (syncingApps) return;
        syncingApps = true;
        new Thread(() -> {
            final List<LauncherItem> fresh;
            final java.util.Set<String> validIds = new java.util.HashSet<>();
            try {
                fresh = repo.loadInstalledApps();
                for (LauncherItem it : fresh) validIds.add(it.id);
            } catch (Throwable t) {
                syncingApps = false;
                return;
            }
            runOnUiThread(() -> {
                try {
                    if (isDestroyed()) return;
                    boolean changedCount = (fresh.size() != allApps.size());
                    boolean layoutChanged = false;
                    for (List<LauncherItem> page : pages) {
                        for (int i = page.size() - 1; i >= 0; i--) {
                            LauncherItem it = page.get(i);
                            if (it.isFolder()) {
                                if (it.children.removeIf(c -> !validIds.contains(c.id))) {
                                    layoutChanged = true;
                                    if (it.children.size() == 1) page.set(i, it.children.get(0));
                                    else if (it.children.isEmpty()) page.remove(i);
                                }
                            } else if (!validIds.contains(it.id)) {
                                page.remove(i);
                                layoutChanged = true;
                            }
                        }
                    }
                    // Clear any dead Dock slot
                    for (int s = 0; s < 5; s++) {
                        String slotId = tm.getDockSlotAppId(s);
                        if (slotId != null && !validIds.contains(slotId)) {
                            tm.setDockSlotAppId(s, null);
                            changedCount = true;
                        }
                    }

                    if (changedCount || layoutChanged) {
                        allApps.clear();
                        allApps.addAll(fresh);
                        com.nextlauncher3d.perf.PerformanceEngine.get().clearCaches();
                        appDrawer.setApps(allApps);
                        applyDockCustomApps();
                        if (layoutChanged) repo.saveWorkspaceLayout(pages);
                        rebuildWorkspaceUI();
                    }
                } finally {
                    syncingApps = false;
                }
            });
        }, "NextLauncher-AppSync").start();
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
        rebuildWorkspaceUI(-1);
    }

    private void rebuildWorkspaceUI(int forceTargetUserPage) {
        int off = discoverOffset();
        int prevUserPage = (forceTargetUserPage >= 0) ? forceTargetUserPage : currentUserPage();
        for (ClockWidgetView cw : activeClockWidgets) cw.setTicking(false);
        activeClockWidgets.clear();
        clockWidget = null;

        pager.removeAllViews();
        activeWorkspaceIcons.clear();
        activeWidgetEdit = null;
        pager.setDragLocked(isEditMode);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = Math.max(dp(48), (screenW - dp(24)) / COLS);
        boolean showLabels = tm.isShowLabels();
        int shape = tm.getIconShape();
        int accent = tm.getAccentColor();
        int sec = tm.getSecondaryColor();

        // Optional -1 Google Discover Page (left of Page 1!)
        if (off == 1) {
            if (discoverPage == null) {
                discoverPage = new DiscoverPageView(this);
            }
            discoverPage.applyTheme(accent);
            pager.addView(discoverPage);
        }

        for (int p = 0; p < pages.size(); p++) {
            final int pageIdx = p;
            ScrollView pageScroll = new ScrollView(this);
            pageScroll.setFillViewport(true);
            pageScroll.setVerticalScrollBarEnabled(false);
            pageScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            pageScroll.setClipChildren(false);
            pageScroll.setClipToPadding(false);

            LinearLayout pageRoot = new LinearLayout(this);
            pageRoot.setOrientation(LinearLayout.VERTICAL);
            pageRoot.setClipChildren(false);
            pageRoot.setClipToPadding(false);
            pageRoot.setPadding(dp(12), dp(2), dp(12), dp(12));

            // Render ONLY widgets belonging to this page inside interactive free-move/resize frames!
            final float dens = getResources().getDisplayMetrics().density;
            int widgetsOnThisPage = 0;
            for (int wi = 0; wi < widgetEntries.size(); wi++) {
                final WidgetEntry entry = widgetEntries.get(wi);
                if (entry.pageIndex != p) continue;
                final View wView = createWidgetView(entry, accent, sec);
                if (wView != null) {
                    widgetsOnThisPage++;
                    final int wIdx = wi;
                    int defaultH;
                    if (WidgetPickerOverlayView.BUILTIN_CLOCK.equals(entry.type)) {
                        defaultH = dp(164);
                    } else if ("system".equals(entry.type)) {
                        int minH = dp(120);
                        try {
                            AppWidgetProviderInfo wInfo = appWidgetManager.getAppWidgetInfo(entry.appWidgetId);
                            if (wInfo != null && wInfo.minHeight > 0) {
                                minH = Math.max(dp(84), Math.min(dp(320), wInfo.minHeight + dp(16)));
                            }
                        } catch (Throwable ignored) {}
                        defaultH = minH;
                    } else {
                        defaultH = dp(96);
                    }

                    int widgetW = (entry.widthDp > 0)
                            ? Math.max(dp(112), Math.min(screenW - dp(16), Math.round(entry.widthDp * dens)))
                            : LinearLayout.LayoutParams.MATCH_PARENT;
                    int widgetH = (entry.heightDp > 0)
                            ? Math.max(dp(64), Math.min((int) (getResources().getDisplayMetrics().heightPixels * 0.68f), Math.round(entry.heightDp * dens)))
                            : defaultH;

                    final WidgetEditFrame frame = new WidgetEditFrame(this, wView, accent);
                    frame.setTranslationX(entry.offsetXDp * dens);
                    frame.setTranslationY(entry.offsetYDp * dens);
                    frame.setListener(new WidgetEditFrame.Listener() {
                        @Override public void onEditStarted(WidgetEditFrame f) {
                            sfx.playPickup();
                            if (activeWidgetEdit != null && activeWidgetEdit != f) {
                                activeWidgetEdit.setEditing(false);
                            }
                            activeWidgetEdit = f;
                            pager.setDragLocked(true);
                        }

                        @Override public void onTransformChanged(WidgetEditFrame f, float x, float y, int wPx, int hPx, boolean finalCommit) {
                            entry.offsetXDp = x / dens;
                            entry.offsetYDp = y / dens;
                            entry.widthDp = Math.max(112, Math.round(wPx / dens));
                            entry.heightDp = Math.max(64, Math.round(hPx / dens));
                            if (finalCommit) {
                                saveWidgets();
                                if (wView instanceof AppWidgetHostView) {
                                    try {
                                        ((AppWidgetHostView) wView).updateAppWidgetSize(
                                                null, entry.widthDp, entry.heightDp, entry.widthDp, entry.heightDp);
                                    } catch (Throwable ignored) {}
                                }
                            }
                        }

                        @Override public void onMovePage(WidgetEditFrame f, int deltaPage) {
                            int target = entry.pageIndex + deltaPage;
                            if (target < 0) {
                                Toast.makeText(LauncherActivity.this, "Already on Page 1", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            if (target >= pages.size()) {
                                if (pages.size() >= 9) {
                                    Toast.makeText(LauncherActivity.this, "Maximum 9 pages reached", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                pages.add(new ArrayList<>());
                                repo.saveWorkspaceLayout(pages);
                                target = pages.size() - 1;
                            }
                            entry.pageIndex = target;
                            entry.offsetXDp = 0f;
                            entry.offsetYDp = 0f;
                            exitActiveWidgetEdit();
                            saveWidgets();
                            rebuildWorkspaceUI(target);
                            Toast.makeText(LauncherActivity.this, "Widget moved to Page " + (target + 1), Toast.LENGTH_SHORT).show();
                        }

                        @Override public void onRemove(WidgetEditFrame f) {
                            exitActiveWidgetEdit();
                            removeWidgetAt(wIdx);
                        }

                        @Override public void onEditDone(WidgetEditFrame f) {
                            if (activeWidgetEdit == f) activeWidgetEdit = null;
                            pager.setDragLocked(isEditMode);
                            saveWidgets();
                        }
                    });

                    LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(widgetW, widgetH);
                    wLp.bottomMargin = dp(8);
                    pageRoot.addView(frame, wLp);
                }
            }

            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(COLS);
            grid.setClipChildren(false);
            grid.setClipToPadding(false);

            List<LauncherItem> pageItems = pages.get(p);

            // Render ALL items on this page — never silently truncate moved or added apps!
            for (int s = 0; s < pageItems.size(); s++) {
                final int slotIndex = s;
                final LauncherItem item = pageItems.get(s);

                IconView iv = new IconView(this, item, showLabels, shape, accent, sec);
                iv.setEditMode(isEditMode);
                iv.setOnClickListener(v -> onWorkspaceIconClick(item, iv));
                iv.setOnDeleteClickListener(v -> removeFromHomeOnly(item, iv));
                iv.setOnLongClickListener(v -> startIconDrag(item, iv, pageIdx, slotIndex));
                iv.setOnDragListener((v, event) -> handleSlotDrag(event, pageIdx, slotIndex, item, iv));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                lp.height = dp(showLabels ? 96 : 78);
                lp.bottomMargin = dp(6);
                grid.addView(iv, lp);
                activeWorkspaceIcons.add(iv);

                if (isEditMode) iv.startAnimation(ShakeAnim.createEditModeWobble(2.8f, s + p));
            }

            View.OnClickListener emptyClick = v -> {
                if (activeWidgetEdit != null) exitActiveWidgetEdit();
                else if (isEditMode) setEditMode(false);
            };
            View.OnLongClickListener emptyLongClick = v -> {
                sfx.playTap();
                longPressSheet.open();
                return true;
            };

            if (pageItems.isEmpty() && widgetsOnThisPage == 0) {
                View spacer = new View(this);
                spacer.setOnClickListener(emptyClick);
                spacer.setOnLongClickListener(emptyLongClick);
                spacer.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
                pageRoot.addView(spacer, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

                TextView emptyHint = new TextView(this);
                emptyHint.setText("Clean Home Page  •  Long-press for\nPages, Widgets, Wallpaper & Settings");
                emptyHint.setTextColor(Color.parseColor("#88D4ECFF"));
                emptyHint.setTextSize(12.2f);
                emptyHint.setShadowLayer(4f, 0f, 1f, Color.BLACK);
                emptyHint.setGravity(Gravity.CENTER);
                emptyHint.setPadding(dp(24), dp(12), dp(24), dp(18));
                emptyHint.setOnClickListener(emptyClick);
                emptyHint.setOnLongClickListener(emptyLongClick);
                emptyHint.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
                LinearLayout.LayoutParams ehLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                ehLp.gravity = Gravity.BOTTOM;
                pageRoot.addView(emptyHint, ehLp);
            } else {
                grid.setOnClickListener(emptyClick);
                grid.setOnLongClickListener(emptyLongClick);
                grid.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
                pageRoot.addView(grid, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                View tailSpacer = new View(this);
                tailSpacer.setOnClickListener(emptyClick);
                tailSpacer.setOnLongClickListener(emptyLongClick);
                tailSpacer.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
                pageRoot.addView(tailSpacer, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            }

            pageRoot.setOnClickListener(emptyClick);
            pageRoot.setOnLongClickListener(emptyLongClick);
            pageRoot.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
            pageScroll.setOnDragListener((v, ev) -> handlePageDrag(v, ev, pageIdx));
            pageScroll.addView(pageRoot, new ScrollView.LayoutParams(
                    ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.MATCH_PARENT));

            pager.addView(pageScroll);
        }

        int targetRaw = pages.isEmpty() ? 0 : Math.max(0, Math.min(pages.size() - 1, prevUserPage)) + off;
        indicator.setHasDiscoverPage(off == 1);
        indicator.setPageCount(pages.size() + off);
        indicator.setDefaultPage(safeDefaultPage() + off);
        indicator.setPosition(targetRaw);
        pager.jumpToPage(targetRaw);
        refreshPageOverview();
    }

    private View createWidgetView(WidgetEntry entry, int accent, int sec) {
        if (WidgetPickerOverlayView.BUILTIN_CLOCK.equals(entry.type)) {
            ClockWidgetView cw = new ClockWidgetView(this);
            cw.applyTheme(accent, sec);
            cw.setBatteryState(batteryPct, isCharging);
            cw.setClickable(true);
            cw.setOnClickListener(v -> {
                sfx.playJelly();
                liveSceneView.triggerPulse(v.getWidth() * 0.5f, v.getHeight() * 0.5f + dp(40));
                playElasticWave();
            });
            if (!isActivityPaused) cw.setTicking(true);
            activeClockWidgets.add(cw);
            if (clockWidget == null) clockWidget = cw;
            return cw;
        }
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

    private void confirmRemoveWidget(int idx, WidgetEntry entry) {
        String name = WidgetPickerOverlayView.BUILTIN_CLOCK.equals(entry.type) ? "Clock HUD Widget"
                : (WidgetPickerOverlayView.BUILTIN_RAM.equals(entry.type) ? "RAM Monitor Widget"
                : (WidgetPickerOverlayView.BUILTIN_QUICK.equals(entry.type) ? "Quick Controls Widget" : "Widget"));
        try {
            new android.app.AlertDialog.Builder(this, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle(name)
                    .setMessage("Remove this widget from Page " + (entry.pageIndex + 1) + "?")
                    .setPositiveButton("Remove", (d, w) -> removeWidgetAt(idx))
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Exception e) {
            removeWidgetAt(idx);
        }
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
                o.put("page", e.pageIndex);
                o.put("ox", (double) e.offsetXDp);
                o.put("oy", (double) e.offsetYDp);
                o.put("w", e.widthDp);
                o.put("h", e.heightDp);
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
                WidgetEntry we = new WidgetEntry(o.optString("type"), o.optInt("id", -1), o.optInt("page", 0));
                we.offsetXDp = (float) o.optDouble("ox", 0.0);
                we.offsetYDp = (float) o.optDouble("oy", 0.0);
                we.widthDp = o.optInt("w", 0);
                we.heightDp = o.optInt("h", 0);
                widgetEntries.add(we);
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
        if (appDrawer != null) appDrawer.recordRecentApp(item);

        sfx.playTap();
        Rect srcRect = rectOf(sourceView);
        long openDur = tm.getAppOpenDurationMs();
        if (liveSceneView != null) liveSceneView.setActive(false);

        launchOverlay.playOpen(srcRect, item.icon, tm, () -> {
            boolean started = false;
            int enterAnim = tm.getOpenAnimRes()[0];
            Bundle opts = null;
            try {
                opts = ActivityOptions.makeCustomAnimation(this, enterAnim, 0).toBundle();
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
                if (liveSceneView != null) liveSceneView.setActive(true);
                Toast.makeText(this, "Cannot open " + item.title, Toast.LENGTH_SHORT).show();
            } else {
                // If target app failed to take foreground for any OS reason, auto-clear overlay cleanly
                launchOverlay.scheduleSafetyAutoHide(Math.max(2400L, openDur + 1200L), () -> !isActivityPaused);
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
        if (activeWidgetEdit != null) exitActiveWidgetEdit();
        draggedItem = item;
        draggedView = iv;
        draggedFromPage = pageIdx;
        draggedFromSlot = slotIdx;
        dragDropped = false;
        dragMovedFar = false;
        Rect r = rectOf(iv);
        dragStartRawX = r.exactCenterX();
        dragStartRawY = r.exactCenterY();
        lastDragEdgeFlipMs = android.os.SystemClock.uptimeMillis();

        sfx.playPickup();
        dropZone.setVisibility(View.VISIBLE);
        editDoneBtn.setVisibility(View.GONE);
        pager.setDragLocked(true);

        ClipData data = ClipData.newPlainText("app_id", item.id);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(iv);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) iv.startDragAndDrop(data, shadow, item, 0);
        else iv.startDrag(data, shadow, item, 0);
        return true;
    }

    private final int[] dragLocBuf = new int[2];

    private void checkDragEdgeFlip(View sourceView, DragEvent event) {
        if (draggedItem == null || sourceView == null) return;
        sourceView.getLocationOnScreen(dragLocBuf);
        float rawX = dragLocBuf[0] + event.getX();
        float rawY = dragLocBuf[1] + event.getY();
        int sw = getResources().getDisplayMetrics().widthPixels;
        long now = android.os.SystemClock.uptimeMillis();
        if (Math.hypot(rawX - dragStartRawX, rawY - dragStartRawY) > dp(20)) {
            dragMovedFar = true;
        }
        if (now - lastDragEdgeFlipMs < 560L) return;

        int curUser = currentUserPage();
        if (rawX < sw * 0.13f && curUser > 0) {
            lastDragEdgeFlipMs = now;
            dragMovedFar = true;
            snapToUserPage(curUser - 1);
            sfx.playSwipe();
        } else if (rawX > sw * 0.87f) {
            if (curUser < pages.size() - 1) {
                lastDragEdgeFlipMs = now;
                dragMovedFar = true;
                snapToUserPage(curUser + 1);
                sfx.playSwipe();
            } else if (pages.size() < 9 && dragMovedFar) {
                lastDragEdgeFlipMs = now;
                pages.add(new ArrayList<>());
                repo.saveWorkspaceLayout(pages);
                int newIdx = pages.size() - 1;
                rebuildWorkspaceUI(newIdx);
                Toast.makeText(this, "New Page " + (newIdx + 1) + " created", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private boolean handlePageDrag(View sourceView, DragEvent event, int targetPage) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return draggedItem != null;
            case DragEvent.ACTION_DRAG_LOCATION:
                checkDragEdgeFlip(sourceView, event);
                return true;
            case DragEvent.ACTION_DROP:
                if (draggedItem == null || draggedFromPage < 0 || targetPage < 0 || targetPage >= pages.size()) {
                    return false;
                }
                if (targetPage != draggedFromPage) {
                    List<LauncherItem> fromList = pages.get(draggedFromPage);
                    int idx = findItemIndexById(fromList, draggedItem.id);
                    if (idx >= 0) {
                        LauncherItem moving = fromList.remove(idx);
                        pages.get(targetPage).add(moving);
                        dragDropped = true;
                        sfx.playDrop();
                        repo.saveWorkspaceLayout(pages);
                        rebuildWorkspaceUI(targetPage);
                        Toast.makeText(this, "Moved " + moving.title + " to Page " + (targetPage + 1), Toast.LENGTH_SHORT).show();
                        return true;
                    }
                }
                return false;
            case DragEvent.ACTION_DRAG_ENDED:
                dropZone.setVisibility(View.GONE);
                editDoneBtn.setVisibility(isEditMode ? View.VISIBLE : View.GONE);
                pager.setDragLocked(isEditMode);
                return true;
        }
        return false;
    }

    private int findItemIndexById(List<LauncherItem> list, String id) {
        if (list == null || id == null) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id)) return i;
        }
        return -1;
    }

    private boolean handleSlotDrag(DragEvent event, int targetPage, int targetSlot,
                                   LauncherItem targetItem, IconView targetView) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: return true;
            case DragEvent.ACTION_DRAG_LOCATION:
                checkDragEdgeFlip(targetView, event);
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                if (targetItem != draggedItem) targetView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120L).start();
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                targetView.animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
                return true;
            case DragEvent.ACTION_DROP:
                targetView.setScaleX(1f); targetView.setScaleY(1f);
                if (draggedItem != null && draggedItem != targetItem
                        && draggedFromPage >= 0 && draggedFromPage < pages.size()
                        && targetPage >= 0 && targetPage < pages.size()) {
                    List<LauncherItem> fromList = pages.get(draggedFromPage);
                    List<LauncherItem> toList = pages.get(targetPage);
                    int srcIdx = findItemIndexById(fromList, draggedItem.id);
                    int dstIdx = findItemIndexById(toList, targetItem.id);
                    if (srcIdx >= 0 && dstIdx >= 0) {
                        sfx.playDrop();
                        dragDropped = true;
                        if (draggedFromPage == targetPage) {
                            if (!targetItem.isFolder() && !draggedItem.isFolder()) {
                                List<LauncherItem> kids = new ArrayList<>();
                                kids.add(targetItem); kids.add(draggedItem);
                                toList.set(dstIdx, LauncherItem.createFolder(
                                        "folder_" + System.currentTimeMillis(), "Folder", targetPage, dstIdx, kids));
                                toList.remove(srcIdx);
                                Toast.makeText(this, "Folder created!", Toast.LENGTH_SHORT).show();
                            } else if (targetItem.isFolder() && !draggedItem.isFolder()) {
                                targetItem.children.add(draggedItem);
                                toList.remove(srcIdx);
                            } else {
                                LauncherItem moved = toList.remove(srcIdx);
                                toList.add(Math.min(dstIdx, toList.size()), moved);
                            }
                        } else {
                            // Cross-page drop onto another icon/folder!
                            LauncherItem moved = fromList.remove(srcIdx);
                            if (targetItem.isFolder() && !moved.isFolder()) {
                                targetItem.children.add(moved);
                            } else {
                                toList.add(Math.min(dstIdx, toList.size()), moved);
                            }
                            Toast.makeText(this, "Moved " + moved.title + " to Page " + (targetPage + 1), Toast.LENGTH_SHORT).show();
                        }
                        repo.saveWorkspaceLayout(pages);
                        rebuildWorkspaceUI(targetPage);
                        return true;
                    }
                }
                return false;
            case DragEvent.ACTION_DRAG_ENDED:
                dropZone.setVisibility(View.GONE);
                editDoneBtn.setVisibility(isEditMode ? View.VISIBLE : View.GONE);
                pager.setDragLocked(isEditMode);
                if (draggedView == targetView) {
                    final LauncherItem heldItem = draggedItem;
                    final IconView heldView = draggedView;
                    final int heldPage = draggedFromPage;
                    final int heldSlot = draggedFromSlot;
                    final boolean openMenu = (!dragDropped && !dragMovedFar && heldItem != null && heldView != null);
                    draggedView = null; draggedItem = null;
                    draggedFromPage = -1; draggedFromSlot = -1;
                    if (openMenu) {
                        boolean canLeft = (heldPage > 0) || (heldSlot > 0);
                        boolean canRight = (heldPage < pages.size() - 1) || (heldSlot < pages.get(Math.max(0, heldPage)).size() - 1);
                        appActionMenu.showForItem(heldItem, heldView, rectOf(heldView), canLeft, canRight, heldPage, pages.size());
                    }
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
                    dragDropped = true;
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
            List<LauncherItem> list = pages.get(p);
            for (int i = 0; i < list.size(); i++) {
                if (item.id.equals(list.get(i).id)) {
                    foundPage = p;
                    foundSlot = i;
                    break;
                }
            }
            if (foundPage >= 0) break;
        }
        if (foundPage < 0) return;
        List<LauncherItem> curList = pages.get(foundPage);
        LauncherItem moving = curList.get(foundSlot);
        int targetSlot = foundSlot + direction;

        if (targetSlot >= 0 && targetSlot < curList.size()) {
            curList.remove(foundSlot);
            curList.add(targetSlot, moving);
            sfx.playDrop();
            repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI(foundPage);
            return;
        }
        // Move across pages seamlessly if at start/end of current page
        int targetPage = foundPage + direction;
        if (targetPage >= 0 && targetPage < pages.size()) {
            curList.remove(foundSlot);
            List<LauncherItem> dstList = pages.get(targetPage);
            if (direction < 0) dstList.add(moving);
            else dstList.add(0, moving);
            sfx.playDrop();
            repo.saveWorkspaceLayout(pages);
            rebuildWorkspaceUI(targetPage);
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

    private int discoverOffset() {
        return (tm != null && tm.isDiscoverPageEnabled()) ? 1 : 0;
    }

    private int currentUserPage() {
        if (pages.isEmpty() || pager == null) return 0;
        return Math.max(0, Math.min(pages.size() - 1, pager.getCurrentPage() - discoverOffset()));
    }

    private void snapToUserPage(int userPage) {
        if (pages.isEmpty() || pager == null) return;
        int clamped = Math.max(0, Math.min(pages.size() - 1, userPage));
        pager.snapToPage(clamped + discoverOffset());
    }

    private int safeDefaultPage() {
        if (pages.isEmpty()) return 0;
        return Math.max(0, Math.min(pages.size() - 1, tm.getDefaultHomePage()));
    }

    private int[] countWidgetsPerPage() {
        int[] counts = new int[pages.size()];
        for (WidgetEntry e : widgetEntries) {
            if (e.pageIndex >= 0 && e.pageIndex < counts.length) counts[e.pageIndex]++;
        }
        return counts;
    }

    private boolean[] clockFlagsPerPage() {
        boolean[] flags = new boolean[pages.size()];
        for (WidgetEntry e : widgetEntries) {
            if (WidgetPickerOverlayView.BUILTIN_CLOCK.equals(e.type)
                    && e.pageIndex >= 0 && e.pageIndex < flags.length) {
                flags[e.pageIndex] = true;
            }
        }
        return flags;
    }

    private void openPageOverview() {
        if (pageOverview == null) return;
        pageOverview.applyTheme(tm.getAccentColor());
        pageOverview.show(pages, countWidgetsPerPage(), clockFlagsPerPage(),
                currentUserPage(), safeDefaultPage());
    }

    private void refreshPageOverview() {
        if (pageOverview != null && pageOverview.isOpen()) {
            pageOverview.refresh(pages, countWidgetsPerPage(), clockFlagsPerPage(),
                    currentUserPage(), safeDefaultPage());
        }
    }

    private void addNewHomePage() {
        pages.add(new ArrayList<>());
        repo.saveWorkspaceLayout(pages);
        int newIdx = pages.size() - 1;
        rebuildWorkspaceUI(newIdx);
        refreshPageOverview();
        Toast.makeText(this, "Added empty Page " + (newIdx + 1), Toast.LENGTH_SHORT).show();
    }

    private void deleteHomePage(int pageIndex) {
        if (pages.size() <= 1) {
            Toast.makeText(this, "At least 1 home page is required", Toast.LENGTH_SHORT).show();
            return;
        }
        if (pageIndex < 0 || pageIndex >= pages.size()) return;

        // Clean up any widgets sitting on the deleted page and shift later page indices down
        for (int i = widgetEntries.size() - 1; i >= 0; i--) {
            WidgetEntry e = widgetEntries.get(i);
            if (e.pageIndex == pageIndex) {
                if ("system".equals(e.type) && e.appWidgetId >= 0) {
                    try { appWidgetHost.deleteAppWidgetId(e.appWidgetId); } catch (Exception ignored) {}
                }
                widgetEntries.remove(i);
            } else if (e.pageIndex > pageIndex) {
                e.pageIndex--;
            }
        }
        pages.remove(pageIndex);

        int def = tm.getDefaultHomePage();
        if (def == pageIndex) def = Math.max(0, Math.min(pages.size() - 1, pageIndex - 1));
        else if (def > pageIndex) def--;
        tm.setDefaultHomePage(def);

        saveWidgets();
        repo.saveWorkspaceLayout(pages);
        rebuildWorkspaceUI(Math.min(pageIndex, pages.size() - 1));
        refreshPageOverview();
        Toast.makeText(this, "Page " + (pageIndex + 1) + " deleted", Toast.LENGTH_SHORT).show();
    }

    private void moveItemToPage(LauncherItem item, int targetPage) {
        if (item == null || targetPage < 0 || targetPage >= pages.size()) return;
        removeWorkspaceItem(item);
        // Ensure no duplicate remains on targetPage
        List<LauncherItem> dst = pages.get(targetPage);
        dst.removeIf(existing -> item.id.equals(existing.id));
        dst.add(item);
        sfx.playDrop();
        repo.saveWorkspaceLayout(pages);
        rebuildWorkspaceUI(targetPage);
        Toast.makeText(this, "Moved " + item.title + " to Page " + (targetPage + 1), Toast.LENGTH_SHORT).show();
    }

    private int addItemToPageOrNext(LauncherItem item, int preferredPage) {
        if (pages.isEmpty()) pages.add(new ArrayList<>());
        // If already present on any page, jump straight to it rather than creating hidden duplicates
        for (int p = 0; p < pages.size(); p++) {
            for (LauncherItem existing : pages.get(p)) {
                if (item.id.equals(existing.id)) {
                    return p;
                }
            }
        }
        int target = Math.max(0, Math.min(pages.size() - 1, preferredPage));
        pages.get(target).add(item);
        return target;
    }

    private void removeWorkspaceItem(LauncherItem target) {
        if (target == null) return;
        for (List<LauncherItem> page : pages) {
            page.removeIf(existing -> existing == target || target.id.equals(existing.id));
        }
    }

    private void replaceWorkspaceItem(LauncherItem oldItem, LauncherItem newItem) {
        for (List<LauncherItem> page : pages) {
            for (int i = 0; i < page.size(); i++) {
                if (page.get(i) == oldItem || oldItem.id.equals(page.get(i).id)) {
                    page.set(i, newItem);
                    return;
                }
            }
        }
    }

    private void pickGalleryWallpaperDirect() {
        Intent[] candidates = new Intent[] {
                new Intent(Intent.ACTION_PICK)
                        .setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*"),
                new Intent(Intent.ACTION_PICK).setType("image/*"),
                new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),
                new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                Intent photoPicker = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES)
                        .setType("image/*");
                startActivityForResult(photoPicker, REQ_PICK_WALLPAPER_DIRECT);
                return;
            } catch (Exception ignored) {}
        }
        for (Intent intent : candidates) {
            try {
                startActivityForResult(intent, REQ_PICK_WALLPAPER_DIRECT);
                return;
            } catch (Exception ignored) {}
        }
        Toast.makeText(this, "No gallery app found on this device", Toast.LENGTH_SHORT).show();
    }

    private void applyPickedWallpaperUri(Uri uri) {
        if (uri == null) return;
        try {
            java.io.File outFile = new java.io.File(getFilesDir(), "custom_wallpaper.jpg");
            java.io.File tmpFile = new java.io.File(getFilesDir(), "custom_wallpaper.tmp");
            long copied = 0L;
            try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                 java.io.FileOutputStream out = new java.io.FileOutputStream(tmpFile)) {
                if (in == null) throw new java.io.IOException("Unable to open selected image");
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    copied += n;
                }
            }
            if (copied <= 0L) {
                tmpFile.delete();
                throw new java.io.IOException("Selected image is empty");
            }
            if (outFile.exists()) outFile.delete();
            if (!tmpFile.renameTo(outFile)) {
                throw new java.io.IOException("Could not save wallpaper file");
            }
            tm.setCustomWallpaperPath(outFile.getAbsolutePath());
            com.nextlauncher3d.perf.PerformanceEngine.get().clearCaches();
            wallpaperView.applyThemeManager(tm);

            new android.app.AlertDialog.Builder(this, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Wallpaper Set on Home")
                    .setMessage("Wallpaper applied to Next Launcher 3D! Also set it as your phone's System Home Screen wallpaper?")
                    .setPositiveButton("Set System Too", (d, w) -> {
                        try (java.io.FileInputStream fis = new java.io.FileInputStream(outFile)) {
                            android.app.WallpaperManager.getInstance(this).setStream(fis);
                            Toast.makeText(this, "System Home Wallpaper updated!", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Toast.makeText(this, "Launcher wallpaper updated (System denied)", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Home Only", (d, w) ->
                            Toast.makeText(this, "Home Wallpaper updated!", Toast.LENGTH_SHORT).show())
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to load wallpaper: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER_DIRECT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Intent crop = new Intent(this, WallpaperCropActivity.class);
            crop.putExtra(WallpaperCropActivity.EXTRA_IMAGE_URI, data.getData().toString());
            try {
                startActivityForResult(crop, REQ_CROP_WALLPAPER);
            } catch (Exception e) {
                applyPickedWallpaperUri(data.getData());
            }
            return;
        }
        if (requestCode == REQ_CROP_WALLPAPER && resultCode == RESULT_OK) {
            com.nextlauncher3d.perf.PerformanceEngine.get().clearCaches();
            wallpaperView.applyThemeManager(tm);
            return;
        }
        if (requestCode == REQ_SETTINGS) {
            int[] close = tm.getCloseAnimRes();
            overridePendingTransition(close[0], close[1]);
            morphDock.selectTab(0, true);
            if (data != null && (data.getBooleanExtra(SettingsActivity.EXTRA_RESET_LAYOUT, false)
                    || data.getBooleanExtra(SettingsActivity.EXTRA_MODE_CHANGED, false))) {
                repo.clearSavedLayout();
                widgetEntries.clear();
                saveWidgets();
                loadAppsAndBuildWorkspace(true);
            } else {
                applyThemeAndPerfSettings();
                rebuildWorkspaceUI();
            }
            if (data != null && data.getBooleanExtra(SettingsActivity.EXTRA_OPEN_PAGES, false)) {
                pager.postDelayed(this::openPageOverview, 220L);
            } else if (data != null && data.getBooleanExtra(SettingsActivity.EXTRA_OPEN_WIDGETS, false)) {
                pager.postDelayed(this::openWidgetPickerSafely, 220L);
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
                int targetPage = currentUserPage();
                widgetEntries.add(new WidgetEntry("system", wid, targetPage));
                saveWidgets();
                rebuildWorkspaceUI(targetPage);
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (launchOverlay != null && launchOverlay.shouldPlayCloseOnResume() && !launchOverlay.isAnimating()) {
            try { overridePendingTransition(0, 0); } catch (Exception ignored) {}
            if (liveSceneView != null) liveSceneView.setActive(false);
            launchOverlay.playClose(tm, () -> {
                if (isActivityPaused || isDestroyed()) return;
                playElasticWave();
                completeHomeResume();
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isActivityPaused = false;
        if (launchOverlay != null && launchOverlay.shouldPlayCloseOnResume()) {
            try { overridePendingTransition(0, 0); } catch (Exception ignored) {}
            if (liveSceneView != null) liveSceneView.setActive(false);
            launchOverlay.playClose(tm, () -> {
                if (isActivityPaused || isDestroyed()) return;
                playElasticWave();
                completeHomeResume();
            });
            return;
        }
        if (launchOverlay != null && launchOverlay.isAnimating()) {
            return;
        }
        if (launchOverlay != null && launchOverlay.getVisibility() == View.VISIBLE) {
            launchOverlay.setVisibility(View.GONE);
        }
        completeHomeResume();
    }

    private void completeHomeResume() {
        try { applyThemeAndPerfSettings(); } catch (Exception ignored) {}
        if (allApps.isEmpty()) {
            try { loadAppsAndBuildWorkspace(false); } catch (Exception ignored) {}
        } else {
            applyDockCustomApps();
            syncInstalledAppsLive();
        }
        if (discoverPage != null) discoverPage.onResume();
        if (clockWidget != null) clockWidget.setTicking(true);
        for (ClockWidgetView cw : activeClockWidgets) cw.setTicking(true);
        if (liveSceneView != null) {
            liveSceneView.setPausedByInteraction(false);
            liveSceneView.setActive(true);
        }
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
    }

    @Override
    protected void onPause() {
        isActivityPaused = true;
        if (launchOverlay != null) launchOverlay.onHostPaused();
        if (discoverPage != null) discoverPage.onPause();
        if (sensorManager != null) {
            try { sensorManager.unregisterListener(this); } catch (Exception ignored) {}
        }
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        if (clockWidget != null) clockWidget.setTicking(false);
        for (ClockWidgetView cw : activeClockWidgets) cw.setTicking(false);
        if (liveSceneView != null) liveSceneView.setActive(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packageChangeReceiver); } catch (Exception ignored) {}
        if (discoverPage != null) discoverPage.shutdown();
        if (sfx != null) sfx.release();
        super.onDestroy();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // Intercept Windows Shade pull-down directly from the status bar (signal/battery/clock row)!
        // Normal taps & gestures on app icons, widgets, and dock buttons pass through 100% untouched.
        if (tm != null && tm.isWindowsShadeEnabled()
                && windowsShade != null && !windowsShade.isOpen()
                && !appDrawer.isOpen() && !folderOverlay.isOpen()
                && !widgetPicker.isOpen() && !dockAppPicker.isOpen()
                && !longPressSheet.isOpen() && !appActionMenu.isOpen()
                && (pageOverview == null || !pageOverview.isOpen()) && !isEditMode && activeWidgetEdit == null) {
            int topStripLimit = Math.max(getStatusBarHeight() + dp(52), liveTopInset + dp(52));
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
                        if (!pullingShade && dy > dp(18) && dy > dx * 1.4f) {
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
        if (pageOverview != null && pageOverview.isOpen()) pageOverview.close();
        else if (appActionMenu != null && appActionMenu.isOpen()) appActionMenu.close();
        else if (windowsShade.isOpen()) windowsShade.close();
        else if (dockAppPicker.isOpen()) dockAppPicker.close();
        else if (widgetPicker.isOpen()) widgetPicker.close();
        else if (longPressSheet.isOpen()) longPressSheet.close();
        else if (folderOverlay.isOpen()) folderOverlay.close();
        else if (appDrawer.isOpen()) appDrawer.close();
        else if (activeWidgetEdit != null) exitActiveWidgetEdit();
        else if (isEditMode) setEditMode(false);
        else if (discoverOffset() == 1 && pager.getCurrentPage() == 0 && discoverPage != null && discoverPage.handleBackInsideDiscover()) {
            // Navigated back inside Live Google Discover WebView
        }
        else snapToUserPage(safeDefaultPage());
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
