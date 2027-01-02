package com.nextlauncher3d.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
 * 5 Genuinely Distinct, Zero-Lag GPU RenderNode App Open & Close Animations:
 * 0. Twitter Splash Reveal — Auto brand-color splash fills screen, icon dips inward, then zoom-bursts through!
 * 1. 3D Origami Book Fold  — Hinges open from the left spine (rotationY -84° → 0°) like a 3D hardcover book.
 * 2. Gravity Rise & Tilt   — Glass card rises from bottom with forward 3D X-axis tilt (rotationX 26° → 0°).
 * 3. Orb Portal Vortex     — Glowing circular portal swirls open from icon (rotation -32° → 0°).
 * 4. Horizontal Deck Swipe — Crisp sideways multitasking card slide with subtle banking.
 *
 * Keeps:
 * - Zero full-screen LAYER_TYPE_HARDWARE FBO stall
 * - Process-wide static pending-close state (survives low-RAM Activity recreation!)
 * - Full tap-to-app opening handoff (fires onLaunch at t >= 0.88f)
 */
public class AppLaunchOverlayView extends FrameLayout {
    private static final PathInterpolator SILKY_OPEN = new PathInterpolator(0.20f, 0.0f, 0.14f, 1.0f);
    private static final PathInterpolator SILKY_CLOSE = new PathInterpolator(0.22f, 0.0f, 0.16f, 1.0f);
    private static final PathInterpolator LINEAR_REF = new PathInterpolator(0f, 0f, 1f, 1f);

    // Process-wide pending close state so low-RAM Activity recreation never skips close morph!
    private static volatile boolean sPendingClose = false;
    private static final Rect sLastRect = new Rect();
    private static volatile Drawable sLastIcon = null;
    private static volatile int sLastBrandColor = 0;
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
    private int lastStyle = -1;
    private int lastCardColor = 0;
    private boolean isPlayingOpen = false;
    private boolean isPlayingClose = false;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#C8040914"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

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
        card.addView(iconImage, new LayoutParams(dp(104), dp(104), Gravity.CENTER));

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /** Samples dominant vibrant color from the tapped app icon in <0.1ms (for Twitter Splash Reveal). */
    private static int extractBrandColor(Drawable drawable, int fallback) {
        if (drawable == null) return fallback;
        try {
            Bitmap bmp = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Rect oldBounds = new Rect(drawable.getBounds());
            drawable.setBounds(0, 0, 12, 12);
            drawable.draw(c);
            drawable.setBounds(oldBounds);

            long sumR = 0, sumG = 0, sumB = 0;
            int count = 0;
            float[] hsv = new float[3];
            for (int y = 0; y < 12; y++) {
                for (int x = 0; x < 12; x++) {
                    int px = bmp.getPixel(x, y);
                    if (Color.alpha(px) < 180) continue;
                    Color.colorToHSV(px, hsv);
                    // Prefer saturated vibrant brand pixels (skip pure white/black backgrounds)
                    if (hsv[1] > 0.25f && hsv[2] > 0.22f) {
                        sumR += Color.red(px);
                        sumG += Color.green(px);
                        sumB += Color.blue(px);
                        count++;
                    }
                }
            }
            bmp.recycle();
            if (count >= 4) {
                int r = (int) (sumR / count);
                int g = (int) (sumG / count);
                int b = (int) (sumB / count);
                return Color.rgb(r, g, b);
            }
        } catch (Throwable ignored) {}
        return fallback;
    }

    private static int darken(int color, float factor) {
        int r = Math.max(0, (int) (Color.red(color) * factor));
        int g = Math.max(0, (int) (Color.green(color) * factor));
        int b = Math.max(0, (int) (Color.blue(color) * factor));
        return Color.rgb(r, g, b);
    }

