package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.nextlauncher3d.R;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.perf.PerformanceEngine;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Lag-free GPU hardware-accelerated IconView supporting:
 * - Pure untouched Original Icon mode (SHAPE_ORIGINAL: zero frame, zero border, zero cropping!)
 * - 4 optional 3D shapes (Cyber Squircle, Orb Circle, Hexagon 3D, Diamond Frame)
 * - Cached GPU Bitmap textures via {@link PerformanceEngine}
 * - Silky spring press feedback via RenderThread {@link android.view.ViewPropertyAnimator}
 */
public class IconView extends FrameLayout {
    private static final OvershootInterpolator SPRING = new OvershootInterpolator(2.2f);

    private final LauncherItem item;
    private final ImageView imageView;
    private final TextView labelView;
    private final ImageView deleteBadge;
    private OnClickListener deleteClickListener;

    public IconView(Context context, LauncherItem item, boolean showLabel,
                    int shapeMode, int accentColor, int secondaryColor) {
        super(context);
        this.item = item;
        setClipChildren(false);
        setClipToPadding(false);
        setClickable(true);
        setFocusable(true);

        int pad = dp(3);
        setPadding(pad, pad, pad, pad);

        int iconSize = dp(showLabel ? 56 : 50);

        imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setImageBitmap(getOrRenderBitmap(item, iconSize, shapeMode, accentColor, secondaryColor));
        LayoutParams gParams = new LayoutParams(iconSize + dp(8), iconSize + dp(8));
        gParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        addView(imageView, gParams);

        labelView = new TextView(context);
        if (showLabel) {
            labelView.setText(item.title);
            labelView.setTextColor(Color.parseColor("#F4F9FF"));
            labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            labelView.setSingleLine(true);
            labelView.setEllipsize(TextUtils.TruncateAt.END);
            labelView.setGravity(Gravity.CENTER);
            labelView.setShadowLayer(1.8f, 0f, 1.2f, Color.argb(200, 0, 0, 0));
            LayoutParams lParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
            lParams.topMargin = iconSize + dp(10);
            addView(labelView, lParams);
        }

        deleteBadge = new ImageView(context);
        deleteBadge.setImageResource(R.drawable.ic_delete_badge);
        deleteBadge.setVisibility(GONE);
        int badgeSize = dp(22);
        LayoutParams bParams = new LayoutParams(badgeSize, badgeSize);
        bParams.gravity = Gravity.END | Gravity.TOP;
        addView(deleteBadge, bParams);

        deleteBadge.setOnClickListener(v -> {
            if (deleteClickListener != null) deleteClickListener.onClick(this);
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animate().cancel();
                animate().scaleX(0.86f).scaleY(0.86f).setDuration(90L).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().cancel();
                animate().scaleX(1f).scaleY(1f).setDuration(300L).setInterpolator(SPRING).start();
                break;
        }
        return super.onTouchEvent(event);
    }

    public LauncherItem getItem() { return item; }
    public void setEditMode(boolean editMode) { deleteBadge.setVisibility(editMode ? VISIBLE : GONE); }
    public void setOnDeleteClickListener(OnClickListener listener) { this.deleteClickListener = listener; }

    public void playElasticPop(int delayMs) {
        animate().cancel();
        setScaleX(0.76f);
        setScaleY(0.76f);
        animate()
                .scaleX(1f).scaleY(1f)
                .setStartDelay(delayMs)
                .setDuration(460L)
                .setInterpolator(new OvershootInterpolator(2.4f))
                .start();
    }

    private Bitmap getOrRenderBitmap(LauncherItem item, int iconSize, int shapeMode, int accent, int sec) {
        String key = item.isFolder()
                ? "fld4_" + item.id + "_" + item.children.size() + "_" + shapeMode + "_" + accent
                : "ico4_" + item.id + "_" + iconSize + "_" + shapeMode + "_" + accent;

        Bitmap cached = PerformanceEngine.get().getBitmap(key);
        if (cached != null && !cached.isRecycled()) return cached;

        int dim = iconSize + dp(8);
        Bitmap bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        drawIconArtwork(canvas, dim, iconSize, item, shapeMode, accent, sec);
        PerformanceEngine.get().putBitmap(key, bmp);
        return bmp;
    }

    private static Path buildFramePath(float cx, float cy, float r, int mode) {
        Path p = new Path();
        if (mode == ThemeManager.SHAPE_CIRCLE) {
            p.addCircle(cx, cy, r, Path.Direction.CW);
        } else if (mode == ThemeManager.SHAPE_HEXAGON) {
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(60 * i - 30);
                float x = cx + (float) (Math.cos(a) * r * 1.03f);
                float y = cy + (float) (Math.sin(a) * r * 1.03f);
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.close();
        } else if (mode == ThemeManager.SHAPE_DIAMOND) {
            float d = r * 1.04f;
            p.moveTo(cx, cy - d);
            p.lineTo(cx + d, cy);
            p.lineTo(cx, cy + d);
            p.lineTo(cx - d, cy);
            p.close();
        } else {
            p.addRoundRect(new RectF(cx - r, cy - r, cx + r, cy + r), r * 0.56f, r * 0.56f, Path.Direction.CW);
        }
        return p;
    }

    private static void drawIconArtwork(Canvas canvas, int dim, int iconSize, LauncherItem item,
                                        int shapeMode, int accent, int sec) {
        float cx = dim * 0.5f;
        float cy = dim * 0.5f;
        float r = iconSize * 0.5f;
        float left = cx - r;
        float top = cy - r;

        if (item.isFolder()) {
            Path frame = buildFramePath(cx, cy, r + 1.5f,
                    shapeMode == ThemeManager.SHAPE_ORIGINAL ? ThemeManager.SHAPE_SQUIRCLE : shapeMode);
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setShader(new LinearGradient(left, top, left + iconSize, top + iconSize,
                    Color.argb(210, Color.red(sec) / 5 + 10, Color.green(sec) / 5 + 20, Color.blue(sec) / 4 + 36),
                    Color.parseColor("#CC060E1C"), Shader.TileMode.CLAMP));
            canvas.drawPath(frame, bg);

            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(2.2f);
            border.setColor(Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent)));
            canvas.drawPath(frame, border);

            float innerPad = iconSize * 0.16f;
            float cell = (iconSize - innerPad * 3f) * 0.5f;
            int count = Math.min(4, item.children.size());
            for (int i = 0; i < count; i++) {
                Drawable d = item.children.get(i).icon;
                if (d == null) continue;
                int l = (int) (left + innerPad + (i % 2) * (cell + innerPad));
                int t = (int) (top + innerPad + (i / 2) * (cell + innerPad));
                d.setBounds(l, t, (int) (l + cell), (int) (t + cell));
                d.draw(canvas);
            }
            return;
        }

