package com.nextlauncher3d.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Scroller;

/**
 * True, unmistakable 3D multi-page Workspace Pager with proper perspective camera distance
 * (fixes the v3.0 orthographic-flat bug where cameraDistance was multiplied by density * 5.2f!).
 * Supports 7 smooth 3D transitions:
 * 0: Parallax Card, 1: 3D Cube, 2: 3D Carousel, 3: 3D Cylinder, 4: Depth Flip, 5: Sphere Arc, 6: Classic Flat
 */
public class WorkspacePagerView extends ViewGroup {
    public static final int TRANSITION_PARALLAX_CARD = 0;
    public static final int TRANSITION_CUBE = 1;
    public static final int TRANSITION_CAROUSEL = 2;
    public static final int TRANSITION_CYLINDER = 3;
    public static final int TRANSITION_DEPTH_FLIP = 4;
    public static final int TRANSITION_SPHERE_ARC = 5;
    public static final int TRANSITION_FLAT = 6;

    public static final String[] TRANSITION_NAMES = {
            "Parallax Card",
            "3D Cube",
            "3D Carousel",
            "3D Cylinder",
            "Depth Flip",
            "Sphere Arc",
            "Classic Flat"
    };

    public interface OnPageScrollListener {
        void onPageScrolled(float pageOffset);
        void onPageSettled(int pageIndex);
    }

    private final Scroller scroller;
    private final int touchSlop;
    private final int minFlingVelocity;
    private VelocityTracker velocityTracker;

    private float lastMotionX;
    private float downX;
    private float downY;
    private boolean isDragging = false;
    private boolean dragLocked = false;
    private int currentPage = 0;
    private int transitionMode = TRANSITION_CUBE;
    private OnPageScrollListener scrollListener;

    public WorkspacePagerView(Context context) {
        super(context);
        this.scroller = new Scroller(context, new DecelerateInterpolator(2.0f));
        ViewConfiguration vc = ViewConfiguration.get(context);
        this.touchSlop = vc.getScaledTouchSlop();
        this.minFlingVelocity = vc.getScaledMinimumFlingVelocity();
        setClipChildren(false);
        setClipToPadding(false);
        setStaticTransformationsEnabled(false);
    }

    public void setOnPageScrollListener(OnPageScrollListener listener) { this.scrollListener = listener; }
    public void setTransitionMode(int mode) {
        this.transitionMode = Math.max(0, Math.min(TRANSITION_NAMES.length - 1, mode));
        applyTransforms();
        invalidate();
    }
    public int getTransitionMode() { return transitionMode; }
    public void setDragLocked(boolean locked) { this.dragLocked = locked; }
    public int getCurrentPage() { return currentPage; }

    public void snapToPage(int page) {
        int count = getChildCount();
        if (count == 0) return;
        int prev = currentPage;
        page = Math.max(0, Math.min(count - 1, page));
        currentPage = page;
        int dx = page * getWidth() - getScrollX();
        // Slightly richer duration (420–620ms) so the 3D rotation is visibly smooth & dramatic!
        int duration = Math.min(620, Math.max(400, (int) (Math.abs(dx) * 0.52f)));
        scroller.startScroll(getScrollX(), 0, dx, 0, duration);
        if (scrollListener != null && prev != currentPage) scrollListener.onPageSettled(currentPage);
        postInvalidateOnAnimation();
    }

