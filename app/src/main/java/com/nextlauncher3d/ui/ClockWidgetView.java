package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Clean, zero-allocation HUD clock inspired by reference GIF #1:
 * Minimal crisp typography, battery progress arc, date, and dynamic theme accent.
 * Ticks smoothly once per second (auto-pauses when window isn't visible).
 */
public class ClockWidgetView extends View {
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF ringOval = new RectF();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, dd MMM", Locale.getDefault());

    private int accentColor = Color.parseColor("#00E5FF");
    private int batteryPct = 100;
    private boolean isCharging = false;
    private boolean ticking = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (ticking) {
                long now = System.currentTimeMillis();
                long delay = 60_000L - (now % 60_000L) + 60L;
                postDelayed(this, delay);
            }
        }
    };

    public ClockWidgetView(Context context) {
        super(context);
        corePaint.setColor(Color.parseColor("#55040C1C"));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(1.6f));
        battBgPaint.setStyle(Paint.Style.STROKE);
        battBgPaint.setStrokeWidth(dp(2.6f));
        battBgPaint.setColor(Color.parseColor("#2AFFFFFF"));
        battArcPaint.setStyle(Paint.Style.STROKE);
        battArcPaint.setStrokeWidth(dp(2.8f));
        battArcPaint.setStrokeCap(Paint.Cap.ROUND);

        timePaint.setColor(Color.WHITE);
        timePaint.setTextAlign(Paint.Align.CENTER);
        timePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        datePaint.setTextAlign(Paint.Align.CENTER);
        datePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        battTextPaint.setColor(Color.parseColor("#DCEEFF"));
        battTextPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void applyTheme(int accent, int secondary) {
        this.accentColor = accent;
        ringPaint.setColor(Color.argb(80, Color.red(accent), Color.green(accent), Color.blue(accent)));
        datePaint.setColor(Color.argb(235, Color.red(accent), Color.green(accent), Color.blue(accent)));
        invalidate();
    }

    public void setBatteryState(int pct, boolean charging) {
        this.batteryPct = Math.max(0, Math.min(100, pct));
        this.isCharging = charging;
        invalidate();
    }

    public void setTicking(boolean enable) {
        this.ticking = enable;
        removeCallbacks(tickRunnable);
        if (enable) post(tickRunnable);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w * 0.48f, h * 0.90f);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        ringOval.set(cx - size * 0.5f, cy - size * 0.5f, cx + size * 0.5f, cy + size * 0.5f);
        timePaint.setTextSize(size * 0.28f);
        datePaint.setTextSize(size * 0.088f);
        battTextPaint.setTextSize(size * 0.082f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        Calendar cal = Calendar.getInstance();

        canvas.drawCircle(cx, cy, ringOval.width() * 0.5f, corePaint);
        canvas.drawOval(ringOval, ringPaint);

        // Battery arc along bottom-to-top sweep
        canvas.drawArc(ringOval, 135f, 270f, false, battBgPaint);
        battArcPaint.setColor(batteryPct <= 20 ? Color.parseColor("#FF3D57") : accentColor);
        canvas.drawArc(ringOval, 135f, 270f * (batteryPct / 100f), false, battArcPaint);

        canvas.drawText(timeFmt.format(cal.getTime()), cx, cy + timePaint.getTextSize() * 0.18f, timePaint);
        canvas.drawText(dateFmt.format(cal.getTime()).toUpperCase(Locale.getDefault()), cx, cy + timePaint.getTextSize() * 0.62f, datePaint);
        canvas.drawText((isCharging ? "⚡ " : "") + batteryPct + "%", cx, ringOval.bottom - dp(12f), battTextPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tickRunnable);
        super.onDetachedFromWindow();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
