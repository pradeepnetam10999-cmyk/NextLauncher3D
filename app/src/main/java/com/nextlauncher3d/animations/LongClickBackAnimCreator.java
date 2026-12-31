package com.nextlauncher3d.animations;

import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.BounceInterpolator;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;

/**
 * Port of {@code d.smali} ({@code LongClickIconBackAnimCreator.java}):
 * Creates damped move-back and bounce-back animations when dropping an icon.
 */
public class LongClickBackAnimCreator {

    /** Matches {@code a(FFIZ)} in d.smali */
    public static AnimationSet createMoveBackAnim(float dx, float dy, int durationMs, boolean toOrigin) {
        float fromScale = LongClickIconAnim.PICKUP_SCALE; // 1.21f
        float toScale = 1.0f;
        float fromX = dx, toX = 0f, fromY = dy, toY = 0f;

        if (!toOrigin) {
            toX = -dx;
            toY = -dy;
            fromX = 0f;
            fromY = 0f;
            fromScale = 1.0f;
            toScale = LongClickIconAnim.INVERSE_SCALE; // 0.8264f
        }

        AnimationSet set = new AnimationSet(true);
        set.setFillBefore(true);

        ScaleAnimation scale = new ScaleAnimation(
                fromScale, toScale,
                fromScale, toScale,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        scale.setFillEnabled(true);
        scale.setFillAfter(true);
        scale.setDuration(durationMs);

        TranslateAnimation translate = new TranslateAnimation(fromX, toX, fromY, toY);
        translate.setFillEnabled(true);
        translate.setFillAfter(true);
        translate.setDuration(durationMs);

        set.addAnimation(translate);
        set.addAnimation(scale);
        set.setInterpolator(new DampingInterpolator(2, 0.3f));
        return set;
    }

    /** Matches {@code a()} in d.smali: 1.21f -> 1.0f over 550ms (0x226) with BounceInterpolator */
    public static Animation createBounceBackAnim() {
        ScaleAnimation scale = new ScaleAnimation(
                LongClickIconAnim.PICKUP_SCALE, 1.0f,
                LongClickIconAnim.PICKUP_SCALE, 1.0f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        scale.setDuration(550L);
        scale.setInterpolator(new BounceInterpolator());
        return scale;
    }
}
