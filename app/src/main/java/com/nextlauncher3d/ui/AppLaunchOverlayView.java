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
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.nextlauncher3d.theme.ThemeManager;

/**
 * Silky 60/90/120fps GPU-composited App Opening & Closing Morph Overlay:
 * - Zero per-frame GradientDrawable mutations (NO setCornerRadius/setStroke redraws!)
 * - Uses temporary LAYER_TYPE_HARDWARE only while animating for buttery frame pacing
 * - Synchronous t=0 state setup eliminates the 1-frame snap/hitch when returning Home
 * - Smooth cubic-bezier PathInterpolators for natural momentum without jerky bounce
 */
public class AppLaunchOverlayView extends FrameLayout {
    private static final PathInterpolator SILKY_OPEN = new PathInterpolator(0.20f, 0.0f, 0.14f, 1.0f);
    private static final PathInterpolator SILKY_CLOSE = new PathInterpolator(0.22f, 0.0f, 0.18f, 1.0f);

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
    private int lastAccent = 0;
    private int lastRadiusPx = -1;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#DC040914"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#FF10203A"), Color.parseColor("#FF050A14")});
        cardBg.setCornerRadius(dp(28));

        card = new FrameLayout(context);
        card.setBackground(cardBg);

        glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowRing = new View(context);
        glowRing.setBackground(glowBg);
        card.addView(glowRing, new LayoutParams(dp(196), dp(196), Gravity.CENTER));

        iconImage = new ImageView(context);
        iconImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(iconImage, new LayoutParams(dp(106), dp(106), Gravity.CENTER));

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void enableGpuLayers(boolean on) {
        int type = on ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (card.getLayerType() != type) card.setLayerType(type, null);
        if (bgScrim.getLayerType() != type) bgScrim.setLayerType(type, null);
    }

    private void applyStaticStyle(int accent, int style) {
        int rad = (style == ThemeManager.APP_ANIM_ORB_MORPH) ? dp(64) : dp(28);
        if (accent != lastAccent || rad != lastRadiusPx) {
            lastAccent = accent;
            lastRadiusPx = rad;
            glowBg.setColor(Color.argb(66, Color.red(accent), Color.green(accent), Color.blue(accent)));
            cardBg.setCornerRadius(rad);
            cardBg.setStroke(dp(2), Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent)));
        }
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
        enableGpuLayers(false);
        hasPendingClose = false;
        setVisibility(GONE);
    }

    private void applyFrameTransform(float t, float w, float h, float sx, float sy, float dx, float dy, int style, boolean closing) {
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
            float tx = closing ? (t * w * 0.96f) : ((1f - t) * w * 0.68f);
            float ry = closing ? (t * 20f) : ((1f - t) * -16f);
            float sc = closing ? (1f - 0.24f * t) : (0.80f + 0.20f * t);
            card.setTranslationX(tx);
            card.setTranslationY(0f);
            card.setRotationY(ry);
            card.setScaleX(sc);
            card.setScaleY(sc);
        } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            float p = closing ? t : (1f - t);
            card.setTranslationX(dx * p);
            card.setTranslationY(dy * p);
            card.setRotationY(closing ? (t * 78f) : (-(1f - t) * 78f));
            card.setScaleX(closing ? (1f + (sx - 1f) * t) : (sx + (1f - sx) * t));
            card.setScaleY(closing ? (1f + (sy - 1f) * t) : (sy + (1f - sy) * t));
        } else {
            float p = closing ? t : (1f - t);
            card.setRotationY(0f);
            card.setTranslationX(dx * p);
            card.setTranslationY(dy * p);
            card.setScaleX(closing ? (1f + (sx - 1f) * t) : (sx + (1f - sx) * t));
            card.setScaleY(closing ? (1f + (sy - 1f) * t) : (sy + (1f - sy) * t));
        }

        if (closing) {
            bgScrim.setAlpha(Math.max(0f, 1f - t));
            float fade = (t < 0.72f) ? 1f : Math.max(0f, 1f - (t - 0.72f) / 0.28f);
            card.setAlpha(fade);
            iconImage.setScaleX(1.0f + 0.26f * t);
            iconImage.setScaleY(1.0f + 0.26f * t);
            glowRing.setScaleX(1.9f - 1.1f * t);
            glowRing.setScaleY(1.9f - 1.1f * t);
            glowRing.setAlpha(Math.max(0f, (1f - t) * 0.78f));
        } else {
            bgScrim.setAlpha(Math.min(1f, t * 1.25f));
            card.setAlpha(0.76f + 0.24f * t);
            iconImage.setScaleX(1.26f - 0.26f * t);
            iconImage.setScaleY(1.26f - 0.26f * t);
            glowRing.setScaleX(0.65f + 1.45f * t);
            glowRing.setScaleY(0.65f + 1.45f * t);
            glowRing.setAlpha(Math.max(0.25f, 1f - t * 0.62f));
        }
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
        applyStaticStyle(accent, style);

        float sx = Math.max(0.10f, lastRect.width() / w);
        float sy = Math.max(0.10f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;

        card.setCameraDistance(Math.max(1800f, w * 2.5f));
        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);

        // Apply exact frame-0 state BEFORE showing view (zero 1-frame flash!)
        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, false);
        enableGpuLayers(true);
        setVisibility(VISIBLE);
        setAlpha(1f);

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

        // Smooth launch handoff failsafe
        failsafeLaunch = fireLaunch;
        mainHandler.postDelayed(failsafeLaunch, Math.min(dur, 480L));

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        va.setInterpolator(SILKY_OPEN);
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            applyFrameTransform(t, w, h, sx, sy, dx, dy, style, false);
            if (t >= 0.55f) fireLaunch.run();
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
        applyStaticStyle(accent, style);

        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        float sx = Math.max(0.10f, lastRect.width() / w);
        float sy = Math.max(0.10f, lastRect.height() / h);
        float dx = lastRect.exactCenterX() - w * 0.5f;
        float dy = lastRect.exactCenterY() - h * 0.5f;

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        card.setCameraDistance(Math.max(1800f, w * 2.5f));

        // Apply exact frame-0 full-screen state synchronously so there is NO 1-frame snap!
        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, true);
        enableGpuLayers(true);
        setVisibility(VISIBLE);
        setAlpha(1f);

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        va.setInterpolator(SILKY_CLOSE);
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            applyFrameTransform(t, w, h, sx, sy, dx, dy, style, true);
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                enableGpuLayers(false);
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
