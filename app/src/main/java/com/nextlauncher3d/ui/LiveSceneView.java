package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Ultra-smooth GPU hardware-accelerated ambient 3D orbital rings & starfield layer.
 * Replaces translucent GLSurfaceView punch-through to eliminate ALL Z-order glitches,
 * SurfaceView touch delays, and frame drops!
 */
public class LiveSceneView extends View {
    private static final int STAR_COUNT = 28;
    private static final long AMBIENT_FRAME_DELAY_MS = 38L; // ~26 fps calm ambient = huge GPU/battery savings!

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final float[] starX = new float[STAR_COUNT];
    private final float[] starY = new float[STAR_COUNT];
    private final float[] starR = new float[STAR_COUNT];
    private final float[] starSpeed = new float[STAR_COUNT];
    private final RectF oval = new RectF();

    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#2979FF");
    private float pageParallax = 0f;
    private boolean liveFxEnabled = true;
    private boolean active = false;
    private boolean pausedByInteraction = false;
    private long lastTickMs = 0L;
    private float phase = 0f;

    // Pulse ring state
    private float pulseX = 0f, pulseY = 0f;
    private float pulseProgress = 1f;

    private final Runnable ambientTick = new Runnable() {
        @Override public void run() {
            if (active && liveFxEnabled && !pausedByInteraction) {
                invalidate();
            }
        }
    };

    public LiveSceneView(Context context) {
        super(context);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(1.8f));
        secRingPaint.setStyle(Paint.Style.STROKE);
        secRingPaint.setStrokeWidth(dp(1.3f));
        pulsePaint.setStyle(Paint.Style.STROKE);

        Random rng = new Random(2026L);
        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] = rng.nextFloat();
            starY[i] = rng.nextFloat();
            starR[i] = dp(0.9f + rng.nextFloat() * 1.8f);
            starSpeed[i] = 0.004f + rng.nextFloat() * 0.012f;
        }
        applyTheme(accentColor, secondaryColor);
    }

    public void applyTheme(int accent, int secondary) {
        this.accentColor = accent;
        this.secondaryColor = secondary;
        ringPaint.setColor(Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
        secRingPaint.setColor(Color.argb(70, Color.red(secondary), Color.green(secondary), Color.blue(secondary)));
        starPaint.setColor(Color.argb(145, Color.red(accent), Color.green(accent), Color.blue(accent)));
        invalidate();
    }

    public void setLiveFxEnabled(boolean enabled) {
        this.liveFxEnabled = enabled;
        removeCallbacks(ambientTick);
        setVisibility(enabled ? VISIBLE : GONE);
        if (enabled && active && !pausedByInteraction) invalidate();
    }

    public void setPageParallax(float offset) {
        this.pageParallax = offset;
    }

    public void setPausedByInteraction(boolean paused) {
        if (this.pausedByInteraction == paused) return;
        this.pausedByInteraction = paused;
        removeCallbacks(ambientTick);
        if (!paused && active && liveFxEnabled) {
            lastTickMs = SystemClock.uptimeMillis();
            postDelayed(ambientTick, AMBIENT_FRAME_DELAY_MS);
        }
    }

    public void setActive(boolean active) {
        this.active = active;
        removeCallbacks(ambientTick);
        if (active && liveFxEnabled && !pausedByInteraction) {
            lastTickMs = SystemClock.uptimeMillis();
            postDelayed(ambientTick, AMBIENT_FRAME_DELAY_MS);
        }
    }

    public void triggerPulse(float x, float y) {
        if (!liveFxEnabled) return;
        this.pulseX = x;
        this.pulseY = y;
        this.pulseProgress = 0f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!liveFxEnabled) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.08f, Math.max(0.008f, (now - lastTickMs) / 1000f));
        lastTickMs = now;
        phase += dt;

        // 1. Gentle drifting cosmic particles
        for (int i = 0; i < STAR_COUNT; i++) {
            starY[i] -= starSpeed[i] * dt;
            if (starY[i] < -0.02f) starY[i] = 1.02f;
            float sx = (starX[i] * w) - pageParallax * dp(18f);
            float sy = starY[i] * h;
            canvas.drawCircle(sx, sy, starR[i], starPaint);
        }

        // 2. Twin rotating 3D tilted orbital ellipses
        float cx = w * 0.5f - pageParallax * dp(16f);
        float cy = h * 0.25f;
        float rx = Math.min(w * 0.42f, dp(165f));
        float ry = rx * 0.30f;

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate((float) Math.sin(phase * 0.35f) * 8f - 14f);
        oval.set(-rx, -ry, rx, ry);
        canvas.drawOval(oval, ringPaint);
        canvas.rotate(28f + (float) Math.cos(phase * 0.28f) * 6f);
        oval.set(-rx * 0.84f, -ry * 1.15f, rx * 0.84f, ry * 1.15f);
        canvas.drawOval(oval, secRingPaint);
        canvas.restore();

        // 3. Soft expanding tap pulse ring
        if (pulseProgress < 1f) {
            pulseProgress = Math.min(1f, pulseProgress + dt * 2.4f);
            float ease = 1f - (1f - pulseProgress) * (1f - pulseProgress);
            float rad = dp(72f) * ease;
            int alpha = (int) (145 * (1f - pulseProgress));
            pulsePaint.setColor(Color.argb(alpha, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            pulsePaint.setStrokeWidth(dp(3f) * (1f - pulseProgress * 0.6f));
            canvas.drawCircle(pulseX, pulseY, rad, pulsePaint);
            if (active && !pausedByInteraction) postInvalidateOnAnimation();
            return;
        }

        removeCallbacks(ambientTick);
        if (active && !pausedByInteraction) {
            postDelayed(ambientTick, AMBIENT_FRAME_DELAY_MS);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(ambientTick);
        super.onDetachedFromWindow();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
