package com.nextlauncher3d.animations;

import android.view.animation.Interpolator;

/**
 * Damped harmonic oscillation interpolator matching Next Launcher 3D's
 * {@code com.go.gl.interpolator.DampingInterpolator(int bounceCount, float damping)}.
 */
public class DampingInterpolator implements Interpolator {
    private final int bounceCount;
    private final float damping;

    public DampingInterpolator(int bounceCount, float damping) {
        this.bounceCount = Math.max(1, bounceCount);
        this.damping = Math.max(0.05f, Math.min(1.0f, damping));
    }

    @Override
    public float getInterpolation(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        // Exponentially decaying cosine wave starting at 0 and settling smoothly at 1
        double decay = Math.exp(-4.5 * damping * t);
        double osc = Math.cos(2.0 * Math.PI * bounceCount * t);
        return (float) (1.0 - decay * osc);
    }
}
