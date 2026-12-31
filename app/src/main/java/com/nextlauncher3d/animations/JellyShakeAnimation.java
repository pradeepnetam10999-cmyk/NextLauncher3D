package com.nextlauncher3d.animations;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.animation.Interpolator;

/**
 * Port of {@code b.smali} & {@code c.smali} ({@code JellyShakeAnimaiton.java}):
 * Deforms a 1x1 mesh (4 corners) using {@link Canvas#drawBitmapMesh} with dp-scaled random
 * corner displacements over 700ms (0x2bc):
 * - First 15% of duration: expands via {@code sin((t / 0.15) * π / 2)}.
 * - Remaining 85%: springs back via {@link DampingInterpolator}(3, 0.4f).
 */
public class JellyShakeAnimation {
    public static final int MODE_TOP_TWO_CORNERS = 0;
    public static final int MODE_ALL_FOUR_CORNERS = 1;

    private static final int[] SIGNS = {-1, 1};
    private static final long DURATION_MS = 700L;
    private static final float EXPAND_PHASE = 0.15f;

    private final float[] cornerOffsetX = new float[4];
    private final float[] cornerOffsetY = new float[4];
    private final float[] meshVerts = new float[8]; // 2x2 vertices = 4 (x, y) pairs
    private final Interpolator damping = new DampingInterpolator(3, 0.4f);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private long startTimeMs = -1L;
    private boolean running = false;
    private final int mode;
    private final float density;

    public JellyShakeAnimation(Context context, int mode) {
        this.mode = mode;
        this.density = context.getResources().getDisplayMetrics().density;
    }

    private float dp(int value) {
        return value * density;
    }

    private float randomRange(float min, float max) {
        return min + (max - min) * (float) Math.random();
    }

    public void start() {
        if (mode == MODE_ALL_FOUR_CORNERS) {
            // f=10dp..g=24dp, h=7dp..i=15dp, random Y sign
            float xMin = dp(6), xMax = dp(14);
            float yMin = dp(4), yMax = dp(10);
            cornerOffsetX[0] = -randomRange(xMin, xMax);
            cornerOffsetY[0] = randomRange(yMin, yMax) * SIGNS[(int) (Math.random() * 2)];
            cornerOffsetX[1] = randomRange(xMin, xMax);
            cornerOffsetY[1] = randomRange(yMin, yMax) * SIGNS[(int) (Math.random() * 2)];
            cornerOffsetX[2] = -randomRange(xMin, xMax);
            cornerOffsetY[2] = randomRange(yMin, yMax) * SIGNS[(int) (Math.random() * 2)];
            cornerOffsetX[3] = randomRange(xMin, xMax);
            cornerOffsetY[3] = randomRange(yMin, yMax) * SIGNS[(int) (Math.random() * 2)];
        } else {
            // b=5dp..c=22dp, d=7dp..e=27dp (scaled nicely for crisp icon readability)
            float xMin = dp(4), xMax = dp(12);
            float yMin = dp(5), yMax = dp(14);
            cornerOffsetX[0] = -randomRange(xMin, xMax);
            cornerOffsetY[0] = randomRange(yMin, yMax);
            cornerOffsetX[1] = randomRange(xMin, xMax);
            cornerOffsetY[1] = randomRange(yMin, yMax);
            cornerOffsetX[2] = 0f;
            cornerOffsetY[2] = 0f;
            cornerOffsetX[3] = 0f;
            cornerOffsetY[3] = 0f;
        }
        startTimeMs = android.os.SystemClock.uptimeMillis();
        running = true;
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Draws {@code bitmap} deformed inside {@code (left, top, right, bottom)}.
     * Returns {@code true} if the animation is still active and needs another frame.
     */
    public boolean draw(Canvas canvas, Bitmap bitmap, float left, float top, float right, float bottom) {
        if (!running || bitmap == null || bitmap.isRecycled()) {
            return false;
        }
        long elapsed = android.os.SystemClock.uptimeMillis() - startTimeMs;
        float progress = Math.min(1.0f, Math.max(0f, elapsed / (float) DURATION_MS));

        float factor;
        boolean rebounding;
        if (progress <= EXPAND_PHASE) {
            rebounding = false;
            factor = (float) Math.sin((progress / EXPAND_PHASE) * (Math.PI * 0.5));
        } else {
            rebounding = true;
            float u = (progress - EXPAND_PHASE) / (1.0f - EXPAND_PHASE);
            factor = damping.getInterpolation(u);
        }

        float scale = rebounding ? (1.0f - factor) : factor;

        // Top-left (0), Top-right (1), Bottom-left (2), Bottom-right (3)
        float[] bx = {left, right, left, right};
        float[] by = {top, top, bottom, bottom};
        for (int i = 0; i < 4; i++) {
            meshVerts[i * 2] = bx[i] + cornerOffsetX[i] * scale;
            meshVerts[i * 2 + 1] = by[i] + cornerOffsetY[i] * scale;
        }

        canvas.drawBitmapMesh(bitmap, 1, 1, meshVerts, 0, null, 0, paint);

        if (progress >= 1.0f) {
            running = false;
            return false;
        }
        return true;
    }
}
