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
    private int defaultPage = 0;
    private boolean hasDiscoverPage = false;
    private float position = 0f;
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint defaultRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();

    public PageIndicatorView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        inactivePaint.setColor(Color.parseColor("#66FFFFFF"));
        activePaint.setColor(Color.parseColor("#00E5FF"));
        defaultRingPaint.setStyle(Paint.Style.STROKE);
        defaultRingPaint.setStrokeWidth(1.5f * d);
        defaultRingPaint.setColor(Color.parseColor("#CCFFFFFF"));
        gPaint.setColor(Color.parseColor("#CCFFFFFF"));
        gPaint.setTextSize(9.5f * d);
        gPaint.setTextAlign(Paint.Align.CENTER);
        gPaint.setFakeBoldText(true);
    }

    public void setAccentColor(int color) {
        activePaint.setColor(color);
        invalidate();
    }

    public void setPageCount(int count) {
        this.pageCount = Math.max(1, count);
        invalidate();
    }

    public void setHasDiscoverPage(boolean has) {
        this.hasDiscoverPage = has;
        invalidate();
    }

    public void setDefaultPage(int page) {
        this.defaultPage = Math.max(0, page);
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
        float spacing = 18f * d;
        float dotR = 3.0f * d;
        float totalW = (pageCount - 1) * spacing;
        float startX = (getWidth() - totalW) * 0.5f;
        float cy = getHeight() * 0.5f;

        for (int i = 0; i < pageCount; i++) {
            float cx = startX + i * spacing;
            if (hasDiscoverPage && i == 0) {
                canvas.drawText("G", cx, cy + 3.4f * d, gPaint);
                continue;
            }
            if (i == defaultPage) {
                canvas.drawCircle(cx, cy, 5.2f * d, defaultRingPaint);
            }
            canvas.drawCircle(cx, cy, dotR, inactivePaint);
        }
        float ax = startX + Math.max(0f, Math.min(pageCount - 1, position)) * spacing;
        pill.set(ax - 9f * d, cy - 3.2f * d, ax + 9f * d, cy + 3.2f * d);
        canvas.drawRoundRect(pill, 4f * d, 4f * d, activePaint);
    }
}
