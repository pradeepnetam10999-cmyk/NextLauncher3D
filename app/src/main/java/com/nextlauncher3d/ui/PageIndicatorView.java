package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Pure GPU hardware-accelerated pill/dot page indicator (NO software layer!).
 */
public class PageIndicatorView extends View {
    private int pageCount = 1;
    private float position = 0f;
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();

    public PageIndicatorView(Context context) {
        super(context);
        inactivePaint.setColor(Color.parseColor("#66FFFFFF"));
        activePaint.setColor(Color.parseColor("#00E5FF"));
    }

    public void setAccentColor(int color) {
        activePaint.setColor(color);
        invalidate();
    }

    public void setPageCount(int count) {
        this.pageCount = Math.max(1, count);
        invalidate();
    }

    public void setPosition(float pos) {
        this.position = pos;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pageCount <= 1) return;
        float d = getResources().getDisplayMetrics().density;
        float spacing = 16f * d;
        float dotR = 3.0f * d;
        float totalW = (pageCount - 1) * spacing;
        float startX = (getWidth() - totalW) * 0.5f;
        float cy = getHeight() * 0.5f;

        for (int i = 0; i < pageCount; i++) {
            canvas.drawCircle(startX + i * spacing, cy, dotR, inactivePaint);
        }
        float ax = startX + Math.max(0f, Math.min(pageCount - 1, position)) * spacing;
        pill.set(ax - 9f * d, cy - 3.2f * d, ax + 9f * d, cy + 3.2f * d);
        canvas.drawRoundRect(pill, 4f * d, 4f * d, activePaint);
    }
}
