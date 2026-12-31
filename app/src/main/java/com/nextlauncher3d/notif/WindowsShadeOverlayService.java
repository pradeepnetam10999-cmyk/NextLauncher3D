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
import android.view.View;
import android.view.WindowManager;

import com.nextlauncher3d.LauncherActivity;
import com.nextlauncher3d.R;
import com.nextlauncher3d.SettingsActivity;
import com.nextlauncher3d.theme.ThemeManager;
import com.nextlauncher3d.ui.WindowsActionCenterView;

/**
 * Global background overlay service allowing the Windows 10 Mobile Action Center
 * to pull down from the top edge OVER ANY APP (WhatsApp, YouTube, Chrome, Settings, etc.)
 * once the user grants SYSTEM_ALERT_WINDOW ("Display over other apps").
 */
public class WindowsShadeOverlayService extends Service {
    private static final String CHANNEL_ID = "windows_shade_fg_channel";
    private static final int FG_ID = 5055;

    private WindowManager wm;
    private View edgeHandle;
    private WindowsActionCenterView shadeOverlay;
    private ThemeManager tm;
    private float startY = 0f;
    private boolean dragging = false;

    @Override
    public void onCreate() {
        super.onCreate();
        tm = new ThemeManager(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        startAsForeground();
        if (canDrawOverlays()) {
            attachEdgeHandle();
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
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Intent openHome = new Intent(this, LauncherActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openHome,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setContentTitle("Windows Shade Active")
                .setContentText("Pull down from top center edge over any app")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true);
        startForeground(FG_ID, b.build());
    }

    private void attachEdgeHandle() {
        if (edgeHandle != null) return;
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        // Thin centered top-edge touch strip (leaves sides free so users can still pull system shade if desired!)
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dp(160), dp(14), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;

        edgeHandle = new View(this);
        edgeHandle.setBackgroundColor(Color.argb(60, 0, 229, 255));
        edgeHandle.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startY = ev.getRawY();
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dy = ev.getRawY() - startY;
                    if (!dragging && dy > dp(18)) {
                        dragging = true;
                        showShadeOverlay();
                    }
                    if (dragging && shadeOverlay != null) {
                        shadeOverlay.updatePullDrag(dy);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging && shadeOverlay != null) {
                        shadeOverlay.endPullDrag(ev.getRawY() - startY, 0f);
                    }
                    dragging = false;
                    return true;
            }
            return false;
        });

        try { wm.addView(edgeHandle, lp); } catch (Exception ignored) {}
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
        if (!canDrawOverlays()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (edgeHandle == null) attachEdgeHandle();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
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