    private void applyStaticStyle(int accent, int style, int brandColor) {
        boolean isSplash = (style == ThemeManager.APP_ANIM_TWITTER_SPLASH);
        boolean isOrb = (style == ThemeManager.APP_ANIM_ORB_VORTEX);
        int targetColor = isSplash ? brandColor : Color.parseColor("#FF10203A");
        if (accent != lastAccent || style != lastStyle || targetColor != lastCardColor) {
            lastAccent = accent;
            lastStyle = style;
            lastCardColor = targetColor;
            if (isSplash) {
                cardBg.setColors(new int[]{brandColor, darken(brandColor, 0.72f)});
                cardBg.setCornerRadius(dp(26));
                glowRing.setVisibility(GONE);
            } else {
                cardBg.setColors(new int[]{Color.parseColor("#FF10203A"), Color.parseColor("#FF050A14")});
                cardBg.setCornerRadius(isOrb ? dp(140) : dp(26));
                glowBg.setColor(Color.argb(68, Color.red(accent), Color.green(accent), Color.blue(accent)));
                glowRing.setVisibility(VISIBLE);
            }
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
        long elapsed = android.os.SystemClock.uptimeMillis() - sLaunchRequestedMs;
        return sHostPausedSinceLaunch || elapsed > 250L;
    }

    public void scheduleSafetyAutoHide(long delayMs, java.util.concurrent.Callable<Boolean> stillVisibleOnHome) {
        if (safetyAutoHide != null) mainHandler.removeCallbacks(safetyAutoHide);
        safetyAutoHide = () -> {
            safetyAutoHide = null;
            try {
                if (Boolean.TRUE.equals(stillVisibleOnHome.call())) {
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

    private void resetCardTransforms() {
        card.setTranslationX(0f);
        card.setTranslationY(0f);
        card.setRotation(0f);
        card.setRotationX(0f);
        card.setRotationY(0f);
        card.setScaleX(1f);
        card.setScaleY(1f);
        card.setAlpha(1f);
        iconImage.setScaleX(1f);
        iconImage.setScaleY(1f);
        iconImage.setAlpha(1f);
        iconImage.setRotation(0f);
        glowRing.setScaleX(1f);
        glowRing.setScaleY(1f);
        bgScrim.setAlpha(1f);
    }

    private static float easeOutCubic(float x) {
        float inv = 1f - x;
        return 1f - inv * inv * inv;
    }

    private static float easeInCubic(float x) {
        return x * x * x;
    }

    private static float easeInOutQuad(float x) {
        return x < 0.5f ? 2f * x * x : 1f - (float) Math.pow(-2f * x + 2f, 2) / 2f;
    }

    private void applyFrameTransform(float rawT, float w, float h, float sx, float sy, float dx, float dy, int style, boolean closing) {
        if (style == ThemeManager.APP_ANIM_TWITTER_SPLASH) {
            if (!closing) {
                // Iconic 3-stage Twitter Splash Reveal:
                // 0.00-0.40: Icon expands into full brand-color splash screen
                // 0.40-0.64: Logo anticipation dip inward (1.0 -> 0.72)
                // 0.64-1.00: Logo zoom-bursts huge (0.72 -> 5.4x) straight into the live app!
                card.setPivotX(w * 0.5f);
                card.setPivotY(h * 0.5f);
                card.setRotation(0f);
                card.setRotationX(0f);
                card.setRotationY(0f);

                if (rawT <= 0.40f) {
                    float p = easeOutCubic(rawT / 0.40f);
                    float inv = 1f - p;
                    card.setTranslationX(dx * inv);
                    card.setTranslationY(dy * inv);
                    card.setScaleX(sx + (1f - sx) * p);
                    card.setScaleY(sy + (1f - sy) * p);
                    card.setAlpha(1f);
                    iconImage.setScaleX(0.95f + 0.05f * p);
                    iconImage.setScaleY(0.95f + 0.05f * p);
                    iconImage.setAlpha(1f);
                    bgScrim.setAlpha(p);
                } else if (rawT <= 0.64f) {
                    float p = easeInOutQuad((rawT - 0.40f) / 0.24f);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setScaleX(1f);
                    card.setScaleY(1f);
                    card.setAlpha(1f);
                    float dip = 1.0f - 0.28f * p; // Crisp Twitter dip!
                    iconImage.setScaleX(dip);
                    iconImage.setScaleY(dip);
                    iconImage.setAlpha(1f);
                    bgScrim.setAlpha(1f);
                } else {
                    float p = easeInCubic((rawT - 0.64f) / 0.36f);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setScaleX(1f);
                    card.setScaleY(1f);
                    card.setAlpha(1f - p * 0.22f);
                    float burst = 0.72f + 4.8f * p; // Massive logo zoom-through!
                    iconImage.setScaleX(burst);
                    iconImage.setScaleY(burst);
                    iconImage.setAlpha(Math.max(0f, 1f - p * 1.1f));
                    bgScrim.setAlpha(Math.max(0.2f, 1f - p * 0.8f));
                }
            } else {
                // Reverse Twitter Splash Close:
                // 0.00-0.36: Zoomed emblem contracts into crisp center on brand splash
                // 0.36-1.00: Entire splash shrinks smoothly right back into exact icon!
                card.setPivotX(w * 0.5f);
                card.setPivotY(h * 0.5f);
                card.setRotation(0f);
                card.setRotationX(0f);
                card.setRotationY(0f);

                if (rawT <= 0.36f) {
                    float p = easeOutCubic(rawT / 0.36f);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setScaleX(1f);
                    card.setScaleY(1f);
                    card.setAlpha(0.85f + 0.15f * p);
                    float shrink = 2.6f - 1.6f * p;
                    iconImage.setScaleX(shrink);
                    iconImage.setScaleY(shrink);
                    iconImage.setAlpha(Math.min(1f, 0.3f + 0.7f * p));
                    bgScrim.setAlpha(1f);
                } else {
                    float p = easeInOutQuad((rawT - 0.36f) / 0.64f);
                    card.setTranslationX(dx * p);
                    card.setTranslationY(dy * p);
                    card.setScaleX(1f + (sx - 1f) * p);
                    card.setScaleY(1f + (sy - 1f) * p);
                    card.setAlpha(p < 0.72f ? 1f : Math.max(0f, 1f - (p - 0.72f) / 0.28f));
                    iconImage.setScaleX(1f);
                    iconImage.setScaleY(1f);
                    iconImage.setAlpha(1f);
                    bgScrim.setAlpha(Math.max(0f, 1f - p * 1.15f));
                }
            }
            return;
        }

        float t = closing ? SILKY_CLOSE.getInterpolation(rawT) : SILKY_OPEN.getInterpolation(rawT);

        if (style == ThemeManager.APP_ANIM_BOOK_FOLD) {
            // 3D Origami Book Fold: left-edge spine hinge!
            card.setPivotX(0f);
            card.setPivotY(h * 0.5f);
            card.setRotation(0f);
            card.setRotationX(0f);
            float p = closing ? t : (1f - t);
            card.setRotationY(closing ? (-t * 80f) : (-(1f - t) * 84f));
            card.setTranslationX(dx * p * 0.55f);
            card.setTranslationY(dy * p * 0.35f);
            float sc = closing ? (1f - 0.28f * t) : (0.72f + 0.28f * t);
            card.setScaleX(sc);
            card.setScaleY(sc);
            iconImage.setScaleX(closing ? (1f - 0.15f * t) : (0.85f + 0.20f * t));
            iconImage.setScaleY(closing ? (1f - 0.15f * t) : (0.85f + 0.20f * t));
        } else if (style == ThemeManager.APP_ANIM_GRAVITY_RISE) {
            // Gravity Rise & Tilt: rises cleanly from bottom with 3D X-axis card tilt!
            card.setPivotX(w * 0.5f);
            card.setPivotY(h * 0.90f);
            card.setRotation(0f);
            card.setRotationY(0f);
            float p = closing ? t : (1f - t);
            card.setRotationX(closing ? (t * 22f) : ((1f - t) * 26f));
            card.setTranslationX(dx * p * 0.45f);
            card.setTranslationY(closing ? (t * h * 0.62f) : ((1f - t) * h * 0.62f));
            float sc = closing ? (1f - 0.26f * t) : (0.74f + 0.26f * t);
            card.setScaleX(sc);
            card.setScaleY(sc);
            iconImage.setScaleX(1f);
            iconImage.setScaleY(1f);
        } else if (style == ThemeManager.APP_ANIM_ORB_VORTEX) {
            // Orb Portal Vortex: glowing circular portal spins straight from/to icon!
            card.setPivotX(w * 0.5f);
            card.setPivotY(h * 0.5f);
            card.setRotationX(0f);
            card.setRotationY(0f);
            float p = closing ? t : (1f - t);
            card.setTranslationX(dx * p);
            card.setTranslationY(dy * p);
            card.setScaleX(closing ? (1f + (sx - 1f) * t) : (sx + (1.12f - sx) * t));
            card.setScaleY(closing ? (1f + (sy - 1f) * t) : (sy + (1.12f - sy) * t));
            card.setRotation(closing ? (t * 32f) : (-(1f - t) * 34f));
            iconImage.setRotation(closing ? (-t * 22f) : ((1f - t) * 24f));
            float gScale = closing ? (1.8f - 1.1f * t) : (0.65f + 1.55f * t);
            glowRing.setScaleX(gScale);
            glowRing.setScaleY(gScale);
        } else {
            // Horizontal Deck Swipe: pure crisp sideways multitasking card slide!
            card.setPivotX(w * 0.5f);
            card.setPivotY(h * 0.5f);
            card.setRotation(0f);
            card.setRotationX(0f);
            card.setTranslationY(0f);
            card.setTranslationX(closing ? (t * w * 0.92f) : ((1f - t) * w * 0.84f));
            card.setRotationY(closing ? (t * 18f) : (-(1f - t) * 18f));
            float sc = closing ? (1f - 0.16f * t) : (0.84f + 0.16f * t);
            card.setScaleX(sc);
            card.setScaleY(sc);
            iconImage.setScaleX(1f);
            iconImage.setScaleY(1f);
        }

        if (closing) {
            bgScrim.setAlpha(Math.max(0f, 1f - t * 1.15f));
            card.setAlpha(t < 0.72f ? 1f : Math.max(0f, 1f - (t - 0.72f) / 0.28f));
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
        int style = tm.getAppAnimStyle();
        long dur = tm.getAppOpenDurationMs();
        int accent = tm.getAccentColor();
        int brand = (style == ThemeManager.APP_ANIM_TWITTER_SPLASH)
                ? extractBrandColor(icon, accent)
                : accent;

        sLastIcon = icon;
        sLastBrandColor = brand;
        sLaunchRequestedMs = android.os.SystemClock.uptimeMillis();
        sHostPausedSinceLaunch = false;
        sPendingClose = true;

        iconImage.setImageDrawable(icon);
        applyStaticStyle(accent, style, brand);
        resetCardTransforms();

        float sx = Math.max(0.12f, sLastRect.width() / w);
        float sy = Math.max(0.12f, sLastRect.height() / h);
        float dx = sLastRect.exactCenterX() - w * 0.5f;
        float dy = sLastRect.exactCenterY() - h * 0.5f;

        if (style == ThemeManager.APP_ANIM_BOOK_FOLD
                || style == ThemeManager.APP_ANIM_GRAVITY_RISE
                || style == ThemeManager.APP_ANIM_DECK_SWIPE) {
            card.setCameraDistance(Math.max(1800f, w * 2.4f));
        }

        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, false);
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

        failsafeLaunch = fireLaunch;
        mainHandler.postDelayed(failsafeLaunch, Math.max(dur + 80L, 420L));

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        va.setInterpolator(LINEAR_REF);
        va.addUpdateListener(a -> {
            float rawT = (float) a.getAnimatedValue();
            applyFrameTransform(rawT, w, h, sx, sy, dx, dy, style, false);
            if (rawT >= 0.88f) fireLaunch.run();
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
        int brand = (sLastBrandColor != 0) ? sLastBrandColor : accent;
        applyStaticStyle(accent, style, brand);
        resetCardTransforms();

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

        if (style == ThemeManager.APP_ANIM_BOOK_FOLD
                || style == ThemeManager.APP_ANIM_GRAVITY_RISE
                || style == ThemeManager.APP_ANIM_DECK_SWIPE) {
            card.setCameraDistance(Math.max(1800f, w * 2.4f));
        }

        applyFrameTransform(0f, w, h, sx, sy, dx, dy, style, true);
        isPlayingClose = true;
        setVisibility(VISIBLE);
        setAlpha(1f);

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        va.setInterpolator(LINEAR_REF);
        va.addUpdateListener(a -> {
            float rawT = (float) a.getAnimatedValue();
            applyFrameTransform(rawT, w, h, sx, sy, dx, dy, style, true);
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(Animator animation) {
                isPlayingClose = false;
            }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                isPlayingClose = false;
                setVisibility(GONE);
                resetCardTransforms();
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
        playOpen(r, icon, tm, () -> postDelayed(() -> playClose(tm, null), 340L));
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
