package com.nextlauncher3d.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.nextlauncher3d.theme.ThemeManager;

/**
 * Bulletproof, silky-smooth App Opening & Closing Morph Overlay:
 * - Guaranteed launch callback via Handler failsafe so an app NEVER fails to open!
 * - Smooth slow closing animation (PathInterpolator(0.22, 1.0, 0.36, 1.0)) with generous
 *   duration so the eye clearly sees & feels the entire collapse back to the exact icon!
 */
public class AppLaunchOverlayView extends FrameLayout {
    // Silky fluid ease-out curve (slow, graceful landing instead of abrupt drop!)
    private static final PathInterpolator FLUID_CLOSE = new PathInterpolator(0.22f, 0.0f, 0.25f, 1.0f);

    private final View bgScrim;
    private final FrameLayout card;
    private final GradientDrawable cardBg;
    private final ImageView iconImage;
    private final View glowRing;
    private final GradientDrawable glowBg;
    private final Rect lastRect = new Rect();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean hasPendingClose = false;
    private ValueAnimator animator;
    private Runnable failsafeLaunch;
    private Runnable safetyAutoHide;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#E6040914"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#FF10203A"), Color.parseColor("#FF050A14")});

        card = new FrameLayout(context);
        card.setBackground(cardBg);

        glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowRing = new View(context);
        glowRing.setBackground(glowBg);
        card.addView(glowRing, new LayoutParams(dp(190), dp(190), Gravity.CENTER));

        iconImage = new ImageView(context);
        iconImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(iconImage, new LayoutParams(dp(106), dp(106), Gravity.CENTER));

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void cancelAnim() {
        if (failsafeLaunch != null) {
            mainHandler.removeCallbacks(failsafeLaunch);
            failsafeLaunch = null;
        }
        if (safetyAutoHide != null) {
            mainHandler.removeCallbacks(safetyAutoHide);
            safetyAutoHide = null;
        }
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    public boolean hasPendingClose() {
        return hasPendingClose;
    }

    public void scheduleSafetyAutoHide(long delayMs, java.util.concurrent.Callable<Boolean> stillVisibleOnHome) {
        if (safetyAutoHide != null) mainHandler.removeCallbacks(safetyAutoHide);
        safetyAutoHide = () -> {
            safetyAutoHide = null;
            try {
                if (Boolean.TRUE.equals(stillVisibleOnHome.call())) {
                    forceHide();
                }
            } catch (Exception ignored) {
                forceHide();
            }
        };
        mainHandler.postDelayed(safetyAutoHide, delayMs);
    }

    public void forceHide() {
        cancelAnim();
        hasPendingClose = false;
        setVisibility(GONE);
    }

    public void playOpen(Rect sourceRect, Drawable icon, ThemeManager tm, Runnable onLaunch) {
        cancelAnim();
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;

        if (sourceRect != null && !sourceRect.isEmpty()) {
            lastRect.set(sourceRect);
        } else {
            int cx = (int) (w / 2f);
            int cy = (int) (h / 2f);
            lastRect.set(cx - dp(32), cy - dp(32), cx + dp(32), cy + dp(32));
        }

        int style = tm.getAppAnimStyle();
        long dur = tm.getAppOpenDurationMs();
        int accent = tm.getAccentColor();

        iconImage.setImageDrawable(icon);
        glowBg.setColor(Color.argb(68, Color.red(accent), Color.green(accent), Color.blue(accent)));
        cardBg.setStroke(dp(2), Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent)));

