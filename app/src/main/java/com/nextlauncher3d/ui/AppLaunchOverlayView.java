package com.nextlauncher3d.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.nextlauncher3d.theme.ThemeManager;

/**
 * Lush, butter-smooth RenderThread App Opening & Closing Morph Overlay:
 * - Expands straight out of the exact tapped icon's (x, y, w, h) rect
 * - Morphs corner radius smoothly from icon radius -> full screen 0px
 * - Full configurable duration (default Lush 1.0s!) with glowing accent aura
 * - Reverses smoothly all the way back into that exact icon when returning/closing!
 */
public class AppLaunchOverlayView extends FrameLayout {
    private final View bgScrim;
    private final FrameLayout card;
    private final GradientDrawable cardBg;
    private final ImageView iconImage;
    private final View glowRing;
    private final GradientDrawable glowBg;
    private final Rect lastRect = new Rect();

    private boolean hasPendingClose = false;
    private ValueAnimator animator;

    public AppLaunchOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);

        bgScrim = new View(context);
        bgScrim.setBackgroundColor(Color.parseColor("#E6040914"));
        addView(bgScrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#FF0F1E36"), Color.parseColor("#FF060B16")});

        card = new FrameLayout(context);
        card.setBackground(cardBg);

        glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowRing = new View(context);
        glowRing.setBackground(glowBg);
        card.addView(glowRing, new LayoutParams(dp(180), dp(180), Gravity.CENTER));

        iconImage = new ImageView(context);
        iconImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(iconImage, new LayoutParams(dp(104), dp(104), Gravity.CENTER));

        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void cancelAnim() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    public boolean hasPendingClose() {
        return hasPendingClose;
    }

    public void playOpen(Rect sourceRect, Drawable icon, ThemeManager tm, Runnable onLaunch) {
        cancelAnim();
        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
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
        glowBg.setColor(Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)));
        cardBg.setStroke(dp(2), Color.argb(185, Color.red(accent), Color.green(accent), Color.blue(accent)));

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

        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(dur);
        if (style == ThemeManager.APP_ANIM_SPRING_ZOOM) {
            va.setInterpolator(new OvershootInterpolator(0.75f));
        } else {
            va.setInterpolator(new DecelerateInterpolator(2.1f));
        }

        final boolean[] launched = {false};
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float ct = Math.max(0f, Math.min(1f, t));
            bgScrim.setAlpha(Math.min(1f, ct * 1.15f));

            float r = startRadius * (1f - ct);
            cardBg.setCornerRadius(Math.max(0f, r));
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

            card.setAlpha(0.65f + 0.35f * ct);
            iconImage.setScaleX(1.35f - 0.35f * ct);
            iconImage.setScaleY(1.35f - 0.35f * ct);
            glowRing.setScaleX(0.6f + 1.8f * ct);
            glowRing.setScaleY(0.6f + 1.8f * ct);
            glowRing.setAlpha(1f - ct * 0.7f);

            // Fire the real app launch right as the morph reaches ~78% full-screen so there's zero black pause!
            if (!launched[0] && ct >= 0.78f && onLaunch != null) {
                launched[0] = true;
                hasPendingClose = true;
                onLaunch.run();
            }
        });

        va.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override public void onAnimationCancel(Animator animation) { cancelled = true; }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                if (!cancelled && !launched[0] && onLaunch != null) {
                    launched[0] = true;
                    hasPendingClose = true;
                    onLaunch.run();
                }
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

        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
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
        va.setInterpolator(new DecelerateInterpolator(2.0f));
        va.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            bgScrim.setAlpha((1f - t) * 0.92f);
            cardBg.setCornerRadius(endRadius * t);
            cardBg.setStroke(Math.max(0, (int) (dp(2) * (1f - t * 0.5f))),
                    Color.argb((int) (185 * (1f - t * 0.7f)), Color.red(accent), Color.green(accent), Color.blue(accent)));

            if (style == ThemeManager.APP_ANIM_CARD_SLIDE) {
                card.setTranslationX(t * w * 0.92f);
                card.setTranslationY(0f);
                card.setRotationY(t * 22f);
                float sc = 1f - 0.24f * t;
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

            card.setAlpha(1f - t * 0.95f);
            glowRing.setScaleX(2.0f - 1.3f * t);
            glowRing.setScaleY(2.0f - 1.3f * t);
            glowRing.setAlpha((1f - t) * 0.7f);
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
                if (onDone != null) onDone.run();
            }
        });
        animator = va;
        va.start();
    }

    /** Full open -> hold -> close live preview used inside SettingsActivity! */
    public void playPreview(Drawable icon, ThemeManager tm) {
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        Rect r = new Rect(cx - dp(36), cy - dp(36), cx + dp(36), cy + dp(36));
        playOpen(r, icon, tm, () -> postDelayed(() -> playClose(tm, null), 350L));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
