package com.nextlauncher3d.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.nextlauncher3d.theme.ThemeManager;

/**
 * Hardware-accelerated (RenderThread) complete App Opening & Closing animation overlay.
 * Expands smoothly from the exact tapped icon coordinates to full screen before launching,
 * and collapses smoothly all the way back to that exact icon when returning to the Launcher!
 */
public class AppLaunchOverlayView extends FrameLayout {
    private final View bgScrim;
    private final FrameLayout card;
    private final ImageView iconImage;
    private final Rect lastRect = new Rect();
    private boolean hasPendingClose = false;
    private Animator runningAnim;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#E6060D1A"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new FrameLayout(context);
        iconImage = new ImageView(context);
        iconImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LayoutParams imgLp = new LayoutParams(dp(96), dp(96), Gravity.CENTER);
        card.addView(iconImage, imgLp);

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void cancelRunning() {
        if (runningAnim != null) {
            runningAnim.cancel();
            runningAnim = null;
        }
    }

    private void styleCard(int accentColor, boolean circular) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#FF0D1B30"), Color.parseColor("#FF050A14")});
        gd.setCornerRadius(circular ? dp(180) : dp(36));
        gd.setStroke(dp(2), Color.argb(180, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
        card.setBackground(gd);
    }

    public boolean hasPendingClose() {
        return hasPendingClose;
    }

    public void playOpen(Rect sourceRect, Drawable icon, ThemeManager tm, Runnable onLaunched) {
        cancelRunning();
        if (sourceRect != null && !sourceRect.isEmpty()) {
            lastRect.set(sourceRect);
        } else {
            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            lastRect.set(cx - dp(32), cy - dp(32), cx + dp(32), cy + dp(32));
        }

        int style = tm.getAppAnimStyle();
        long dur = tm.scaleDuration(style == ThemeManager.APP_ANIM_GLIDE_FADE ? 220L : 340L);
        int accent = tm.getAccentColor();

        iconImage.setImageDrawable(icon);
        styleCard(accent, style == ThemeManager.APP_ANIM_ORB_MORPH);
        setVisibility(VISIBLE);
        setAlpha(1f);

        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
        float sx = Math.max(0.10f, lastRect.width() / w);
        float sy = Math.max(0.10f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        card.setCameraDistance(w * getResources().getDisplayMetrics().density * 4.5f);
        card.setRotationY(0f);
        card.setScaleX(sx);
        card.setScaleY(sy);
        card.setTranslationX(dx);
        card.setTranslationY(dy);
        card.setAlpha(0.85f);
        bgScrim.setAlpha(0f);
        iconImage.setScaleX(1.3f);
        iconImage.setScaleY(1.3f);
        iconImage.setAlpha(1f);

        AnimatorSet set = new AnimatorSet();
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
            card.setScaleX(0.88f);
            card.setScaleY(0.88f);
            card.setTranslationX(w * 0.55f);
            card.setTranslationY(0f);
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, w * 0.55f, 0f),
                    ObjectAnimator.ofFloat(card, SCALE_X, 0.88f, 1f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, 0.88f, 1f),
                    ObjectAnimator.ofFloat(card, ALPHA, 0.5f, 1f)
            );
            set.setInterpolator(new DecelerateInterpolator(2.0f));
        } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            card.setScaleX(0.75f);
            card.setScaleY(0.75f);
            card.setTranslationX(0f);
            card.setTranslationY(0f);
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(card, ROTATION_Y, -75f, 0f),
                    ObjectAnimator.ofFloat(card, SCALE_X, 0.72f, 1f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, 0.72f, 1f),
                    ObjectAnimator.ofFloat(card, ALPHA, 0.4f, 1f)
            );
            set.setInterpolator(new DecelerateInterpolator(1.8f));
        } else if (style == ThemeManager.APP_ANIM_IOS_FLUID) {
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, dx, 0f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_Y, dy, 0f),
                    ObjectAnimator.ofFloat(card, SCALE_X, sx, 1f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, sy, 1f),
                    ObjectAnimator.ofFloat(card, ALPHA, 0.8f, 1f),
                    ObjectAnimator.ofFloat(iconImage, SCALE_X, 1.4f, 1f),
                    ObjectAnimator.ofFloat(iconImage, SCALE_Y, 1.4f, 1f)
            );
            set.setInterpolator(new DecelerateInterpolator(2.2f));
        } else if (style == ThemeManager.APP_ANIM_SPRING_ZOOM) {
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, dx, 0f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_Y, dy, 0f),
                    ObjectAnimator.ofFloat(card, SCALE_X, sx, 1f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, sy, 1f),
                    ObjectAnimator.ofFloat(card, ALPHA, 0.8f, 1f)
            );
            set.setInterpolator(new OvershootInterpolator(0.85f));
        } else {
            // ORB_MORPH or GLIDE_FADE
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, dx, 0f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_Y, dy, 0f),
                    ObjectAnimator.ofFloat(card, SCALE_X, sx, 1f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, sy, 1f),
                    ObjectAnimator.ofFloat(card, ALPHA, 0.6f, 1f)
            );
            set.setInterpolator(new DecelerateInterpolator(1.8f));
        }

        set.setDuration(dur);
        set.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override public void onAnimationCancel(Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(Animator a) {
                runningAnim = null;
                if (!cancelled) {
                    hasPendingClose = true;
                    if (onLaunched != null) onLaunched.run();
                }
            }
        });
        runningAnim = set;
        set.start();
    }

    public void playClose(ThemeManager tm, Runnable onDone) {
        hasPendingClose = false;
        cancelRunning();

        int style = tm.getAppAnimStyle();
        long dur = tm.scaleDuration(style == ThemeManager.APP_ANIM_GLIDE_FADE ? 200L : 320L);
        styleCard(tm.getAccentColor(), style == ThemeManager.APP_ANIM_ORB_MORPH);
        setVisibility(VISIBLE);

        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
        float sx = Math.max(0.08f, lastRect.width() / w);
        float sy = Math.max(0.08f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        card.setRotationY(0f);
        card.setScaleX(1f);
        card.setScaleY(1f);
        card.setTranslationX(0f);
        card.setTranslationY(0f);
        card.setAlpha(1f);
        bgScrim.setAlpha(0.9f);

        AnimatorSet set = new AnimatorSet();
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0.9f, 0f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, 0f, w * 0.85f),
                    ObjectAnimator.ofFloat(card, SCALE_X, 1f, 0.84f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, 1f, 0.84f),
                    ObjectAnimator.ofFloat(card, ALPHA, 1f, 0f)
            );
        } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0.9f, 0f),
                    ObjectAnimator.ofFloat(card, ROTATION_Y, 0f, 82f),
                    ObjectAnimator.ofFloat(card, SCALE_X, 1f, 0.65f),
                    ObjectAnimator.ofFloat(card, SCALE_Y, 1f, 0.65f),
                    ObjectAnimator.ofFloat(card, ALPHA, 1f, 0f)
            );
        } else {
            set.playTogether(
                    ObjectAnimator.ofFloat(bgScrim, ALPHA, 0.9f, 0f),
                    ObjectAnimator.ofFloat(card, TRANSLATION_X, 0f, dx),
                    ObjectAnimator.ofFloat(card, TRANSLATION_Y, 0f, dy),
                    ObjectAnimator.ofFloat(card, SCALE_X, 1f, sx),
                    ObjectAnimator.ofFloat(card, SCALE_Y, 1f, sy),
                    ObjectAnimator.ofFloat(card, ALPHA, 1f, 0f)
            );
        }
        set.setInterpolator(new AccelerateInterpolator(1.35f));
        set.setDuration(dur);
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                runningAnim = null;
                setVisibility(GONE);
                card.setTranslationX(0f);
                card.setTranslationY(0f);
                card.setRotationY(0f);
                card.setScaleX(1f);
                card.setScaleY(1f);
                if (onDone != null) onDone.run();
            }
        });
        runningAnim = set;
        set.start();
    }

    /** Full open -> brief hold -> close live preview used inside SettingsActivity! */
    public void playPreview(Drawable icon, ThemeManager tm) {
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        Rect r = new Rect(cx - dp(34), cy - dp(34), cx + dp(34), cy + dp(34));
        playOpen(r, icon, tm, () -> postDelayed(() -> playClose(tm, null), 260L));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
