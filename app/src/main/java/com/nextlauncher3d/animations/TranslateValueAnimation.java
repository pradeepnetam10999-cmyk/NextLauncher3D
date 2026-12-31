package com.nextlauncher3d.animations;

import android.view.animation.Animation;
import android.view.animation.Transformation;

/**
 * Port of {@code TranslateValueAnimation.smali}:
 * Interruptible translation animation that preserves the current offset when retargeted
 * mid-flight via {@link #updateTarget(float, float)} or {@link #retargetWithRemaining(float, float)}.
 */
public class TranslateValueAnimation extends Animation {
    private static final double EPSILON = 1.0E-7;

    private float lastProgress = 0f;
    private final float baseX;
    private final float baseY;
    private float targetX;
    private float targetY;
    private float offsetX = 0f;
    private float offsetY = 0f;
    private long durationMs;

    public TranslateValueAnimation(float fromX, float toX, float fromY, float toY, long durationMs) {
        this.baseX = fromX;
        this.targetX = toX;
        this.baseY = fromY;
        this.targetY = toY;
        this.durationMs = durationMs;
        setDuration(durationMs);
        setFillAfter(true);
    }

    private void setTarget(float newX, float newY) {
        this.targetX = newX;
        this.targetY = newY;
    }

    /** Matches {@code a(FF)} in TranslateValueAnimation.smali */
    public void updateTarget(float newX, float newY) {
        float ratio;
        long newDuration;
        if (lastProgress >= 1.0f) {
            ratio = 1.0f;
            newDuration = durationMs;
        } else {
            ratio = lastProgress;
            newDuration = (long) (lastProgress * durationMs);
        }
        offsetX += (targetX - (baseX + offsetX)) * ratio;
        offsetY += (targetY - (baseY + offsetY)) * ratio;
        setDuration(Math.max(40L, newDuration));
        setTarget(newX, newY);
    }

    /** Matches {@code b(FF)} in TranslateValueAnimation.smali */
    public void retargetWithRemaining(float newX, float newY) {
        float ratio;
        long newDuration;
        if (lastProgress > 1.0f) {
            ratio = 1.0f;
            newDuration = durationMs;
        } else {
            ratio = lastProgress;
            newDuration = (long) ((1.0f - lastProgress) * durationMs);
        }
        offsetX += (targetX - (baseX + offsetX)) * ratio;
        offsetY += (targetY - (baseY + offsetY)) * ratio;
        durationMs = Math.max(40L, newDuration);
        setDuration(durationMs);
        setTarget(newX, newY);
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        lastProgress = interpolatedTime;
        float tx = targetX - (baseX + offsetX);
        float ty = targetY - (baseY + offsetY);

        if (Math.abs((baseX + offsetX) - targetX) > EPSILON) {
            tx = offsetX + (targetX - (baseX + offsetX)) * interpolatedTime;
        }
        if (Math.abs((baseY + offsetY) - targetY) > EPSILON) {
            ty = offsetY + (targetY - (baseY + offsetY)) * interpolatedTime;
        }

        t.getMatrix().setTranslate(tx, ty);
    }
}
