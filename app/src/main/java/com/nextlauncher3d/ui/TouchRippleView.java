package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Lightweight glowing energy shockwave ripple overlay triggered on screen taps.
 */
public class TouchRippleView extends View {
    private static final long DURATION_MS = 520L;

    private static final class Ripple {
        final float x, y;
        final long startMs;
        final int color;
        Ripple(float x, float y, int color) {
            this.x = x;
            this.y = y;
            this.color = color;
            this.startMs = SystemClock.uptimeMillis();
        }
    }

    private final List<Ripple> ripples = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accentColor = Color.parseColor("#00E5FF");

    public TouchRippleView(Context context) {
        super(context);
        paint.setStyle(Paint.Style.STROKE);
    }

    public void setAccentColor(int color) {
        this.accentColor = color;
    }

    public void spawn(float x, float y) {
        if (ripples.size() > 6) ripples.remove(0);
        ripples.add(new Ripple(x, y, accentColor));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (ripples.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float maxR = 86f * getResources().getDisplayMetrics().density;
        Iterator<Ripple> it = ripples.iterator();
        while (it.hasNext()) {
            Ripple r = it.next();
            float t = (now - r.startMs) / (float) DURATION_MS;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float ease = 1f - (1f - t) * (1f - t);
            float radius = maxR * ease;
            int alpha = (int) (190 * (1f - t));
            paint.setColor(Color.argb(alpha, Color.red(r.color), Color.green(r.color), Color.blue(r.color)));
            paint.setStrokeWidth((1f - t * 0.7f) * 5.5f);
            canvas.drawCircle(r.x, r.y, radius, paint);

            // Inner fast ring
            if (t < 0.7f) {
                paint.setStrokeWidth(2.2f);
                paint.setColor(Color.argb((int) (alpha * 0.65f), 255, 255, 255));
                canvas.drawCircle(r.x, r.y, radius * 0.55f, paint);
            }
        }
        if (!ripples.isEmpty()) {
            postInvalidateOnAnimation();
        }
    }
}