    public void jumpToPage(int page) {
        int count = getChildCount();
        if (count == 0) return;
        currentPage = Math.max(0, Math.min(count - 1, page));
        scrollTo(currentPage * getWidth(), 0);
        applyTransforms();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int cw = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(cw, ch);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).layout(i * w, 0, (i + 1) * w, h);
        }
        scrollTo(currentPage * w, 0);
        applyTransforms();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (dragLocked || getChildCount() <= 1) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastMotionX = ev.getX();
                downY = ev.getY();
                isDragging = false;
                if (!scroller.isFinished()) {
                    scroller.abortAnimation();
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (dx > touchSlop * 1.25f && dx > dy * 1.35f) {
                    isDragging = true;
                    lastMotionX = ev.getX();
                    setPageHardwareLayers(true);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (dragLocked || getChildCount() == 0) return false;
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!scroller.isFinished()) scroller.abortAnimation();
                lastMotionX = ev.getX();
                setPageHardwareLayers(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float x = ev.getX();
                int deltaX = (int) (lastMotionX - x);
                lastMotionX = x;
                int maxScroll = Math.max(0, (getChildCount() - 1) * getWidth());
                int newScroll = getScrollX() + deltaX;
                if (newScroll < 0) newScroll = getScrollX() + deltaX / 3;
                if (newScroll > maxScroll) newScroll = getScrollX() + deltaX / 3;
                scrollTo(newScroll, 0);
                applyTransforms();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocityTracker.computeCurrentVelocity(1000);
                float vx = velocityTracker.getXVelocity();
                int w = Math.max(1, getWidth());
                int target = Math.round((float) getScrollX() / w);
                if (vx < -minFlingVelocity) target = Math.min(getChildCount() - 1, currentPage + 1);
                else if (vx > minFlingVelocity) target = Math.max(0, currentPage - 1);
                snapToPage(target);
                velocityTracker.recycle();
                velocityTracker = null;
                isDragging = false;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), scroller.getCurrY());
            applyTransforms();
            postInvalidateOnAnimation();
        } else if (!isDragging) {
            setPageHardwareLayers(false);
            applyTransforms();
        }
    }

    private boolean hwLayersActive = false;
    private Runnable onScrollStart;
    private Runnable onScrollEnd;

    public void setScrollStateCallbacks(Runnable onStart, Runnable onEnd) {
        this.onScrollStart = onStart;
        this.onScrollEnd = onEnd;
    }

    private void setPageHardwareLayers(boolean enabled) {
        if (hwLayersActive == enabled) return;
        hwLayersActive = enabled;
        if (enabled && onScrollStart != null) onScrollStart.run();
        if (!enabled && onScrollEnd != null) onScrollEnd.run();
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            // Skip offscreen pages AND heavy DiscoverPageView (WebView hates LAYER_TYPE_HARDWARE!)
            boolean shouldHw = enabled && !(c instanceof DiscoverPageView) && Math.abs(i - currentPage) <= 1;
            int target = shouldHw ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
            if (c.getLayerType() != target) c.setLayerType(target, null);
        }
    }

    /** Static helper so SettingsActivity can preview ANY transition on live mini-cards! */
    public static void applyTransitionToView(View child, float offset, int w, int h, int mode) {
        if (w <= 0 || h <= 0) return;
        float absOff = Math.abs(offset);
        // True dramatic 3D camera distance in px (NOT multiplied by density * 5.2f!)
        child.setCameraDistance(Math.max(1800f, w * 2.6f));

        child.setTranslationX(0f);
        child.setTranslationY(0f);
        child.setRotation(0f);
        child.setRotationX(0f);
        child.setRotationY(0f);
        child.setScaleX(1f);
        child.setScaleY(1f);
        child.setAlpha(1f);

        switch (mode) {
            case TRANSITION_PARALLAX_CARD:
                child.setPivotX(w * 0.5f);
                child.setPivotY(h * 0.5f);
                float pcScale = Math.max(0.80f, 1f - absOff * 0.19f);
                child.setScaleX(pcScale);
                child.setScaleY(pcScale);
                child.setTranslationX(-offset * w * 0.12f);
                child.setTranslationY(absOff * h * 0.04f);
                child.setAlpha(Math.max(0.32f, 1f - absOff * 0.55f));
                break;

            case TRANSITION_CUBE:
                child.setPivotX(offset >= 0 ? 0f : w);
                child.setPivotY(h * 0.5f);
                child.setRotationY(offset * 76f);
                float cubeScale = Math.max(0.82f, 1f - absOff * 0.16f);
                child.setScaleY(cubeScale);
                child.setAlpha(Math.max(0.18f, 1f - absOff * 0.65f));
                break;

            case TRANSITION_CAROUSEL:
                child.setPivotX(w * 0.5f);
                child.setPivotY(h * 0.5f);
                child.setRotationY(-offset * 52f);
                float cScale = Math.max(0.68f, 1f - absOff * 0.30f);
                child.setScaleX(cScale);
                child.setScaleY(cScale);
                child.setTranslationY(absOff * h * 0.06f);
                child.setAlpha(Math.max(0.22f, 1f - absOff * 0.55f));
                break;

            case TRANSITION_CYLINDER:
                child.setPivotX(w * 0.5f);
                child.setPivotY(h * 0.5f);
                child.setRotationY(offset * 74f);
                child.setTranslationX(-offset * w * 0.24f);
                float cylScale = Math.max(0.74f, 1f - absOff * 0.24f);
                child.setScaleX(cylScale);
                child.setScaleY(cylScale);
                child.setAlpha(Math.max(0.18f, 1f - absOff * 0.65f));
                break;

            case TRANSITION_DEPTH_FLIP:
                child.setPivotX(w * 0.5f);
                child.setPivotY(h * 0.5f);
                child.setRotationX(absOff * 28f);
                child.setRotationY(offset * 82f);
                float dScale = Math.max(0.60f, 1f - absOff * 0.38f);
                child.setScaleX(dScale);
                child.setScaleY(dScale);
                child.setAlpha(Math.max(0.08f, 1f - absOff * 0.80f));
                break;

            case TRANSITION_SPHERE_ARC:
                child.setPivotX(w * 0.5f);
                child.setPivotY(h * 1.15f);
                child.setRotation(offset * 22f);
                child.setRotationY(offset * 46f);
                child.setTranslationY(absOff * h * 0.14f);
                float sScale = Math.max(0.76f, 1f - absOff * 0.22f);
                child.setScaleX(sScale);
                child.setScaleY(sScale);
                child.setAlpha(Math.max(0.20f, 1f - absOff * 0.60f));
                break;

            case TRANSITION_FLAT:
            default:
                child.setAlpha(Math.max(0.55f, 1f - absOff * 0.30f));
                break;
        }
    }

    private void applyTransforms() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float scrollPos = (float) getScrollX() / w;
        if (scrollListener != null) scrollListener.onPageScrolled(scrollPos);
        for (int i = 0; i < getChildCount(); i++) {
            applyTransitionToView(getChildAt(i), i - scrollPos, w, h, transitionMode);
        }
    }
}
