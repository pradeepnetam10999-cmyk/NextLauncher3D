package com.nextlauncher3d.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Scroller;

import com.nextlauncher3d.animations.DampingInterpolator;

/**
 * Multi-page 3D launcher workspace supporting 6 real 3D transitions:
 * 0: 3D Cube, 1: 3D Carousel, 2: 3D Cylinder, 3: Card Stack, 4: Depth Flip, 5: Classic Flat.
 */
public class WorkspacePagerView extends ViewGroup {
    public static final int TRANSITION_CUBE = 0;
    public static final int TRANSITION_CAROUSEL = 1;
    public static final int TRANSITION_CYLINDER = 2;
    public static final int TRANSITION_STACK = 3;
    public static final int TRANSITION_DEPTH_FLIP = 4;
    public static final int TRANSITION_FLAT = 5;

    public static final String[] TRANSITION_NAMES = {
            "3D Cube", "3D Carousel", "3D Cylinder", "Card Stack", "Depth Flip", "Classic Flat"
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
    private boolean dragLocked = false;

    private int currentPage = 0;
    private int transitionMode = TRANSITION_CUBE;
    private OnPageScrollListener scrollListener;

    public WorkspacePagerView(Context context) {
        super(context);
        this.scroller = new Scroller(context, new DampingInterpolator(1, 0.95f));
        ViewConfiguration vc = ViewConfiguration.get(context);
        this.touchSlop = vc.getScaledTouchSlop();
        this.minFlingVelocity = vc.getScaledMinimumFlingVelocity() * 2;
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void setOnPageScrollListener(OnPageScrollListener listener) {
        this.scrollListener = listener;
    }

    public void setTransitionMode(int mode) {
        this.transitionMode = mode;
        apply3DTransforms();
    }

    public int getTransitionMode() {
        return transitionMode;
    }

    public void setDragLocked(boolean locked) {
        this.dragLocked = locked;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void snapToPage(int page) {
        int count = getChildCount();
        if (count == 0) return;
        int prev = currentPage;
        page = Math.max(0, Math.min(count - 1, page));
        currentPage = page;
        int targetX = page * getWidth();
        int dx = targetX - getScrollX();
        scroller.startScroll(getScrollX(), 0, dx, 0, Math.min(500, Math.max(220, Math.abs(dx))));
        if (scrollListener != null && prev != currentPage) {
            scrollListener.onPageSettled(currentPage);
        }
        invalidate();
    }

    public void jumpToPage(int page) {
        int count = getChildCount();
        if (count == 0) return;
        currentPage = Math.max(0, Math.min(count - 1, page));
        scrollTo(currentPage * getWidth(), 0);
        apply3DTransforms();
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
        apply3DTransforms();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (dragLocked || getChildCount() <= 1) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastMotionX = ev.getX();
                downY = ev.getY();
                if (!scroller.isFinished()) scroller.abortAnimation();
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (dx > touchSlop && dx > dy * 1.25f) {
                    lastMotionX = ev.getX();
                    return true;
                }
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
                apply3DTransforms();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocityTracker.computeCurrentVelocity(1000);
                float vx = velocityTracker.getXVelocity();
                int width = Math.max(1, getWidth());
                int target = Math.round((float) getScrollX() / width);
                if (vx < -minFlingVelocity) target = Math.min(getChildCount() - 1, currentPage + 1);
                else if (vx > minFlingVelocity) target = Math.max(0, currentPage - 1);
                snapToPage(target);
                velocityTracker.recycle();
                velocityTracker = null;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), scroller.getCurrY());
            apply3DTransforms();
            postInvalidateOnAnimation();
        }
    }

    private void apply3DTransforms() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float scrollPos = (float) getScrollX() / w;
        if (scrollListener != null) scrollListener.onPageScrolled(scrollPos);

        float camDist = w * getResources().getDisplayMetrics().density * 5.2f;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float offset = i - scrollPos;
            float absOff = Math.abs(offset);
            child.setCameraDistance(camDist);

            child.setTranslationX(0f);
            child.setTranslationY(0f);
            child.setRotationX(0f);
            child.setRotationY(0f);
            child.setScaleX(1f);
            child.setScaleY(1f);
            child.setAlpha(1f);

            switch (transitionMode) {
                case TRANSITION_CUBE:
                    child.setPivotX(offset >= 0 ? 0f : w);
                    child.setPivotY(h * 0.5f);
                    child.setRotationY(offset * 48f);
                    child.setAlpha(Math.max(0.15f, 1f - absOff * 0.55f));
                    break;

                case TRANSITION_CAROUSEL:
                    child.setPivotX(w * 0.5f);
                    child.setPivotY(h * 0.5f);
                    child.setRotationY(-offset * 34f);
                    float cScale = Math.max(0.76f, 1f - absOff * 0.22f);
                    child.setScaleX(cScale);
                    child.setScaleY(cScale);
                    child.setTranslationY(absOff * h * 0.04f);
                    child.setAlpha(Math.max(0.25f, 1f - absOff * 0.5f));
                    break;

                case TRANSITION_CYLINDER:
                    child.setPivotX(w * 0.5f);
                    child.setPivotY(h * 0.5f);
                    child.setRotationY(offset * 58f);
                    child.setTranslationX(-offset * w * 0.16f);
                    float cylScale = Math.max(0.82f, 1f - absOff * 0.16f);
                    child.setScaleX(cylScale);
                    child.setScaleY(cylScale);
                    child.setAlpha(Math.max(0.2f, 1f - absOff * 0.6f));
                    break;

                case TRANSITION_STACK:
                    child.setPivotX(w * 0.5f);
                    child.setPivotY(h * 0.5f);
                    if (offset > 0) {
                        child.setTranslationX(-offset * w * 0.45f);
                        float s = Math.max(0.72f, 1f - offset * 0.24f);
                        child.setScaleX(s);
                        child.setScaleY(s);
                        child.setAlpha(Math.max(0f, 1f - offset * 0.85f));
                    } else {
                        child.setRotationY(offset * 12f);
                    }
                    break;

                case TRANSITION_DEPTH_FLIP:
                    child.setPivotX(w * 0.5f);
                    child.setPivotY(h * 0.5f);
                    child.setRotationX(absOff * 22f);
                    child.setRotationY(offset * 68f);
                    float dScale = Math.max(0.68f, 1f - absOff * 0.30f);
                    child.setScaleX(dScale);
                    child.setScaleY(dScale);
                    child.setAlpha(Math.max(0.1f, 1f - absOff * 0.72f));
                    break;

                case TRANSITION_FLAT:
                default:
                    child.setAlpha(Math.max(0.4f, 1f - absOff * 0.35f));
                    break;
            }
        }
    }
}
