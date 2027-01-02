package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Interactive free-move & free-resize wrapper for ANY Home Screen widget
 * (Built-in Clock HUD, RAM Monitor, Quick Controls, AND real Android AppWidgetHostViews).
 *
 * - Normal mode: passes all taps & scrolls through to widget children; detects long-press
 *   even when an AppWidgetHostView consumes touches internally!
 * - Edit mode: glowing accent border + 4 draggable edge handles (L/R/T/B) + free X/Y body drag
 *   + compact action bar (Prev Page / Next Page / Remove / Done).
 */
public class WidgetEditFrame extends FrameLayout {
    public interface Listener {
        void onEditStarted(WidgetEditFrame frame);
        void onTransformChanged(WidgetEditFrame frame, float x, float y, int wPx, int hPx, boolean finalCommit);
        void onMovePage(WidgetEditFrame frame, int deltaPage);
        void onRemove(WidgetEditFrame frame);
        void onEditDone(WidgetEditFrame frame);
    }

    private static final int MODE_NONE = 0;
    private static final int MODE_MOVE = 1;
    private static final int MODE_RESIZE_L = 2;
    private static final int MODE_RESIZE_R = 3;
    private static final int MODE_RESIZE_T = 4;
    private static final int MODE_RESIZE_B = 5;

    private final View contentView;
    private final View borderOverlay;
    private final GradientDrawable borderBg;
    private final View handleL, handleR, handleT, handleB;
    private final LinearLayout actionBar;
    private final TextView pageInfoBtn;
    private final int touchSlop;
    private final int longPressMs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Listener listener;
    private int accentColor = Color.parseColor("#00E5FF");
    private boolean editing = false;
    private boolean longPressFired = false;
    private float downRawX, downRawY;
    private float startX, startY;
    private int startW, startH;
    private int dragMode = MODE_NONE;
    private int minW, minH, maxW, maxH;
    private int pendingEdgeDir = 0; // -1 prev page, +1 next page
    private long lastEdgeFlipMs = 0L;

