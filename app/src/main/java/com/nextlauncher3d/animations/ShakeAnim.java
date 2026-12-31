package com.nextlauncher3d.animations;

import android.view.animation.Animation;
import android.view.animation.Transformation;

/**
 * Port of {@code ShakeAnim.smali}:
 * Two-phase sinusoidal rotation wobble around the view's center.
 * Phase 1 ([0, 0.5]): oscillates between {@code fromDeg} and {@code toDeg}.
 * Phase 2 ([0.5, 1.0]): oscillates between 15° and -12°.
 * Returns cleanly to 0° when {@code interpolatedTime == 1.0f}.
 */
public class ShakeAnim extends Animation {
    private float pivotX;
    private float pivotY;
    private float phase1Progress = 0f;
    private float phase2Progress = 0f;
    private final float splitA = 0.5f;
    private final float splitB = 1.0f;
    private final float fromDeg;
    private final float toDeg;
    private final boolean autoCenter;

    public ShakeAnim(float fromDeg, float toDeg) {
        this.fromDeg = fromDeg;
        this.toDeg = toDeg;
        this.autoCenter = true;
        setDuration(420L);
    }

    /** Continuous gentle wobble preset for Next Launcher 3D Edit Mode */
    public static ShakeAnim createEditModeWobble(float amplitudeDeg, int seedOffset) {
        ShakeAnim anim = new ShakeAnim(-amplitudeDeg, amplitudeDeg);
        anim.setDuration(420L + (seedOffset % 5) * 35L);
        anim.setRepeatCount(INFINITE);
        anim.setRepeatMode(RESTART);
        return anim;
    }

    private float sinWave01(float p) {
        return (float) (Math.sin(p * (Math.PI * 2.0)) * 0.5 + 0.5);
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        if (autoCenter) {
            pivotX = width * 0.5f;
            pivotY = height * 0.5f;
        }
        phase1Progress = 0f;
        phase2Progress = 0f;
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float angle = 0f;
        if (interpolatedTime < 1.0f) {
            if (interpolatedTime <= splitA) {
                phase1Progress = InterpolatorFactory.remapTime(0f, splitA, interpolatedTime);
                angle = lerp(fromDeg, toDeg, sinWave01(phase1Progress));
            } else {
                phase2Progress = InterpolatorFactory.remapTime(splitA, splitB, interpolatedTime);
                // Exact phase-2 angles from ShakeAnim.smali (scaled down if looping edit wobble)
                float p2From = Math.abs(fromDeg) <= 5f ? toDeg * 0.85f : 15.0f;
                float p2To = Math.abs(toDeg) <= 5f ? fromDeg * 0.85f : -12.0f;
                angle = lerp(p2From, p2To, sinWave01(phase2Progress));
            }
        }
        t.getMatrix().setRotate(angle, pivotX, pivotY);
    }
}
