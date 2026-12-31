package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Renders the active HD 3D theme wallpaper with silky-smooth page-swipe parallax
 * and gyroscope/accelerometer tilt depth behind the transparent OpenGL ES 2.0 overlay.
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
        Bitmap old = bitmap;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
        } catch (OutOfMemoryError e) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            bitmap = BitmapFactory.decodeResource(getResources(), resId, opts);
        }
        if (old != null && !old.isRecycled()) {
            old.recycle();
        }
        invalidate();
    }

    public void setPageParallax(float normalizedOffset) {
        this.pageParallax = Math.max(-1.5f, Math.min(1.5f, normalizedOffset));
        invalidate();
    }

    public void setTilt(float tx, float ty) {
        this.tiltX = Math.max(-1f, Math.min(1f, tx));
        this.tiltY = Math.max(-1f, Math.min(1f, ty));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#040914"));
        if (bitmap == null || bitmap.isRecycled()) return;

        float vw = getWidth();
        float vh = getHeight();
        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();

        // Scale slightly larger than viewport so parallax panning never exposes edges
        float scale = Math.max(vw / bw, vh / bh) * 1.12f;
        float dw = bw * scale;
        float dh = bh * scale;

        float maxShiftX = (dw - vw) * 0.45f;
        float maxShiftY = (dh - vh) * 0.45f;

        float cx = (vw - dw) * 0.5f - pageParallax * maxShiftX * 0.55f + tiltX * maxShiftX * 0.42f;
        float cy = (vh - dh) * 0.5f + tiltY * maxShiftY * 0.42f;

        dstRect.set(cx, cy, cx + dw, cy + dh);
        canvas.drawBitmap(bitmap, null, dstRect, paint);

        // Subtle dark vignette for crisp icon & text readability across all bright themes
        canvas.drawColor(Color.parseColor("#2A020612"));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
            bitmap = null;
        }
        super.onDetachedFromWindow();
    }
}
