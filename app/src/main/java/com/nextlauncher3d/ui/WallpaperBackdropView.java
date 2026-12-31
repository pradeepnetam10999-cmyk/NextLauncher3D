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

/**
 * Lag-free HD wallpaper view using downsampled {@link Bitmap.Config#RGB_565}
 * cached in {@link PerformanceEngine}'s LRU cache (50% less RAM, 2x faster GPU blitting).
 */
public class WallpaperBackdropView extends View {
    private Bitmap bitmap;
    private int currentResId = -1;
    private float pageParallax = 0f;
    private float tiltX = 0f;
    private float tiltY = 0f;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dstRect = new RectF();

    public WallpaperBackdropView(Context context) {
        super(context);
    }

    public void setWallpaperRes(int resId) {
        if (resId == currentResId && bitmap != null && !bitmap.isRecycled()) return;
        currentResId = resId;

        String cacheKey = "wp_565_" + resId;
        Bitmap cached = PerformanceEngine.get().getBitmap(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            bitmap = cached;
            invalidate();
            return;
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int reqW = Math.max(540, dm.widthPixels);
        int reqH = Math.max(960, dm.heightPixels);

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(getResources(), resId, bounds);

        int sample = 1;
        while ((bounds.outHeight / sample) > reqH * 1.4f && (bounds.outWidth / sample) > reqW * 1.4f) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565; // Half the RAM & super fast GPU upload
        opts.inDither = true;

        try {
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
            if (bitmap != null) {
                PerformanceEngine.get().putBitmap(cacheKey, bitmap);
            }
        } catch (OutOfMemoryError e) {
            opts.inSampleSize = Math.max(2, sample * 2);
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
        }
        invalidate();
    }

    public void setPageParallax(float normalizedOffset) {
        float clamped = Math.max(-1.2f, Math.min(1.2f, normalizedOffset));
        if (Math.abs(clamped - pageParallax) > 0.002f) {
            pageParallax = clamped;
            invalidate();
        }
    }

    public void setTilt(float tx, float ty) {
        if (Math.abs(tx - tiltX) > 0.025f || Math.abs(ty - tiltY) > 0.025f) {
            tiltX = Math.max(-1f, Math.min(1f, tx));
            tiltY = Math.max(-1f, Math.min(1f, ty));
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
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
        canvas.drawColor(Color.parseColor("#2E020612"));
    }
}
