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
 * Ultra-lightweight, zero-stall GPU RenderNode App Opening & Closing Morph Overlay:
 * - NO full-screen LAYER_TYPE_HARDWARE allocation (eliminates 15-35ms frame-0 GPU FBO stall!)
 * - Static pending-close state survives Activity recreation on low-RAM devices
 * - Cancelable open failsafe + pause guard guarantee closing animation plays reliably
 * - Single-pass alpha blending (no 3x overlapping translucent full-screen views!)
 */
public class AppLaunchOverlayView extends FrameLayout {
    private static final PathInterpolator SILKY_OPEN = new PathInterpolator(0.20f, 0.0f, 0.14f, 1.0f);
    private static final PathInterpolator SILKY_CLOSE = new PathInterpolator(0.22f, 0.0f, 0.16f, 1.0f);

    // Process-wide pending close state so low-RAM Activity recreation never skips close morph!
    private static volatile boolean sPendingClose = false;
    private static final Rect sLastRect = new Rect();
    private static volatile Drawable sLastIcon = null;
    private static volatile long sLaunchRequestedMs = 0L;
    private static volatile boolean sHostPausedSinceLaunch = false;

    private final View bgScrim;
    private final FrameLayout card;
    private final GradientDrawable cardBg;
    private final ImageView iconImage;
    private final View glowRing;
    private final GradientDrawable glowBg;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ValueAnimator animator;
    private Runnable failsafeLaunch;
    private Runnable safetyAutoHide;
    private int lastAccent = 0;
    private int lastRadiusPx = -1;
    private boolean isPlayingOpen = false;
    private boolean isPlayingClose = false;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#C8040914"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Solid dark rounded card WITHOUT heavy stroke re-rasterization while scaling!
        cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#FF10203A"), Color.parseColor("#FF050A14")});
        cardBg.setCornerRadius(dp(26));

        card = new FrameLayout(context);
        card.setBackground(cardBg);

        glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowRing = new View(context);
        glowRing.setBackground(glowBg);
        card.addView(glowRing, new LayoutParams(dp(168), dp(168), Gravity.CENTER));

        iconImage = new ImageView(context);
        iconImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(iconImage, new LayoutParams(dp(98), dp(98), Gravity.CENTER));

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void applyStaticStyle(int accent, int style) {
        int rad = (style == ThemeManager.APP_ANIM_ORB_MORPH) ? dp(56) : dp(26);
        if (accent != lastAccent || rad != lastRadiusPx) {
            lastAccent = accent;
            lastRadiusPx = rad;
            glowBg.setColor(Color.argb(54, Color.red(accent), Color.green(accent), Color.blue(accent)));
            cardBg.setCornerRadius(rad);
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
        isPlayingOpen = false;
        isPlayingClose = false;
    }

    public boolean hasPendingClose() {
        return sPendingClose;
    }

    public boolean isAnimating() {
        return isPlayingOpen || isPlayingClose;
    }

    public void onHostPaused() {
        // App successfully took foreground — cancel visual safety hide so sPendingClose stays intact!
        if (safetyAutoHide != null) {
            mainHandler.removeCallbacks(safetyAutoHide);
            safetyAutoHide = null;
        }
        if (failsafeLaunch != null) {
            mainHandler.removeCallbacks(failsafeLaunch);
            failsafeLaunch = null;
        }
        if (sPendingClose) {
            sHostPausedSinceLaunch = true;
        }
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        isPlayingOpen = false;
        isPlayingClose = false;
        setVisibility(GONE);
    }

    public boolean shouldPlayCloseOnResume() {
        if (!sPendingClose) return false;
        // Play close whenever the host actually paused for the launched app, OR enough time elapsed
        long elapsed = android.os.SystemClock.uptimeMillis() - sLaunchRequestedMs;
        return sHostPausedSinceLaunch || elapsed > 250L;
    }

    public void scheduleSafetyAutoHide(long delayMs, java.util.concurrent.Callable<Boolean> stillVisibleOnHome) {
        if (safetyAutoHide != null) mainHandler.removeCallbacks(safetyAutoHide);
        safetyAutoHide = () -> {
            safetyAutoHide = null;
            try {
                if (Boolean.TRUE.equals(stillVisibleOnHome.call())) {
                    // Only hide the overlay visually — NEVER wipe sPendingClose if app launched!
                    if (sHostPausedSinceLaunch) {
                        setVisibility(GONE);
                    } else {
                        forceHide();
                    }
                }
            } catch (Exception ignored) {
                if (!sHostPausedSinceLaunch) forceHide();
                else setVisibility(GONE);
            }
        };
        mainHandler.postDelayed(safetyAutoHide, delayMs);
    }

    public void forceHide() {
        cancelAnim();
        sPendingClose = false;
        sHostPausedSinceLaunch = false;
        setVisibility(GONE);
    }

    private void applyFrameTransform(float t, float w, float h, float sx, float sy, float dx, float dy, int style, boolean closing) {
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
            float tx = closing ? (t * w * 0.94f) : ((1f - t) * w * 0.65f);
            float ry = closing ? (t * 16f) : ((1f - t) * -14f);
            float sc = closing ? (1f - 0.22f * t) : (0.82f + 0.18f * t);
            card.setTranslationX(tx);
            card.setTranslationY(0f);
            card.setRotationY(ry);
            card.setScaleX(sc);
            card.setScaleY(sc);
        } else if (style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            float p = closing ? t : (1f - t);
            card.setTranslationX(dx * p);
            card.setTranslationY(dy * p);
            card.setRotationY(closing ? (t * 72f) : (-(1f - t) * 72f));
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

        // Lightweight single-layer alpha fade (avoids nested 3x full-screen overdraw!)
        if (closing) {
            float scrimAlpha = Math.max(0f, 1f - t * 1.15f);
            bgScrim.setAlpha(scrimAlpha);
            float cardAlpha = (t < 0.72f) ? 1f : Math.max(0f, 1f - (t - 0.72f) / 0.28f);
            card.setAlpha(cardAlpha);
        } else {
            bgScrim.setAlpha(Math.min(1f, t * 1.3f));
            card.setAlpha(1f);
        }
    }

    public void playOpen(Rect sourceRect, Drawable icon, ThemeManager tm, Runnable onLaunch) {
        cancelAnim();
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;

        if (sourceRect != null && !sourceRect.isEmpty()) {
            sLastRect.set(sourceRect);
        } else {
            int cx = (int) (w / 2f);
            int cy = (int) (h / 2f);
            sLastRect.set(cx - dp(32), cy - dp(32), cx + dp(32), cy + dp(32));
        }
        sLastIcon = icon;
        sLaunchRequestedMs = android.os.SystemClock.uptimeMillis();
        sHostPausedSinceLaunch = false;
        sPendingClose = true; // Set immediately so fast exits / back presses NEVER skip close morph!

        int style = tm.getAppAnimStyle();
        long dur = tm.getAppOpenDurationMs();
        int accent = tm.getAccentColor();

        iconImage.setImageDrawable(icon);
        applyStaticStyle(accent, style);

        float sx = Math.max(0.12f, sLastRect.width() / w);
        float sy = Math.max(0.12f, sLastRect.height() / h);
        float dx = sLastRect.exactCenterX() - w * 0.5f;
        float dy = sLastRect.exactCenterY() - h * 0.5f;

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE || style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            card.setCameraDistance(Math.max(1800f, w * 2.4f));
        }

        // Synchronous frame-0 state before showing view (zero flash!)
        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, false);
        glowRing.setScaleX(0.85f);
        glowRing.setScaleY(0.85f);
        iconImage.setScaleX(0.92f);
        iconImage.setScaleY(0.92f);
        isPlayingOpen = true;
        setVisibility(VISIBLE);
        setAlpha(1f);

