package com.nextlauncher3d.notif;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.WindowManager;

import com.nextlauncher3d.LauncherActivity;
import com.nextlauncher3d.R;
import com.nextlauncher3d.SettingsActivity;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.WindowsActionCenterView;

/**
 * Super Shade / One Shade grade Global Overlay Service:
 * - Works over ANY app (WhatsApp, YouTube, Instagram, Chrome, Games, Settings, etc.)
 * - Customizable top trigger zone: Full Width / Center / Left Half / Right Half
 * - Adjustable trigger height (10dp - 32dp) & optional subtle accent edge line
 * - Smooth VelocityTracker pull-down physics & Pause/Settings notification actions
 * - Auto-restarts on device boot via ShadeBootReceiver
 */
public class WindowsShadeOverlayService extends Service {
    public static final String ACTION_RELOAD_CONFIG = "com.nextlauncher3d.ACTION_RELOAD_SHADE_CONFIG";
    public static final String ACTION_PAUSE_SHADE = "com.nextlauncher3d.ACTION_PAUSE_SHADE";

    private static final String CHANNEL_ID = "windows_shade_fg_channel";
    private static final int FG_ID = 5055;
    private static volatile boolean running = false;

    private WindowManager wm;
    private View edgeHandle;
    private WindowsActionCenterView shadeOverlay;
    private ThemeManager tm;
    private float startY = 0f;
    private float startX = 0f;
    private boolean dragging = false;
    private VelocityTracker velocityTracker;

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        tm = new ThemeManager(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        startAsForeground();
        if (canDrawOverlays()) {
            attachOrUpdateEdgeHandle();
            LauncherNotificationService.setListener(() -> {
                if (shadeOverlay != null && shadeOverlay.isOpen()) {
                    shadeOverlay.post(() -> shadeOverlay.refreshNotifications(false));
                }
            });
        }
    }

    private boolean canDrawOverlays() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void startAsForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Global Windows Notification Shade", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        int piFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;

        PendingIntent openHome = PendingIntent.getActivity(this, 0,
                new Intent(this, LauncherActivity.class), piFlags);
        PendingIntent openSet = PendingIntent.getActivity(this, 1,
                new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), piFlags);
        PendingIntent pauseIntent = PendingIntent.getService(this, 2,
                new Intent(this, WindowsShadeOverlayService.class).setAction(ACTION_PAUSE_SHADE), piFlags);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setContentTitle("Global Windows Shade Active")
                .setContentText("Pull down from top edge over any app")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(openHome)
                .setOngoing(true)
                .addAction(0, "Settings", openSet)
                .addAction(0, "Pause", pauseIntent);
        startForeground(FG_ID, b.build());
    }

    private void attachOrUpdateEdgeHandle() {
        if (!canDrawOverlays() || wm == null) return;

        int zone = tm.getShadeTriggerZone();
        int prefHeightPx = dp(tm.getShadeTriggerHeightDp());
        int statusBarPx = getStatusBarHeight();
        int heightPx = Math.max(statusBarPx, prefHeightPx);
        boolean showLine = tm.isShadeEdgeLineVisible();
        int accent = tm.getAccentColor();
        int screenW = getResources().getDisplayMetrics().widthPixels;

        int w;
        int gravity;
        switch (zone) {
            case ThemeManager.SHADE_ZONE_CENTER:
                w = (int) (screenW * 0.56f);
                gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                break;
            case ThemeManager.SHADE_ZONE_LEFT:
                w = (int) (screenW * 0.50f);
                gravity = Gravity.TOP | Gravity.START;
                break;
            case ThemeManager.SHADE_ZONE_RIGHT:
                w = (int) (screenW * 0.50f);
                gravity = Gravity.TOP | Gravity.END;
                break;
            case ThemeManager.SHADE_ZONE_FULL:
            default:
                w = WindowManager.LayoutParams.MATCH_PARENT;
                gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                break;
        }

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, heightPx, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = gravity;
        // Sit directly OVER the signal/battery/clock status bar even on punch-hole/notch phones!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        if (edgeHandle == null) {
            edgeHandle = new View(this);
            edgeHandle.setOnTouchListener((v, ev) -> handleEdgeTouch(ev));
            try {
                wm.addView(edgeHandle, lp);
            } catch (Exception ignored) {
                edgeHandle = null;
                return;
            }
        } else {
            try {
                wm.updateViewLayout(edgeHandle, lp);
            } catch (Exception ignored) {}
        }

        // Ultra-light edge indicator (when enabled) or near-transparent touch receiver
        if (showLine) {
            edgeHandle.setBackgroundColor(Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)));
        } else {
            edgeHandle.setBackgroundColor(Color.argb(1, 0, 0, 0));
        }
    }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(30);
    }

    private boolean handleEdgeTouch(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = ev.getRawX();
                startY = ev.getRawY();
                dragging = false;
                if (velocityTracker != null) velocityTracker.recycle();
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(ev);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (velocityTracker != null) velocityTracker.addMovement(ev);
                float dx = Math.abs(ev.getRawX() - startX);
                float dy = ev.getRawY() - startY;
                if (!dragging && dy > dp(10) && dy > dx * 1.1f) {
                    dragging = true;
                    showShadeOverlay();
                }
                if (dragging && shadeOverlay != null) {
                    shadeOverlay.updatePullDrag(dy);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float vy = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    vy = velocityTracker.getYVelocity();
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
                if (dragging && shadeOverlay != null) {
                    shadeOverlay.endPullDrag(ev.getRawY() - startY, vy);
                }
                dragging = false;
                return true;
        }
        return false;
    }

    private void showShadeOverlay() {
        if (shadeOverlay == null) {
            shadeOverlay = new WindowsActionCenterView(this);
            shadeOverlay.applyTheme(tm.getAccentColor());
            shadeOverlay.setCallback(new WindowsActionCenterView.Callback() {
                @Override public void onOpenAllSettings() {
                    startActivity(new Intent(WindowsShadeOverlayService.this, SettingsActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
                @Override public void onClosed() {
                    removeShadeOverlay();
                }
            });

            int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams slp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            try { wm.addView(shadeOverlay, slp); } catch (Exception ignored) {}
        }
        shadeOverlay.applyTheme(tm.getAccentColor());
        shadeOverlay.beginPullDrag();
    }

    private void removeShadeOverlay() {
        if (shadeOverlay != null) {
            try { wm.removeView(shadeOverlay); } catch (Exception ignored) {}
            shadeOverlay = null;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_PAUSE_SHADE.equals(intent.getAction())) {
            tm.setGlobalShadeEnabled(false);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!canDrawOverlays() || !tm.isGlobalShadeEnabled()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        attachOrUpdateEdgeHandle();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        removeShadeOverlay();
        if (edgeHandle != null) {
            try { wm.removeView(edgeHandle); } catch (Exception ignored) {}
            edgeHandle = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
