package com.nextlauncher3d.animations;

import android.view.View;
import android.view.animation.Animation;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.Transformation;

/**
 * Port of {@code DelGLViewAnim.smali}:
 * Independent X/Y scale curves (types 3 & 4, +0.5f offset).
 * Once scaleY <= 0.55f, latches {@code fadeStarted = true} and linearly fades alpha to 0.
 */
public class DeleteIconAnim extends Animation {
    private final Interpolator scaleXInterp = InterpolatorFactory.getInterpolator(InterpolatorFactory.TYPE_SCALE_X_BOUNCE);
    private final Interpolator scaleYInterp = InterpolatorFactory.getInterpolator(InterpolatorFactory.TYPE_SCALE_Y_BOUNCE);
    private final Interpolator alphaInterp = new LinearInterpolator();

    private boolean fadeStarted = false;
    private float pivotX;
    private float pivotY;
    private final View targetView;

    public DeleteIconAnim(float pivotX, float pivotY, View targetView) {
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.targetView = targetView;
        setDuration(360L);
        setFillAfter(true);
    }

    public DeleteIconAnim(View targetView) {
        this(0f, 0f, targetView);
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        if (pivotX == 0f && pivotY == 0f) {
            pivotX = width * 0.5f;
            pivotY = height * 0.5f;
        }
        fadeStarted = false;
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float sx = scaleXInterp.getInterpolation(interpolatedTime) + 0.5f;
        float sy = scaleYInterp.getInterpolation(interpolatedTime) + 0.5f;
        float a = alphaInterp.getInterpolation(interpolatedTime);

        if (sy <= 0.55f) {
            fadeStarted = true;
        }

        t.getMatrix().setScale(Math.max(0.05f, sx), Math.max(0.05f, sy), pivotX, pivotY);

        if (fadeStarted) {
            float alpha = Math.max(0f, 1f - a);
            t.setAlpha(alpha);
            if (targetView != null) {
                targetView.setAlpha(alpha);
            }
        }
    }
}