        setVisibility(VISIBLE);
        setAlpha(1f);
        card.setCameraDistance(Math.max(1800f, w * 2.5f));
        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);

        float sx = Math.max(0.08f, lastRect.width() / w);
        float sy = Math.max(0.08f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;
        float startRadius = (style == ThemeManager.APP_ANIM_ORB_MORPH) ? dp(260) : dp(96);

        final boolean[] launched = {false};
        final Runnable fireLaunch = () -> {
            if (!launched[0]) {
                launched[0] = true;
                hasPendingClose = true;
                if (failsafeLaunch != null) {
                    mainHandler.removeCallbacks(failsafeLaunch);
                    failsafeLaunch = null;
                }
                if (onLaunch != null) onLaunch.run();
            }
        };

        // Failsafe guarantees the app ALWAYS opens promptly even if Animator Scale is 0!
        failsafeLaunch = fireLaunch;
        mainHandler.postDelayed(failsafeLaunch, Math.min(dur, 420L));

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        if (style == ThemeManager.APP_ANIM_SPRING_ZOOM) {
            va.setInterpolator(new OvershootInterpolator(0.65f));
        } else {
            va.setInterpolator(new DecelerateInterpolator(2.0f));
        }

        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float ct = Math.max(0f, Math.min(1f, t));
            bgScrim.setAlpha(Math.min(1f, ct * 1.15f));
            cardBg.setCornerRadius(Math.max(0f, startRadius * (1f - ct)));
            cardBg.setStroke(Math.max(0, (int) (dp(2) * (1f - ct))),
                    Color.argb((int) (190 * (1f - ct * 0.8f)), Color.red(accent), Color.green(accent), Color.blue(accent)));

            if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
                card.setTranslationX((1f - t) * w * 0.65f);
                card.setTranslationY(0f);
                card.setRotationY((1f - ct) * -18f);
                float sc = 0.78f + 0.22f * t;
                card.setScaleX(sc);
                card.setScaleY(sc);
            } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
                card.setTranslationX(dx * (1f - t));
                card.setTranslationY(dy * (1f - t));
                card.setRotationY((1f - ct) * -82f);
                card.setScaleX(sx + (1f - sx) * t);
                card.setScaleY(sy + (1f - sy) * t);
            } else {
                card.setRotationY(0f);
                card.setTranslationX(dx * (1f - t));
                card.setTranslationY(dy * (1f - t));
                card.setScaleX(sx + (1f - sx) * t);
                card.setScaleY(sy + (1f - sy) * t);
            }

            card.setAlpha(0.70f + 0.30f * ct);
            iconImage.setScaleX(1.32f - 0.32f * ct);
            iconImage.setScaleY(1.32f - 0.32f * ct);
            glowRing.setScaleX(0.6f + 1.8f * ct);
            glowRing.setScaleY(0.6f + 1.8f * ct);
            glowRing.setAlpha(1f - ct * 0.65f);

            if (ct >= 0.42f) fireLaunch.run();
        });

        va.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override public void onAnimationCancel(Animator animation) { cancelled = true; }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                if (!cancelled) fireLaunch.run();
            }
        });
        animator = va;
        va.start();
    }

    public void playClose(ThemeManager tm, Runnable onDone) {
        hasPendingClose = false;
        cancelAnim();

        int style = tm.getAppAnimStyle();
        long dur = tm.getAppCloseDurationMs();
        int accent = tm.getAccentColor();

        setVisibility(VISIBLE);
        setAlpha(1f);

        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        float sx = Math.max(0.08f, lastRect.width() / w);
        float sy = Math.max(0.08f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;
        float endRadius = (style == ThemeManager.APP_ANIM_ORB_MORPH) ? dp(260) : dp(96);

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        card.setCameraDistance(Math.max(1800f, w * 2.5f));

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        // Smooth, visibly unhurried closing easing (no abrupt drop in first 25%!)
        va.setInterpolator(FLUID_CLOSE);
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            bgScrim.setAlpha(Math.max(0f, 1f - t));
            cardBg.setCornerRadius(endRadius * t);
            cardBg.setStroke(Math.max(0, (int) (dp(2) * (1f - t * 0.45f))),
                    Color.argb((int) (200 * (1f - t * 0.55f)), Color.red(accent), Color.green(accent), Color.blue(accent)));

            if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
                card.setTranslationX(t * w * 0.95f);
                card.setTranslationY(0f);
                card.setRotationY(t * 24f);
                float sc = 1f - 0.28f * t;
                card.setScaleX(sc);
                card.setScaleY(sc);
            } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
                card.setTranslationX(dx * t);
                card.setTranslationY(dy * t);
                card.setRotationY(t * 82f);
                card.setScaleX(1f + (sx - 1f) * t);
                card.setScaleY(1f + (sy - 1f) * t);
            } else {
                card.setRotationY(0f);
                card.setTranslationX(dx * t);
                card.setTranslationY(dy * t);
                card.setScaleX(1f + (sx - 1f) * t);
                card.setScaleY(1f + (sy - 1f) * t);
            }

            // Keep card clearly visible through 80% of close so user truly SEES it shrink into the icon!
            float fade = (t < 0.72f) ? 1f : Math.max(0f, 1f - (t - 0.72f) / 0.28f);
            card.setAlpha(fade);
            iconImage.setScaleX(1.0f + 0.30f * t);
            iconImage.setScaleY(1.0f + 0.30f * t);
            glowRing.setScaleX(2.0f - 1.2f * t);
            glowRing.setScaleY(2.0f - 1.2f * t);
            glowRing.setAlpha((1f - t) * 0.8f);
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                setVisibility(GONE);
                card.setTranslationX(0f);
                card.setTranslationY(0f);
                card.setRotationY(0f);
                card.setScaleX(1f);
                card.setScaleY(1f);
                card.setAlpha(1f);
                if (onDone != null) onDone.run();
            }
        });
        animator = va;
        va.start();
    }

    public void playPreview(Drawable icon, ThemeManager tm) {
        int cx = (getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels) / 2;
        int cy = (getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels) / 2;
        Rect r = new Rect(cx - dp(36), cy - dp(36), cx + dp(36), cy + dp(36));
        playOpen(r, icon, tm, () -> postDelayed(() -> playClose(tm, null), 360L));
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
