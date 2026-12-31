package com.nextlauncher3d.notif;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Real Android NotificationListenerService powering the Windows 10 Mobile
 * Action Center drop-down panel inside Next Launcher 3D.
 */
public class LauncherNotificationService extends NotificationListenerService {
    public interface Listener {
        void onNotificationsUpdated();
    }

    public static final class NotifItem {
        public final String key;
        public final String packageName;
        public final String appName;
        public final String title;
        public final String text;
        public final long postTime;
        public final PendingIntent contentIntent;
        public final Drawable appIcon;
        public final boolean clearable;

        NotifItem(String key, String packageName, String appName, String title, String text,
                  long postTime, PendingIntent contentIntent, Drawable appIcon, boolean clearable) {
            this.key = key;
            this.packageName = packageName;
            this.appName = appName;
            this.title = title;
            this.text = text;
            this.postTime = postTime;
            this.contentIntent = contentIntent;
            this.appIcon = appIcon;
            this.clearable = clearable;
        }
    }

    private static volatile LauncherNotificationService instance;
    private static volatile Listener listener;

    public static void setListener(Listener l) {
        listener = l;
    }

    public static boolean isConnected() {
        return instance != null;
    }

    public static void clearAll() {
        LauncherNotificationService svc = instance;
        if (svc == null) return;
        try {
            svc.cancelAllNotifications();
        } catch (Exception ignored) {}
    }

    public static void dismiss(String key) {
        LauncherNotificationService svc = instance;
        if (svc == null || key == null) return;
        try {
            svc.cancelNotification(key);
        } catch (Exception ignored) {}
    }

    public static Map<String, List<NotifItem>> getGroupedNotifications(PackageManager pm) {
        Map<String, List<NotifItem>> grouped = new LinkedHashMap<>();
        LauncherNotificationService svc = instance;
        if (svc == null) return grouped;

        StatusBarNotification[] active;
        try {
            active = svc.getActiveNotifications();
        } catch (Exception e) {
            return grouped;
        }
        if (active == null) return grouped;

        for (StatusBarNotification sbn : active) {
            if (sbn == null || sbn.getNotification() == null) continue;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;

            Bundle extras = n.extras;
            String title = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_TITLE)) : "";
            String text = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_TEXT)) : "";
            if (title.isEmpty() && text.isEmpty()) continue;

            String pkg = sbn.getPackageName();
            String appName = pkg;
            Drawable icon = null;
            try {
                appName = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                icon = pm.getApplicationIcon(pkg);
            } catch (Exception ignored) {}

            NotifItem item = new NotifItem(
                    sbn.getKey(),
                    pkg,
                    appName,
                    title.isEmpty() ? appName : title,
                    text,
                    sbn.getPostTime(),
                    n.contentIntent,
                    icon,
                    sbn.isClearable()
            );

            List<NotifItem> bucket = grouped.get(appName);
            if (bucket == null) {
                bucket = new ArrayList<>();
                grouped.put(appName, bucket);
            }
            bucket.add(item);
        }
        return grouped;
    }

    private static String charSeqStr(CharSequence cs) {
        return TextUtils.isEmpty(cs) ? "" : cs.toString().trim();
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        instance = this;
        notifyListener();
    }

    @Override
    public void onListenerDisconnected() {
        instance = null;
        notifyListener();
        super.onListenerDisconnected();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        notifyListener();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        notifyListener();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        instance = this;
        return super.onStartCommand(intent, flags, startId);
    }

    private void notifyListener() {
        Listener l = listener;
        if (l != null) l.onNotificationsUpdated();
    }
}
