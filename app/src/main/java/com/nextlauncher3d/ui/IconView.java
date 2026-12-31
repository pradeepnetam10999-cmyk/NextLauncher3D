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
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.nextlauncher3d.R;
import com.nextlauncher3d.animations.JellyShakeAnimation;
import com.nextlauncher3d.model.LauncherItem;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Upgraded 3D IconView supporting:
 * - 5 icon frame shapes (Cyber Squircle, Orb Circle, Hexagon 3D, Diamond, Clean Original)
 * - Dynamic theme accent/secondary neon rim glow
 * - Live {@link JellyShakeAnimation} bitmap mesh wobble
 * - Folder 2x2 preview & Edit-mode delete badge
 */
public class IconView extends FrameLayout {
    private final LauncherItem item;
    private final IconGraphicView graphicView;
    private final TextView labelView;
    private final ImageView deleteBadge;
    private OnClickListener deleteClickListener;

    public IconView(Context context, LauncherItem item, boolean showLabel,
                    int shapeMode, int accentColor, int secondaryColor) {
        super(context);
        this.item = item;
        setClipChildren(false);
        setClipToPadding(false);

        int pad = dp(3);
        setPadding(pad, pad, pad, pad);

        int iconSize = dp(showLabel ? 56 : 50);

        graphicView = new IconGraphicView(context, item, iconSize, shapeMode, accentColor, secondaryColor);
        LayoutParams gParams = new LayoutParams(iconSize + dp(16), iconSize + dp(16));
        gParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        addView(graphicView, gParams);

        labelView = new TextView(context);
        if (showLabel) {
            labelView.setText(item.title);
            labelView.setTextColor(Color.parseColor("#F2F8FF"));
            labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            labelView.setSingleLine(true);
            labelView.setEllipsize(TextUtils.TruncateAt.END);
            labelView.setGravity(Gravity.CENTER);
            labelView.setShadowLayer(5f, 0f, 1.5f, Color.BLACK);
            LayoutParams lParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
            lParams.topMargin = iconSize + dp(14);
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

    public LauncherItem getItem() {
        return item;
    }

    public void setEditMode(boolean editMode) {
        deleteBadge.setVisibility(editMode ? VISIBLE : GONE);
    }

    public void setOnDeleteClickListener(OnClickListener listener) {
        this.deleteClickListener = listener;
    }

    public void playJellyShake(int mode) {
        graphicView.triggerJelly(mode);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private static final class IconGraphicView extends View {
        private final LauncherItem item;
        private final int iconSize;
        private final int shapeMode;
        private final int accentColor;
        private final int secondaryColor;
        private final JellyShakeAnimation jellyTwo;
        private final JellyShakeAnimation jellyFour;
        private JellyShakeAnimation activeJelly;
        private Bitmap snapshot;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        IconGraphicView(Context context, LauncherItem item, int iconSize,
                        int shapeMode, int accentColor, int secondaryColor) {
            super(context);
            this.item = item;
            this.iconSize = iconSize;
            this.shapeMode = shapeMode;
            this.accentColor = accentColor;
            this.secondaryColor = secondaryColor;
            this.jellyTwo = new JellyShakeAnimation(context, JellyShakeAnimation.MODE_TOP_TWO_CORNERS);
            this.jellyFour = new JellyShakeAnimation(context, JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        void triggerJelly(int mode) {
            if (snapshot == null || snapshot.isRecycled()) rebuildSnapshot();
            activeJelly = (mode == JellyShakeAnimation.MODE_ALL_FOUR_CORNERS) ? jellyFour : jellyTwo;
            activeJelly.start();
            invalidate();
        }

        void rebuildSnapshot() {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                int dim = iconSize + (int) (16 * getResources().getDisplayMetrics().density);
                w = dim;
                h = dim;
            }
            if (snapshot != null && !snapshot.isRecycled()) snapshot.recycle();
            snapshot = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            drawIconArtwork(new Canvas(snapshot), w, h);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w > 0 && h > 0) rebuildSnapshot();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (snapshot == null || snapshot.isRecycled()) rebuildSnapshot();
            if (activeJelly != null && activeJelly.isRunning()) {
                if (activeJelly.draw(canvas, snapshot, 0f, 0f, getWidth(), getHeight())) {
                    postInvalidateOnAnimation();
                    return;
                }
            }
            canvas.drawBitmap(snapshot, 0f, 0f, paint);
        }

        private Path buildFramePath(float cx, float cy, float r, int mode) {
            Path p = new Path();
            if (mode == ThemeManager.SHAPE_CIRCLE) {
                p.addCircle(cx, cy, r, Path.Direction.CW);
            } else if (mode == ThemeManager.SHAPE_HEXAGON) {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(60 * i - 30);
                    float x = cx + (float) (Math.cos(a) * r * 1.03f);
                    float y = cy + (float) (Math.sin(a) * r * 1.03f);
                    if (i == 0) p.moveTo(x, y);
                    else p.lineTo(x, y);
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
                RectF rect = new RectF(cx - r, cy - r, cx + r, cy + r);
                p.addRoundRect(rect, r * 0.56f, r * 0.56f, Path.Direction.CW);
            }
            return p;
        }

        private void drawIconArtwork(Canvas canvas, int w, int h) {
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float r = iconSize * 0.5f;
            float left = cx - r;
            float top = cy - r;

            int accentSoft = Color.argb(46, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
            int accentStroke = Color.argb(145, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));

            if (item.isFolder()) {
                Path frame = buildFramePath(cx, cy, r + 2f, shapeMode == ThemeManager.SHAPE_ORIGINAL ? ThemeManager.SHAPE_SQUIRCLE : shapeMode);
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setShader(new LinearGradient(left, top, left + iconSize, top + iconSize,
                        Color.argb(215, Color.red(secondaryColor) / 5 + 8, Color.green(secondaryColor) / 5 + 16, Color.blue(secondaryColor) / 4 + 28),
                        Color.parseColor("#DD060E1C"), Shader.TileMode.CLAMP));
                canvas.drawPath(frame, bg);

                Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
                border.setStyle(Paint.Style.STROKE);
                border.setStrokeWidth(2.8f);
                border.setColor(accentStroke);
                canvas.drawPath(frame, border);

                float innerPad = iconSize * 0.16f;
                float cell = (iconSize - innerPad * 3f) * 0.5f;
                int count = Math.min(4, item.children.size());
                for (int i = 0; i < count; i++) {
                    Drawable d = item.children.get(i).icon;
                    if (d == null) continue;
                    int col = i % 2;
                    int row = i / 2;
                    int l = (int) (left + innerPad + col * (cell + innerPad));
                    int t = (int) (top + innerPad + row * (cell + innerPad));
                    d.setBounds(l, t, (int) (l + cell), (int) (t + cell));
                    d.draw(canvas);
                }
                return;
            }

            if (shapeMode != ThemeManager.SHAPE_ORIGINAL) {
                Path frame = buildFramePath(cx, cy, r + 2.5f, shapeMode);
                Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG);
                plate.setColor(accentSoft);
                canvas.drawPath(frame, plate);

                Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(2.0f);
                stroke.setColor(accentStroke);
                canvas.drawPath(frame, stroke);

                canvas.save();
                canvas.clipPath(buildFramePath(cx, cy, r - 1f, shapeMode));
                if (item.icon != null) {
                    int pad = shapeMode == ThemeManager.SHAPE_DIAMOND ? (int) (iconSize * 0.14f) : 4;
                    item.icon.setBounds((int) left + pad, (int) top + pad, (int) (left + iconSize) - pad, (int) (top + iconSize) - pad);
                    item.icon.draw(canvas);
                }
                Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
                sheen.setShader(new LinearGradient(left, top, left, cy,
                        Color.parseColor("#3AFFFFFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP));
                canvas.drawRect(left, top, left + iconSize, cy, sheen);
                canvas.restore();
            } else if (item.icon != null) {
                item.icon.setBounds((int) left, (int) top, (int) (left + iconSize), (int) (top + iconSize));
                item.icon.draw(canvas);
            }
        }
    }
}