    private final Runnable edgeFlipRunnable = () -> {
        if (editing && dragMode == MODE_MOVE && pendingEdgeDir != 0 && listener != null) {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastEdgeFlipMs > 650L) {
                lastEdgeFlipMs = now;
                int dir = pendingEdgeDir;
                pendingEdgeDir = 0;
                listener.onMovePage(this, dir);
            }
        }
    };

    private final Runnable longPressRunnable = () -> {
        if (!editing) {
            longPressFired = true;
            setEditing(true);
            if (listener != null) listener.onEditStarted(this);
        }
    };

    public WidgetEditFrame(Context context, View contentView, int accentColor) {
        super(context);
        this.contentView = contentView;
        this.accentColor = accentColor;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        this.longPressMs = Math.max(380, ViewConfiguration.getLongPressTimeout());
        this.minW = dp(112);
        this.minH = dp(64);
        this.maxW = getResources().getDisplayMetrics().widthPixels - dp(16);
        this.maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.68f);

        setClipChildren(false);
        setClipToPadding(false);

        addView(contentView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Glowing dashed/solid selection border
        borderBg = new GradientDrawable();
        borderBg.setColor(Color.argb(26, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
        borderBg.setCornerRadius(dp(18));
        borderBg.setStroke(dp(2), accentColor);
        borderOverlay = new View(context);
        borderOverlay.setBackground(borderBg);
        borderOverlay.setVisibility(GONE);
        borderOverlay.setClickable(false);
        addView(borderOverlay, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // 4 crisp glowing resize handles (Left / Right / Top / Bottom)
        handleL = makeHandleDot(accentColor);
        handleR = makeHandleDot(accentColor);
        handleT = makeHandleDot(accentColor);
        handleB = makeHandleDot(accentColor);

        addView(handleL, new LayoutParams(dp(26), dp(26), Gravity.START | Gravity.CENTER_VERTICAL));
        addView(handleR, new LayoutParams(dp(26), dp(26), Gravity.END | Gravity.CENTER_VERTICAL));
        addView(handleT, new LayoutParams(dp(26), dp(26), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        addView(handleB, new LayoutParams(dp(26), dp(26), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        ((LayoutParams) handleL.getLayoutParams()).leftMargin = -dp(13);
        ((LayoutParams) handleR.getLayoutParams()).rightMargin = -dp(13);
        ((LayoutParams) handleT.getLayoutParams()).topMargin = -dp(13);
        ((LayoutParams) handleB.getLayoutParams()).bottomMargin = -dp(13);

        bindHandle(handleL, MODE_RESIZE_L);
        bindHandle(handleR, MODE_RESIZE_R);
        bindHandle(handleT, MODE_RESIZE_T);
        bindHandle(handleB, MODE_RESIZE_B);

        // Compact floating action bar (Prev Page • Remove • Next Page • Done)
        actionBar = new LinearLayout(context);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setGravity(Gravity.CENTER_VERTICAL);
        actionBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.parseColor("#E60A1628"));
        barBg.setCornerRadius(dp(18));
        barBg.setStroke(dp(1), accentColor);
        actionBar.setBackground(barBg);
        actionBar.setVisibility(GONE);

        TextView prevBtn = makeActionChip("◀ P", Color.WHITE);
        prevBtn.setOnClickListener(v -> { if (listener != null) listener.onMovePage(this, -1); });
        actionBar.addView(prevBtn);

        pageInfoBtn = makeActionChip("Drag / Resize", Color.parseColor("#B8D4F4"));
        pageInfoBtn.setClickable(false);
        actionBar.addView(pageInfoBtn);

        TextView nextBtn = makeActionChip("P ▶", Color.WHITE);
        nextBtn.setOnClickListener(v -> { if (listener != null) listener.onMovePage(this, +1); });
        actionBar.addView(nextBtn);

        TextView delBtn = makeActionChip("🗑", Color.parseColor("#FF5C75"));
        delBtn.setOnClickListener(v -> { if (listener != null) listener.onRemove(this); });
        actionBar.addView(delBtn);

        TextView doneBtn = makeActionChip("✓", accentColor);
        doneBtn.setOnClickListener(v -> {
            setEditing(false);
            if (listener != null) listener.onEditDone(this);
        });
        actionBar.addView(doneBtn);

        LayoutParams abLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        abLp.topMargin = -dp(40);
        addView(actionBar, abLp);

        setHandleVisibility(GONE);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public View getContentView() { return contentView; }
    public boolean isEditing() { return editing; }

    public void setEditing(boolean edit) {
        this.editing = edit;
        borderOverlay.setVisibility(edit ? VISIBLE : GONE);
        actionBar.setVisibility(edit ? VISIBLE : GONE);
        setHandleVisibility(edit ? VISIBLE : GONE);
        if (edit) {
            bringToFront();
            if (getTranslationY() + getTop() < dp(46)) {
                // Flip action bar inside/below if widget is near the very top edge
                LayoutParams abLp = (LayoutParams) actionBar.getLayoutParams();
                abLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                abLp.topMargin = 0;
                abLp.bottomMargin = -dp(40);
                actionBar.setLayoutParams(abLp);
            } else {
                LayoutParams abLp = (LayoutParams) actionBar.getLayoutParams();
                abLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                abLp.topMargin = -dp(40);
                abLp.bottomMargin = 0;
                actionBar.setLayoutParams(abLp);
            }
            animate().scaleX(1.015f).scaleY(1.015f).setDuration(120L).start();
        } else {
            animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
            dragMode = MODE_NONE;
        }
    }

    private void setHandleVisibility(int vis) {
        handleL.setVisibility(vis);
        handleR.setVisibility(vis);
        handleT.setVisibility(vis);
        handleB.setVisibility(vis);
    }

    private View makeHandleDot(int color) {
        View v = new View(getContext());
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(dp(2.5f), Color.parseColor("#040914"));
        v.setBackground(d);
        v.setClickable(true);
        return v;
    }

    private TextView makeActionChip(String text, int color) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(7), dp(4), dp(7), dp(4));
        tv.setClickable(true);
        return tv;
    }

    private void bindHandle(View handle, int mode) {
        handle.setOnTouchListener((v, ev) -> {
            if (!editing) return false;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    dragMode = mode;
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    startX = getTranslationX();
                    startY = getTranslationY();
                    startW = getWidth() > 0 ? getWidth() : getLayoutParams().width;
                    startH = getHeight() > 0 ? getHeight() : getLayoutParams().height;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragMode == mode) {
                        applyDragDelta(ev.getRawX() - downRawX, ev.getRawY() - downRawY, false);
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragMode == mode) {
                        applyDragDelta(ev.getRawX() - downRawX, ev.getRawY() - downRawY, true);
                        dragMode = MODE_NONE;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    }
                    break;
            }
            return false;
        });
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (editing) {
            // Allow taps/drags on handles & actionBar to reach them directly!
            if (isPointInView(actionBar, ev.getX(), ev.getY())
                    || isPointInView(handleL, ev.getX(), ev.getY())
                    || isPointInView(handleR, ev.getX(), ev.getY())
                    || isPointInView(handleT, ev.getX(), ev.getY())
                    || isPointInView(handleB, ev.getX(), ev.getY())) {
                return false;
            }
            // Intercept body touches for smooth free X/Y drag!
            return true;
        }
        // Normal mode: detect long-press cleanly without breaking inner widget clicks!
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                longPressFired = false;
                downRawX = ev.getRawX();
                downRawY = ev.getRawY();
                handler.removeCallbacks(longPressRunnable);
                handler.postDelayed(longPressRunnable, longPressMs);
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(ev.getRawX() - downRawX, ev.getRawY() - downRawY) > touchSlop) {
                    handler.removeCallbacks(longPressRunnable);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPressRunnable);
                if (longPressFired) {
                    longPressFired = false;
                    return true;
                }
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!editing) return super.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                dragMode = MODE_MOVE;
                downRawX = ev.getRawX();
                downRawY = ev.getRawY();
                startX = getTranslationX();
                startY = getTranslationY();
                startW = getWidth() > 0 ? getWidth() : getLayoutParams().width;
                startH = getHeight() > 0 ? getHeight() : getLayoutParams().height;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragMode == MODE_MOVE) {
                    applyDragDelta(ev.getRawX() - downRawX, ev.getRawY() - downRawY, false);
                    float sw = getResources().getDisplayMetrics().widthPixels;
                    float rx = ev.getRawX();
                    int newDir = (rx < sw * 0.10f) ? -1 : (rx > sw * 0.90f ? +1 : 0);
                    if (newDir != pendingEdgeDir) {
                        pendingEdgeDir = newDir;
                        handler.removeCallbacks(edgeFlipRunnable);
                        if (newDir != 0) {
                            pageInfoBtn.setText(newDir < 0 ? "◀ Prev Page…" : "Next Page… ▶");
                            handler.postDelayed(edgeFlipRunnable, 480L);
                        }
                    }
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pendingEdgeDir = 0;
                handler.removeCallbacks(edgeFlipRunnable);
                if (dragMode == MODE_MOVE) {
                    applyDragDelta(ev.getRawX() - downRawX, ev.getRawY() - downRawY, true);
                    dragMode = MODE_NONE;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                }
                break;
        }
        return true;
    }

    private void applyDragDelta(float dx, float dy, boolean finalCommit) {
        float nx = startX;
        float ny = startY;
        int nw = startW;
        int nh = startH;

        View parent = (View) getParent();
        int parentW = parent != null && parent.getWidth() > 0 ? parent.getWidth() : maxW;
        int parentH = parent != null && parent.getHeight() > 0 ? parent.getHeight() : (int) (maxH * 1.4f);

        if (dragMode == MODE_MOVE) {
            nx = startX + dx;
            ny = startY + dy;
            // Keep widget inside sensible screen bounds
            nx = Math.max(-getLeft() + dp(4), Math.min(parentW - getLeft() - nw - dp(4), nx));
            ny = Math.max(-getTop() + dp(4), Math.min(parentH - getTop() - Math.min(nh, dp(120)), ny));
            setTranslationX(nx);
            setTranslationY(ny);
        } else if (dragMode == MODE_RESIZE_R) {
            nw = clamp(Math.round(startW + dx), minW, Math.min(maxW, parentW - dp(8)));
            getLayoutParams().width = nw;
            requestLayout();
        } else if (dragMode == MODE_RESIZE_L) {
            int clampedW = clamp(Math.round(startW - dx), minW, Math.min(maxW, parentW - dp(8)));
            int actualDelta = startW - clampedW;
            nw = clampedW;
            nx = startX + actualDelta;
            setTranslationX(nx);
            getLayoutParams().width = nw;
            requestLayout();
        } else if (dragMode == MODE_RESIZE_B) {
            nh = clamp(Math.round(startH + dy), minH, maxH);
            getLayoutParams().height = nh;
            requestLayout();
        } else if (dragMode == MODE_RESIZE_T) {
            int clampedH = clamp(Math.round(startH - dy), minH, maxH);
            int actualDelta = startH - clampedH;
            nh = clampedH;
            ny = startY + actualDelta;
            setTranslationY(ny);
            getLayoutParams().height = nh;
            requestLayout();
        }

        if (pageInfoBtn != null) {
            pageInfoBtn.setText(Math.round(nw / density()) + "×" + Math.round(nh / density()));
        }
        if (listener != null) {
            listener.onTransformChanged(this, nx, ny, nw, nh, finalCommit);
        }
    }

    private boolean isPointInView(View v, float x, float y) {
        if (v == null || v.getVisibility() != VISIBLE) return false;
        return x >= v.getLeft() - dp(10) && x <= v.getRight() + dp(10)
                && y >= v.getTop() - dp(10) && y <= v.getBottom() + dp(10);
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private float density() { return getResources().getDisplayMetrics().density; }
    private int dp(float v) { return Math.round(v * density()); }
}
