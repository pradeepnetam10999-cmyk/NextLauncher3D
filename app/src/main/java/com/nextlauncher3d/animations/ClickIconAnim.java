package com.nextlauncher3d.animations;

import android.view.View;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.Transformation;

/**
 * Port of {@code ClickGLModeIconViewAnim.smali}:
 * Two-phase squash/stretch scale (remapped over [0, 0.5] and [0.5, 1.0])
 * combined with simultaneous alpha fade-out on the target view.
 */
public class ClickIconAnim extends Animation {
    private final Interpolator scaleXInterp;
    private final Interpolator scaleYInterp;
    private final Interpolator alphaInterp;
    private final View targetView;
    private float pivotX;
    private float pivotY;

    public ClickIconAnim(View targetView) {
        this.targetView = targetView;
        this.scaleXInterp = new DecelerateInterpolator(1.2f);
        this.scaleYInterp = t -> {
            // Subtle elastic pulse: 0.5 -> 0.85 -> 0.5 (plus +0.5f => 1.0 -> 1.35 -> 1.0)
            return 0.5f + 0.35f * (float) Math.sin(t * Math.PI);
        };
        this.alphaInterp = new LinearInterpolator();
        setDuration(260L);
        setFillAfter(false);
    }

    public ClickIconAnim(View targetView, Interpolator scaleX, Interpolator scaleY, Interpolator alpha) {
        this.targetView = targetView;
        this.scaleXInterp = scaleX;
        this.scaleYInterp = scaleY;
        this.alphaInterp = alpha;
        setDuration(260L);
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        pivotX = width * 0.5f;
        pivotY = height * 0.5f;
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float alphaProgress = alphaInterp.getInterpolation(interpolatedTime);

        float remapped = InterpolatorFactory.remapTime(0f, 0.5f, interpolatedTime);
        float sx = scaleXInterp.getInterpolation(remapped) * 0.5f + 0.5f;
        float sy = scaleYInterp.getInterpolation(remapped) + 0.5f;

        if (remapped == 1.0f) {
            float secondHalf = InterpolatorFactory.remapTime(0.5f, 1.0f, interpolatedTime);
            sx = (0.5f + 0.5f * scaleXInterp.getInterpolation(secondHalf)) + 0.5f;
            sy = scaleYInterp.getInterpolation(secondHalf) + 0.5f;
        }

        // Keep scale visually snappy around 1.0 -> 1.35 -> 1.0
        float finalSx = Math.max(0.75f, Math.min(1.45f, sx));
        float finalSy = Math.max(0.75f, Math.min(1.45f, sy));
        t.getMatrix().setScale(finalSx, finalSy, pivotX, pivotY);

        float alpha = Math.max(0f, 1f - alphaProgress * 0.65f);
        t.setAlpha(alpha);
        if (targetView != null) {
            targetView.setAlpha(alpha);
        }
    }
}
