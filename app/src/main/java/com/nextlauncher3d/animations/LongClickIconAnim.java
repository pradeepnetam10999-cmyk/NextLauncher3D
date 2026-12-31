package com.nextlauncher3d.animations;

import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.ScaleAnimation;

/**
 * Port of {@code LongClickIconAnim.smali}:
 * Pickup: scales 1.0f -> 1.21f over 288ms (0x120) with overshoot interpolator.
 * Release ({@link #createReleaseAnim()}): scales 0.8264f (1/1.21) -> 1.0f over 500ms (0x1f4)
 * with {@link DampingInterpolator}(2, 0.5f).
 */
public class LongClickIconAnim extends AnimationSet {
    public static final float PICKUP_SCALE = 1.21f;           // 0x3f9ae148
    public static final float INVERSE_SCALE = 0.82644624f;    // 0x3f5391fb (1.0f / 1.21f)

    public LongClickIconAnim(boolean shareInterpolator) {
        super(shareInterpolator);

        ScaleAnimation scale = new ScaleAnimation(
                1.0f, PICKUP_SCALE,
                1.0f, PICKUP_SCALE,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        scale.setFillEnabled(true);
        scale.setFillAfter(true);
        scale.setDuration(288L);

        setInterpolator(InterpolatorFactory.getInterpolator(InterpolatorFactory.TYPE_OVERSHOOT, 2));
        setFillBefore(false);
        setFillAfter(true);
        addAnimation(scale);
    }

    /** Matches static method {@code b()} in LongClickIconAnim.smali */
    public static Animation createReleaseAnim() {
        ScaleAnimation scale = new ScaleAnimation(
                INVERSE_SCALE, 1.0f,
                INVERSE_SCALE, 1.0f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        scale.setDuration(500L);
        scale.setInterpolator(new DampingInterpolator(2, 0.5f));
        scale.setFillEnabled(true);
        scale.setFillBefore(true);
        return scale;
    }
}