        final boolean[] launched = {false};
        final Runnable fireLaunch = () -> {
            if (!launched[0]) {
                launched[0] = true;
                if (failsafeLaunch != null) {
                    mainHandler.removeCallbacks(failsafeLaunch);
                    failsafeLaunch = null;
                }
                if (onLaunch != null) onLaunch.run();
            }
        };

        // Failsafe only fires after full open duration so the 3D morph ALWAYS completes cleanly
        failsafeLaunch = fireLaunch;
        mainHandler.postDelayed(failsafeLaunch, Math.max(dur + 80L, 420L));

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        va.setInterpolator(SILKY_OPEN);
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            applyFrameTransform(t, w, h, sx, sy, dx, dy, style, false);
            float iScale = 0.92f + 0.24f * t;
            iconImage.setScaleX(iScale);
            iconImage.setScaleY(iScale);
            float gScale = 0.85f + 0.70f * t;
            glowRing.setScaleX(gScale);
            glowRing.setScaleY(gScale);
            if (t >= 0.88f) fireLaunch.run();
        });
        va.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override public void onAnimationCancel(Animator animation) {
                cancelled = true;
                isPlayingOpen = false;
            }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                isPlayingOpen = false;
                if (!cancelled) fireLaunch.run();
            }
        });
        animator = va;
        va.start();
    }

    public void playClose(ThemeManager tm, Runnable onDone) {
        sPendingClose = false;
        sHostPausedSinceLaunch = false;
        cancelAnim();

        int style = tm.getAppAnimStyle();
        long dur = tm.getAppCloseDurationMs();
        int accent = tm.getAccentColor();
        applyStaticStyle(accent, style);

        if (sLastIcon != null) {
            iconImage.setImageDrawable(sLastIcon);
        }

        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        if (sLastRect.isEmpty()) {
            int cx = (int) (w / 2f);
            int cy = (int) (h / 2f);
            sLastRect.set(cx - dp(32), cy - dp(32), cx + dp(32), cy + dp(32));
        }

        float sx = Math.max(0.12f, sLastRect.width() / w);
        float sy = Math.max(0.12f, sLastRect.height() / h);
        float dx = sLastRect.exactCenterX() - w * 0.5f;
        float dy = sLastRect.exactCenterY() - h * 0.5f;

        card.setPivotX(w * 0.5f);
        card.setPivotY(h * 0.5f);
        if (style == ThemeManager.APP_ANIM_CARD_SLIDE || style == ThemeManager.APP_ANIM_CUBE_FLIP) {
            card.setCameraDistance(Math.max(1800f, w * 2.4f));
        }

        // Exact frame-0 full-screen state synchronously before showing!
        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, true);
        glowRing.setScaleX(1f);
        glowRing.setScaleY(1f);
        iconImage.setScaleX(1f);
        iconImage.setScaleY(1f);
        isPlayingClose = true;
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
            @Override public void onAnimationCancel(Animator animation) {
                isPlayingClose = false;
            }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                isPlayingClose = false;
                setVisibility(GONE);
                card.setTranslationX(0f);
                card.setTranslationY(0f);
                card.setRotationY(0f);
                card.setScaleX(1f);
                card.setScaleY(1f);
                card.setAlpha(1f);
                bgScrim.setAlpha(1f);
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
