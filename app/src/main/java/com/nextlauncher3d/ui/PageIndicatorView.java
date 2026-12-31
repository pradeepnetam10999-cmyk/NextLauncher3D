package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * Glowing neon page indicator dots synced to the active theme accent color.
 */
public class PageIndicatorView extends View {
    private int pageCount = 1;
    private float position = 0f;
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PageIndicatorView(Context context) {
        super(context);
        inactivePaint.setColor(Color.parseColor("#55FFFFFF"));
        activePaint.setColor(Color.parseColor("#00E5FF"));
        activePaint.setShadowLayer(9f, 0f, 0f, Color.parseColor("#AA00E5FF"));
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setAccentColor(int color) {
        activePaint.setColor(color);
        activePaint.setShadowLayer(9f, 0f, 0f, Color.argb(190, Color.red(color), Color.green(color), Color.blue(color)));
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
        float spacing = 18f * d;
        float dotR = 3.1f * d;
        float activeR = 4.6f * d;
        float totalW = (pageCount - 1) * spacing;
        float startX = (getWidth() - totalW) * 0.5f;
        float cy = getHeight() * 0.5f;

        for (int i = 0; i < pageCount; i++) {
            canvas.drawCircle(startX + i * spacing, cy, dotR, inactivePaint);
        }
        float ax = startX + Math.max(0f, Math.min(pageCount - 1, position)) * spacing;
        canvas.drawCircle(ax, cy, activeR, activePaint);
    }
}
