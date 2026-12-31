package com.nextlauncher3d.perf;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;

/**
 * Smart GPU/Memory Performance Engine keeping Next Launcher 3D v3.0 butter-smooth:
 * - Bounded {@link LruCache} for pre-rendered GPU icon textures & downsampled wallpaper
 * - Real device RAM & Launcher Heap telemetry
 * - One-tap cache trim & GC hint
 *
 * NOTE: Unrooted Android cannot create real OS-level virtual RAM / swap space from app storage.
 * Instead of wasting 4GB of storage on a fake swap file, this engine eliminates lag at its root:
 * zero software-layer icons, RGB_565 wallpapers, cached textures, and RenderThread animations.
 */
public final class PerformanceEngine {
    private static PerformanceEngine instance;
    private final LruCache<String, Bitmap> bitmapCache;

    private PerformanceEngine() {
        long maxMemoryKb = Runtime.getRuntime().maxMemory() / 1024L;
        int cacheSizeKb = (int) Math.max(4096L, Math.min(32768L, maxMemoryKb / 8L));
        bitmapCache = new LruCache<String, Bitmap>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static synchronized PerformanceEngine get() {
        if (instance == null) {
            instance = new PerformanceEngine();
        }
        return instance;
    }

    public Bitmap getBitmap(String key) {
        return bitmapCache.get(key);
    }

    public void putBitmap(String key, Bitmap bmp) {
        if (key != null && bmp != null && !bmp.isRecycled()) {
            bitmapCache.put(key, bmp);
        }
    }

    public void clearCaches() {
        bitmapCache.evictAll();
        Runtime.getRuntime().gc();
    }

    public int getCacheUsedKb() {
        return bitmapCache.size();
    }

    public String getMemorySummary(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        String sysLine = "Device RAM: unavailable";
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long totalMb = mi.totalMem / (1024L * 1024L);
            long availMb = mi.availMem / (1024L * 1024L);
            long usedMb = Math.max(0, totalMb - availMb);
            sysLine = String.format("Device RAM: %d MB used / %d MB total (%d MB free)", usedMb, totalMb, availMb);
        }
        Runtime rt = Runtime.getRuntime();
        long appUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long appMaxMb = rt.maxMemory() / (1024L * 1024L);
        return sysLine + String.format("\nLauncher Heap: %d MB / %d MB  •  Cache: %.1f MB",
                appUsedMb, appMaxMb, bitmapCache.size() / 1024f);
    }
}
