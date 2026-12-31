package com.nextlauncher3d.notif;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

import com.nextlauncher3d.theme.ThemeManager;

/**
 * Restarts the Global Windows Shade Overlay Service automatically after device reboot
 * (when enabled by the user and Display Over Other Apps permission is granted).
 */
public class ShadeBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !"android.intent.action.MY_PACKAGE_REPLACED".equals(action)) {
            return;
        }
        ThemeManager tm = new ThemeManager(context);
        boolean canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context);
        if (tm.isGlobalShadeEnabled() && tm.isShadeAutoStartBoot() && canOverlay) {
            try {
                Intent svc = new Intent(context, WindowsShadeOverlayService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(svc);
                else context.startService(svc);
            } catch (Exception ignored) {}
        }
    }
}
