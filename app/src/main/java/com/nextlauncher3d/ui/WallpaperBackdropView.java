package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.DisplayMetrics;
import android.view.View;

import com.nextlauncher3d.perf.PerformanceEngine;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Supports all 3 wallpaper modes seamlessly:
 * 0: Built-in HD 3D Theme wallpaper (RGB_565 LRU cached)
 * 1: Custom Gallery Photo chosen by the user (RGB_565 downsampled)
 * 2: System / Live Wallpaper pass-through (fully transparent!)
 */
public class WallpaperBackdropView extends View {
    private Bitmap bitmap;
    private String currentKey = "";
    private int wallpaperMode = ThemeManager.WP_MODE_THEME;
    private float pageParallax = 0f;
    private float tiltX = 0f;
    private float tiltY = 0f;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dstRect = new RectF();

    public WallpaperBackdropView(Context context) {
        super(context);
        // Single-pass darkening eliminates full-screen second drawColor() overdraw!
        paint.setColorFilter(new android.graphics.LightingColorFilter(0xFFD2D8E4, 0));
    }

    public void applyThemeManager(ThemeManager tm) {
        int mode = tm.getWallpaperMode();
        this.wallpaperMode = mode;

        if (mode == ThemeManager.WP_MODE_SYSTEM) {
            currentKey = "system";
            bitmap = null;
            invalidate();
            return;
        }

        if (mode == ThemeManager.WP_MODE_CUSTOM) {
            String path = tm.getCustomWallpaperPath();
            if (path != null) {
                loadCustomFile(path);
                return;
            }
        }
        setWallpaperRes(tm.getActiveTheme().wallpaperRes);
    }

    private void loadCustomFile(String path) {
        String key = "custom_" + path + "_" + new java.io.File(path).lastModified();
        if (key.equals(currentKey) && bitmap != null && !bitmap.isRecycled()) return;
        currentKey = key;

        Bitmap cached = PerformanceEngine.get().getBitmap(key);
        if (cached != null && !cached.isRecycled()) {
            bitmap = cached;
            invalidate();
            return;
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);

        int sample = 1;
        while ((bounds.outHeight / sample) > Math.max(960, dm.heightPixels) * 1.4f
                && (bounds.outWidth / sample) > Math.max(540, dm.widthPixels) * 1.4f) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        try {
            bitmap = BitmapFactory.decodeFile(path, opts);
            if (bitmap != null) PerformanceEngine.get().putBitmap(key, bitmap);
        } catch (OutOfMemoryError e) {
            opts.inSampleSize = Math.max(2, sample * 2);
            bitmap = BitmapFactory.decodeFile(path, opts);
        }
        invalidate();
    }

    public void setWallpaperRes(int resId) {
        String key = "wp_565_" + resId;
        if (key.equals(currentKey) && bitmap != null && !bitmap.isRecycled()) return;
        currentKey = key;

        Bitmap cached = PerformanceEngine.get().getBitmap(key);
        if (cached != null && !cached.isRecycled()) {
            bitmap = cached;
            invalidate();
            return;
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(getResources(), resId, bounds);

        int sample = 1;
        while ((bounds.outHeight / sample) > Math.max(960, dm.heightPixels) * 1.4f
                && (bounds.outWidth / sample) > Math.max(540, dm.widthPixels) * 1.4f) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        opts.inDither = true;
        try {
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
            if (bitmap != null) PerformanceEngine.get().putBitmap(key, bitmap);
        } catch (OutOfMemoryError e) {
            opts.inSampleSize = Math.max(2, sample * 2);
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
        }
        invalidate();
    }

    public void setPageParallax(float normalizedOffset) {
        float clamped = Math.max(-1.2f, Math.min(1.2f, normalizedOffset));
        if (Math.abs(clamped - pageParallax) > 0.012f) {
            pageParallax = clamped;
            invalidate();
        }
    }

    public void setTilt(float tx, float ty) {
        if (Math.abs(tx - tiltX) > 0.035f || Math.abs(ty - tiltY) > 0.035f) {
            tiltX = Math.max(-1f, Math.min(1f, tx));
            tiltY = Math.max(-1f, Math.min(1f, ty));
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (wallpaperMode == ThemeManager.WP_MODE_SYSTEM) {
            // Transparent so the real Android System / Live Wallpaper shows right through!
            canvas.drawColor(Color.parseColor("#24020612"));
            return;
        }
        if (bitmap == null || bitmap.isRecycled()) {
            canvas.drawColor(Color.parseColor("#040914"));
            return;
        }

        float vw = getWidth();
        float vh = getHeight();
        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();
        float scale = Math.max(vw / bw, vh / bh) * 1.09f;
        float dw = bw * scale;
        float dh = bh * scale;

        float maxShiftX = (dw - vw) * 0.45f;
        float maxShiftY = (dh - vh) * 0.45f;
        float left = (vw - dw) * 0.5f - pageParallax * maxShiftX * 0.55f + tiltX * maxShiftX * 0.4f;
        float top = (vh - dh) * 0.5f + tiltY * maxShiftY * 0.4f;

        dstRect.set(left, top, left + dw, top + dh);
        canvas.drawBitmap(bitmap, null, dstRect, paint);
    }
}
