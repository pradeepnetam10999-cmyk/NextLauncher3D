package com.nextlauncher3d.animations;

import android.view.View;
import android.view.animation.Animation;
import android.view.animation.Transformation;

/**
 * Port of {@code QuickInOutGLAnimation.smali} and {@code e.smali} ({@code QuickInOutAnimation.java}):
 * - Enter (isIn=true): scale 0.0f -> 1.0f, alpha 0 -> 1
 * - Exit  (isIn=false): scale 1.0f -> 0.2f, alpha 1 -> 0
 * Around the center (0.5f, 0.5f), duration 250ms (GL mode) / 300ms (View mode).
 */
public class QuickInOutAnimation extends Animation {
    private final boolean isIn;
    private final View targetView;
    private float pivotX;
    private float pivotY;

    public QuickInOutAnimation(View targetView, boolean isIn) {
        this(targetView, isIn, 280L);
    }

    public QuickInOutAnimation(View targetView, boolean isIn, long durationMs) {
        this.targetView = targetView;
        this.isIn = isIn;
        setDuration(durationMs);
        setFillAfter(true);
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float startScale = isIn ? 0.0f : 1.0f;
        float endScale = isIn ? 1.0f : 0.2f;
        float startAlpha = isIn ? 0.0f : 1.0f;
        float endAlpha = isIn ? 1.0f : 0.0f;

        float scale = startScale + (endScale - startScale) * interpolatedTime;
        float alpha = startAlpha + (endAlpha - startAlpha) * interpolatedTime;

        t.getMatrix().setScale(scale, scale, pivotX, pivotY);
        t.setAlpha(alpha);
        if (targetView != null) {
            targetView.setAlpha(alpha);
        }
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        pivotX = resolveSize(RELATIVE_TO_SELF, 0.5f, width, parentWidth);
        pivotY = resolveSize(RELATIVE_TO_SELF, 0.5f, height, parentHeight);
    }
}
