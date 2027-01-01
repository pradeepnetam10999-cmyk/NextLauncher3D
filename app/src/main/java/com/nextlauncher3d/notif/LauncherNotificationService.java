package com.nextlauncher3d.notif;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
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
 * Extracts rich previews: bigText, inbox text lines, subText, largeIcon, bigPicture & actions.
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
        public final String bigText;
        public final String subText;
        public final long postTime;
        public final PendingIntent contentIntent;
        public final Drawable appIcon;
        public final Bitmap largeIcon;
        public final Bitmap bigPicture;
        public final Notification.Action[] actions;
        public final boolean clearable;

        NotifItem(String key, String packageName, String appName, String title, String text,
                  String bigText, String subText, long postTime, PendingIntent contentIntent,
                  Drawable appIcon, Bitmap largeIcon, Bitmap bigPicture,
                  Notification.Action[] actions, boolean clearable) {
            this.key = key;
            this.packageName = packageName;
            this.appName = appName;
            this.title = title;
            this.text = text;
            this.bigText = bigText;
            this.subText = subText;
            this.postTime = postTime;
            this.contentIntent = contentIntent;
            this.appIcon = appIcon;
            this.largeIcon = largeIcon;
            this.bigPicture = bigPicture;
            this.actions = actions;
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
            String title = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_TITLE_BIG)) : "";
            if (title.isEmpty() && extras != null) {
                title = charSeqStr(extras.getCharSequence(Notification.EXTRA_TITLE));
            }
            String text = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_TEXT)) : "";
            String bigText = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)) : "";
            String subText = extras != null ? charSeqStr(extras.getCharSequence(Notification.EXTRA_SUB_TEXT)) : "";

            // Support InboxStyle multi-line previews (WhatsApp, Gmail, SMS grouped messages)
            if (bigText.isEmpty() && extras != null) {
                CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                if (lines != null && lines.length > 0) {
                    StringBuilder sb = new StringBuilder();
                    int limit = Math.min(lines.length, 6);
                    for (int i = 0; i < limit; i++) {
                        String ln = charSeqStr(lines[i]);
                        if (ln.isEmpty()) continue;
                        if (sb.length() > 0) sb.append('\n');
                        sb.append(ln);
                    }
                    bigText = sb.toString();
                }
            }
            if (text.isEmpty() && !bigText.isEmpty()) {
                int nl = bigText.indexOf('\n');
                text = nl > 0 ? bigText.substring(0, nl) : bigText;
            }
            if (title.isEmpty() && text.isEmpty() && bigText.isEmpty()) continue;

            String pkg = sbn.getPackageName();
            String appName = pkg;
            Drawable icon = null;
            try {
                appName = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                icon = pm.getApplicationIcon(pkg);
            } catch (Exception ignored) {}

            Bitmap largeIconBmp = extractLargeIcon(svc, n, extras);
            Bitmap bigPictureBmp = extractBigPicture(svc, extras);

            NotifItem item = new NotifItem(
                    sbn.getKey(),
                    pkg,
                    appName,
                    title.isEmpty() ? appName : title,
                    text,
                    bigText,
                    subText,
                    sbn.getPostTime(),
                    n.contentIntent,
                    icon,
                    largeIconBmp,
                    bigPictureBmp,
                    n.actions,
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

    private static Bitmap extractLargeIcon(Context ctx, Notification n, Bundle extras) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Icon ic = n.getLargeIcon();
                if (ic != null) {
                    Drawable d = ic.loadDrawable(ctx);
                    Bitmap bmp = drawableToScaledBitmap(d, 144);
                    if (bmp != null) return bmp;
                }
            }
            if (extras != null) {
                Parcelable p = extras.getParcelable(Notification.EXTRA_LARGE_ICON);
                if (p instanceof Bitmap) {
                    return scaleDown((Bitmap) p, 144);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && p instanceof Icon) {
                    return drawableToScaledBitmap(((Icon) p).loadDrawable(ctx), 144);
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Bitmap extractBigPicture(Context ctx, Bundle extras) {
        if (extras == null) return null;
        try {
            Object raw = extras.get(Notification.EXTRA_PICTURE);
            if (raw instanceof Bitmap) {
                return scaleDown((Bitmap) raw, 720);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && raw instanceof Icon) {
                Bitmap bmp = drawableToScaledBitmap(((Icon) raw).loadDrawable(ctx), 720);
                if (bmp != null) return bmp;
            }
            Object rawIcon = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                rawIcon = extras.get(Notification.EXTRA_PICTURE_ICON);
            }
            if (rawIcon instanceof Bitmap) {
                return scaleDown((Bitmap) rawIcon, 720);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && rawIcon instanceof Icon) {
                return drawableToScaledBitmap(((Icon) rawIcon).loadDrawable(ctx), 720);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Bitmap drawableToScaledBitmap(Drawable d, int maxDim) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) d).getBitmap();
            if (b != null && !b.isRecycled()) return scaleDown(b, maxDim);
        }
        int w = Math.max(1, Math.min(maxDim, d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : maxDim));
        int h = Math.max(1, Math.min(maxDim, d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : maxDim));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, w, h);
        d.draw(c);
        return bmp;
    }

    private static Bitmap scaleDown(Bitmap src, int maxDim) {
        if (src == null || src.isRecycled()) return null;
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxDim && h <= maxDim) return src;
        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
        int nw = Math.max(1, Math.round(w * ratio));
        int nh = Math.max(1, Math.round(h * ratio));
        try {
            return Bitmap.createScaledBitmap(src, nw, nh, true);
        } catch (Throwable t) {
            return null;
        }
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