        // Pure untouched Original Icon — no frame, no border, no cropping, no tint!
        if (shapeMode == ThemeManager.SHAPE_ORIGINAL) {
            if (item.icon != null) {
                item.icon.setBounds((int) left, (int) top, (int) (left + iconSize), (int) (top + iconSize));
                item.icon.draw(canvas);
            }
            return;
        }

        // Optional shaped 3D frame
        Path frame = buildFramePath(cx, cy, r + 2.0f, shapeMode);
        Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG);
        plate.setColor(Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent)));
        canvas.drawPath(frame, plate);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.9f);
        stroke.setColor(Color.argb(155, Color.red(accent), Color.green(accent), Color.blue(accent)));
        canvas.drawPath(frame, stroke);

        canvas.save();
        canvas.clipPath(buildFramePath(cx, cy, r - 0.8f, shapeMode));
        if (item.icon != null) {
            int pad = shapeMode == ThemeManager.SHAPE_DIAMOND ? (int) (iconSize * 0.13f) : 3;
            item.icon.setBounds((int) left + pad, (int) top + pad,
                    (int) (left + iconSize) - pad, (int) (top + iconSize) - pad);
            item.icon.draw(canvas);
        }
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setShader(new LinearGradient(left, top, left, cy,
                Color.parseColor("#32FFFFFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, left + iconSize, cy, sheen);
        canvas.restore();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
