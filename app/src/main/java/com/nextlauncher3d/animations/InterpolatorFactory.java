package com.nextlauncher3d.animations;

import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Time remapping and interpolator factory matching Next Launcher 3D's
 * {@code com.go.gl.animation.InterpolatorFactory}.
 */
public final class InterpolatorFactory {
    public static final int TYPE_LINEAR = 0;
    public static final int TYPE_ACCELERATE = 1;
    public static final int TYPE_DECELERATE = 2;
    public static final int TYPE_SCALE_X_BOUNCE = 3;
    public static final int TYPE_SCALE_Y_BOUNCE = 4;
    public static final int TYPE_EASE_IN_OUT = 5;
    public static final int TYPE_OVERSHOOT = 6;

    private InterpolatorFactory() {}

    /**
     * Remaps normalized time {@code t} from range [{@code start}, {@code end}] into [0, 1].
     */
    public static float remapTime(float start, float end, float t) {
        if (end <= start) return 1f;
        float r = (t - start) / (end - start);
        if (r <= 0f) return 0f;
        if (r >= 1f) return 1f;
        return r;
    }

    public static Interpolator getInterpolator(int type) {
        return getInterpolator(type, 1);
    }

    public static Interpolator getInterpolator(int type, int param) {
        switch (type) {
            case TYPE_ACCELERATE:
                return new AccelerateInterpolator();
            case TYPE_DECELERATE:
                return new DecelerateInterpolator();
            case TYPE_SCALE_X_BOUNCE:
                // Squash & rebound curve for horizontal scale (offset +0.5f => 1.0 -> 0.65 -> 1.0)
                return t -> {
                    float s = (float) Math.sin(t * Math.PI);
                    return 0.5f - 0.12f * s;
                };
            case TYPE_SCALE_Y_BOUNCE:
                // Asymmetric vertical scale curve that dips below 0.05f (so +0.5f triggers <= 0.55f delete fade)
                return t -> {
                    if (t < 0.35f) {
                        float u = t / 0.35f;
                        return 0.5f + 0.18f * (float) Math.sin(u * Math.PI * 0.5f);
                    }
                    float u = (t - 0.35f) / 0.65f;
                    return 0.68f * (1f - u * u);
                };
            case TYPE_EASE_IN_OUT:
                return new AccelerateDecelerateInterpolator();
            case TYPE_OVERSHOOT:
                return new OvershootInterpolator(param > 0 ? param * 1.1f : 2.0f);
            case TYPE_LINEAR:
            default:
                return new LinearInterpolator();
        }
    }
}
