package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Upgraded Next Launcher 3D orbital HUD clock widget showing:
 * - Digital time + animated glowing seconds arc
 * - Real device battery percentage ring & charging indicator
 * - Date & dynamic theme accent/secondary colors
 */
public class ClockWidgetView extends View {
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint battTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF outerOval = new RectF();
    private final RectF battOval = new RectF();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, dd MMM", Locale.getDefault());

    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#7C4DFF");
    private int batteryPct = 100;
    private boolean isCharging = false;

    public ClockWidgetView(Context context) {
        super(context);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(2f));

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(dp(3.8f));
        arcPaint.setStrokeCap(Paint.Cap.ROUND);

        battBgPaint.setStyle(Paint.Style.STROKE);
        battBgPaint.setStrokeWidth(dp(2.4f));
        battBgPaint.setColor(Color.parseColor("#2AFFFFFF"));

        battArcPaint.setStyle(Paint.Style.STROKE);
        battArcPaint.setStrokeWidth(dp(2.6f));
        battArcPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setColor(Color.parseColor("#F5FBFF"));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        subTextPaint.setTextAlign(Paint.Align.CENTER);
        subTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        battTextPaint.setColor(Color.parseColor("#D8F0FF"));
        battTextPaint.setTextAlign(Paint.Align.CENTER);
        battTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
    }

    public void applyTheme(int accent, int secondary) {
        this.accentColor = accent;
        this.secondaryColor = secondary;
        ringPaint.setColor(Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)));
        subTextPaint.setColor(Color.argb(220, Color.red(accent), Color.green(accent), Color.blue(accent)));
        textPaint.setShadowLayer(14f, 0f, 0f, Color.argb(145, Color.red(accent), Color.green(accent), Color.blue(accent)));
        updateShader();
        invalidate();
    }

    public void setBatteryState(int pct, boolean charging) {
        this.batteryPct = Math.max(0, Math.min(100, pct));
        this.isCharging = charging;
        invalidate();
    }

    private void updateShader() {
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        if (cx <= 0 || cy <= 0) return;
        int clear = Color.argb(0, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        arcPaint.setShader(new SweepGradient(cx, cy,
                new int[]{clear, accentColor, secondaryColor},
                new float[]{0f, 0.72f, 1f}));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w * 0.44f, h * 0.88f);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        outerOval.set(cx - size * 0.5f, cy - size * 0.5f, cx + size * 0.5f, cy + size * 0.5f);
        float inset = dp(8f);
        battOval.set(outerOval.left + inset, outerOval.top + inset, outerOval.right - inset, outerOval.bottom - inset);
        textPaint.setTextSize(size * 0.255f);
        subTextPaint.setTextSize(size * 0.095f);
        battTextPaint.setTextSize(size * 0.088f);
        updateShader();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Calendar cal = Calendar.getInstance();
        float seconds = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
        float secAngle = (seconds / 60f) * 360f;
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;

        // Glass core
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setColor(Color.parseColor("#66040C1A"));
        canvas.drawCircle(cx, cy, outerOval.width() * 0.5f, core);

        // Inner battery arc
        canvas.drawArc(battOval, 135f, 270f, false, battBgPaint);
        battArcPaint.setColor(batteryPct <= 20 ? Color.parseColor("#FF3D57") : accentColor);
        canvas.drawArc(battOval, 135f, 270f * (batteryPct / 100f), false, battArcPaint);

        // Outer rotating orbital seconds arc
        canvas.drawOval(outerOval, ringPaint);
        canvas.save();
        canvas.rotate(secAngle - 90f, cx, cy);
        canvas.drawArc(outerOval, 0f, 118f, false, arcPaint);
        canvas.restore();

        // Digital Time, Date, Battery %
        String timeStr = timeFmt.format(cal.getTime());
        String dateStr = dateFmt.format(cal.getTime()).toUpperCase(Locale.getDefault());
        String battStr = (isCharging ? "⚡ " : "") + batteryPct + "%";

        canvas.drawText(timeStr, cx, cy + textPaint.getTextSize() * 0.14f, textPaint);
        canvas.drawText(dateStr, cx, cy + textPaint.getTextSize() * 0.64f, subTextPaint);
        canvas.drawText(battStr, cx, outerOval.bottom - dp(12f), battTextPaint);

        postInvalidateDelayed(250L);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
