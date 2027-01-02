package com.nextlauncher3d;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.perf.PerformanceEngine;
import com.nextlauncher3d.theme.ThemeManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Interactive Wallpaper Crop & Custom Framing Screen:
 * - Pinch-to-zoom & 1-finger pan directly on the selected photo (EXIF-aware, OOM-safe)
 * - 4 Size/Aspect Modes: Full Screen, 3D Parallax (1.25x wide), Square 1:1, and Custom Free!
 * - In Custom Free mode, drag any of the 4 corner handles to pick an exact custom size!
 * - Rotate 90°, Reset, Cancel, and Apply to Home Only or Home + System Wallpaper.
 */
public class WallpaperCropActivity extends Activity {
    public static final String EXTRA_IMAGE_URI = "extra_image_uri";
    public static final String EXTRA_OUT_PATH = "extra_out_path";

    private static final int MODE_FULL = 0;
    private static final int MODE_PARALLAX = 1;
    private static final int MODE_SQUARE = 2;
    private static final int MODE_CUSTOM = 3;

    private ThemeManager tm;
    private CropCanvasView cropView;
    private TextView[] modeButtons = new TextView[4];
    private int activeMode = MODE_FULL;
    private int accent = Color.parseColor("#00E5FF");
    private Bitmap sourceBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tm = new ThemeManager(this);
        accent = tm.getAccentColor();

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(Color.parseColor("#040812"));
        getWindow().setNavigationBarColor(Color.parseColor("#040812"));

        String uriStr = getIntent().getStringExtra(EXTRA_IMAGE_URI);
        if (uriStr == null || uriStr.isEmpty()) {
            finish();
            return;
        }

        sourceBitmap = decodeSafeBitmap(Uri.parse(uriStr));
        if (sourceBitmap == null) {
            Toast.makeText(this, "Could not open image for cropping", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#040812"));

        cropView = new CropCanvasView(this, sourceBitmap, accent);
        root.addView(cropView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Top toolbar (Cancel • Title • Rotate)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), getStatusBarHeight() + dp(8), dp(12), dp(10));
        topBar.setBackgroundColor(Color.parseColor("#CC050A14"));

        TextView cancelBtn = makePill("Cancel", false);
        cancelBtn.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        topBar.addView(cancelBtn);

        TextView title = new TextView(this);
        title.setText("Crop Wallpaper");
        title.setTextColor(Color.WHITE);
        title.setTextSize(15f);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        topBar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView rotateBtn = makePill("↻ 90°", false);
        rotateBtn.setOnClickListener(v -> rotateSourceBitmap());
        topBar.addView(rotateBtn);

        root.addView(topBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Bottom control panel (Aspect / Custom Size modes + Reset + Apply)
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setPadding(dp(12), dp(10), dp(12), getNavBarHeight() + dp(14));
        bottomBar.setBackgroundColor(Color.parseColor("#DD050A14"));

        TextView hint = new TextView(this);
        hint.setText("Pinch to zoom • Drag image to position • Custom mode: drag corners");
        hint.setTextColor(Color.parseColor("#9EBCE0"));
        hint.setTextSize(11f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 0, 0, dp(8));
        bottomBar.addView(hint);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"Full Screen", "3D Parallax", "Square", "Custom"};
        for (int i = 0; i < labels.length; i++) {
            final int m = i;
            TextView b = makePill(labels[i], i == activeMode);
            b.setGravity(Gravity.CENTER);
            b.setOnClickListener(v -> {
                activeMode = m;
                styleModeButtons();
                cropView.setCropMode(m);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < labels.length - 1) lp.rightMargin = dp(6);
            modeRow.addView(b, lp);
            modeButtons[i] = b;
        }
        bottomBar.addView(modeRow);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(10), 0, 0);

        TextView resetBtn = makePill("Reset", false);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setOnClickListener(v -> cropView.resetTransform());
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rLp.rightMargin = dp(8);
        actionRow.addView(resetBtn, rLp);

        TextView applyBtn = makePill("✓ Apply Wallpaper", true);
        applyBtn.setGravity(Gravity.CENTER);
        applyBtn.setOnClickListener(v -> promptApplyCropped());
        actionRow.addView(applyBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.8f));

        bottomBar.addView(actionRow);
        root.addView(bottomBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        setContentView(root);
    }

    private void rotateSourceBitmap() {
        if (sourceBitmap == null) return;
        try {
            Matrix m = new Matrix();
            m.postRotate(90f);
            Bitmap rotated = Bitmap.createBitmap(sourceBitmap, 0, 0, sourceBitmap.getWidth(), sourceBitmap.getHeight(), m, true);
            if (rotated != sourceBitmap) sourceBitmap.recycle();
            sourceBitmap = rotated;
            cropView.setBitmap(sourceBitmap);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not rotate image", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptApplyCropped() {
        Bitmap cropped = cropView.renderCroppedBitmap();
        if (cropped == null) {
            Toast.makeText(this, "Crop failed", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File outFile = new File(getFilesDir(), "custom_wallpaper.jpg");
            File tmpFile = new File(getFilesDir(), "custom_wallpaper.tmp");
            try (FileOutputStream fos = new FileOutputStream(tmpFile)) {
                cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            }
            if (outFile.exists()) outFile.delete();
            if (!tmpFile.renameTo(outFile)) {
                throw new IllegalStateException("Save failed");
            }
            tm.setCustomWallpaperPath(outFile.getAbsolutePath());
            PerformanceEngine.get().clearCaches();

            new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("Wallpaper Ready")
                    .setMessage("Apply cropped wallpaper to Home Only, or set it as your phone's System Wallpaper too?")
                    .setPositiveButton("Home + System", (d, w) -> {
                        try {
                            WallpaperManager.getInstance(this).setBitmap(cropped);
                            Toast.makeText(this, "Home & System wallpaper updated!", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Toast.makeText(this, "Home wallpaper updated (System denied)", Toast.LENGTH_SHORT).show();
                        }
                        finishWithSuccess(outFile.getAbsolutePath());
                    })
                    .setNegativeButton("Home Only", (d, w) -> {
                        Toast.makeText(this, "Cropped wallpaper applied!", Toast.LENGTH_SHORT).show();
                        finishWithSuccess(outFile.getAbsolutePath());
                    })
                    .setOnCancelListener(d -> finishWithSuccess(outFile.getAbsolutePath()))
                    .show();
        } catch (Throwable t) {
            Toast.makeText(this, "Failed to save wallpaper: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void finishWithSuccess(String path) {
        Intent res = new Intent();
        res.putExtra(EXTRA_OUT_PATH, path);
        setResult(RESULT_OK, res);
        finish();
    }

    private void styleModeButtons() {
        for (int i = 0; i < modeButtons.length; i++) {
            boolean active = (i == activeMode);
            TextView tv = modeButtons[i];
            if (tv == null) continue;
            tv.setTextColor(active ? Color.parseColor("#040914") : Color.WHITE);
            tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(16));
            gd.setColor(active ? accent : Color.parseColor("#28FFFFFF"));
            gd.setStroke(dp(1), active ? accent : Color.parseColor("#44FFFFFF"));
            tv.setBackground(gd);
        }
    }

    private TextView makePill(String text, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11.4f);
        tv.setPadding(dp(11), dp(8), dp(11), dp(8));
        tv.setClickable(true);
        tv.setTextColor(active ? Color.parseColor("#040914") : Color.WHITE);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(16));
        gd.setColor(active ? accent : Color.parseColor("#28FFFFFF"));
        gd.setStroke(dp(1), active ? accent : Color.parseColor("#44FFFFFF"));
        tv.setBackground(gd);
        return tv;
    }

    private Bitmap decodeSafeBitmap(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int maxDim = Math.max(2048, Math.max(dm.widthPixels, dm.heightPixels) * 2);
            int sample = 1;
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) return null;

            // Respect EXIF orientation (camera photos!)
            int rot = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in != null) {
                        ExifInterface exif = new ExifInterface(in);
                        int orient = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                        if (orient == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                        else if (orient == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                        else if (orient == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
                    }
                } catch (Throwable ignored) {}
            }
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap r = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                if (r != bmp) bmp.recycle();
                bmp = r;
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    protected void onDestroy() {
        if (sourceBitmap != null && !sourceBitmap.isRecycled()) {
            sourceBitmap.recycle();
            sourceBitmap = null;
        }
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }
    private int getNavBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(16);
    }

    /** Interactive pinch-zoom + pan + draggable custom crop rectangle view. */
    private static final class CropCanvasView extends View {
        private static final int HANDLE_NONE = -1;
        private static final int HANDLE_TL = 0;
        private static final int HANDLE_TR = 1;
        private static final int HANDLE_BL = 2;
        private static final int HANDLE_BR = 3;

        private Bitmap bmp;
        private final int accent;
        private final Matrix imgMatrix = new Matrix();
        private final RectF cropRect = new RectF();
        private final Paint imgPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint maskPaint = new Paint();
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ScaleGestureDetector scaleDetector;

        private int cropMode = MODE_FULL;
        private float scale = 1f, minScale = 0.5f, transX = 0f, transY = 0f;
        private float lastX, lastY;
        private int activeHandle = HANDLE_NONE;
        private boolean isPanning = false;
        private boolean initialized = false;

        CropCanvasView(Activity ctx, Bitmap bmp, int accent) {
            super(ctx);
            this.bmp = bmp;
            this.accent = accent;
            maskPaint.setColor(Color.parseColor("#B802050C"));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(2.2f));
            borderPaint.setColor(accent);
            gridPaint.setStyle(Paint.Style.STROKE);
            gridPaint.setStrokeWidth(dp(1f));
            gridPaint.setColor(Color.argb(110, 255, 255, 255));
            handlePaint.setColor(accent);
            handlePaint.setStyle(Paint.Style.FILL);

            scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    float factor = d.getScaleFactor();
                    float next = Math.max(minScale * 0.6f, Math.min(minScale * 6f, scale * factor));
                    float realFactor = next / scale;
                    scale = next;
                    float fx = d.getFocusX();
                    float fy = d.getFocusY();
                    transX = fx - (fx - transX) * realFactor;
                    transY = fy - (fy - transY) * realFactor;
                    invalidate();
                    return true;
                }
            });
        }

        void setBitmap(Bitmap b) {
            this.bmp = b;
            resetTransform();
        }

        void setCropMode(int mode) {
            this.cropMode = mode;
            computeCropRect();
            fitImageToCrop();
            invalidate();
        }

        void resetTransform() {
            computeCropRect();
            fitImageToCrop();
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (!initialized && w > 0 && h > 0) {
                initialized = true;
                computeCropRect();
                fitImageToCrop();
            }
        }

        private void computeCropRect() {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float availTop = dp(82);
            float availBot = h - dp(150);
            float availW = w - dp(28);
            float availH = Math.max(dp(180), availBot - availTop);
            float cx = w * 0.5f;
            float cy = (availTop + availBot) * 0.5f;

            DisplayMetrics dm = getResources().getDisplayMetrics();
            float targetRatio = (float) dm.widthPixels / Math.max(1, dm.heightPixels);
            if (cropMode == MODE_PARALLAX) targetRatio *= 1.25f;
            else if (cropMode == MODE_SQUARE) targetRatio = 1.0f;
            else if (cropMode == MODE_CUSTOM) targetRatio = Math.min(1.0f, targetRatio * 1.15f);

            float rw = availW;
            float rh = rw / targetRatio;
            if (rh > availH) {
                rh = availH;
                rw = rh * targetRatio;
            }
            cropRect.set(cx - rw * 0.5f, cy - rh * 0.5f, cx + rw * 0.5f, cy + rh * 0.5f);
        }

        private void fitImageToCrop() {
            if (bmp == null || cropRect.isEmpty()) return;
            float bw = bmp.getWidth();
            float bh = bmp.getHeight();
            minScale = Math.max(cropRect.width() / bw, cropRect.height() / bh);
            scale = minScale;
            transX = cropRect.centerX() - (bw * scale) * 0.5f;
            transY = cropRect.centerY() - (bh * scale) * 0.5f;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (cropMode == MODE_CUSTOM) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        activeHandle = hitCornerHandle(ev.getX(), ev.getY());
                        if (activeHandle != HANDLE_NONE) return true;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (activeHandle != HANDLE_NONE) {
                            resizeCropRect(activeHandle, ev.getX(), ev.getY());
                            invalidate();
                            return true;
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (activeHandle != HANDLE_NONE) {
                            activeHandle = HANDLE_NONE;
                            return true;
                        }
                        break;
                }
            }

            scaleDetector.onTouchEvent(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = ev.getX();
                    lastY = ev.getY();
                    isPanning = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (isPanning && !scaleDetector.isInProgress()) {
                        transX += (ev.getX() - lastX);
                        transY += (ev.getY() - lastY);
                        lastX = ev.getX();
                        lastY = ev.getY();
                        invalidate();
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    isPanning = false;
                    break;
            }
            return true;
        }

        private int hitCornerHandle(float x, float y) {
            float hit = dp(30);
            if (Math.hypot(x - cropRect.left, y - cropRect.top) < hit) return HANDLE_TL;
            if (Math.hypot(x - cropRect.right, y - cropRect.top) < hit) return HANDLE_TR;
            if (Math.hypot(x - cropRect.left, y - cropRect.bottom) < hit) return HANDLE_BL;
            if (Math.hypot(x - cropRect.right, y - cropRect.bottom) < hit) return HANDLE_BR;
            return HANDLE_NONE;
        }

        private void resizeCropRect(int handle, float x, float y) {
            float minSz = dp(100);
            float padX = dp(14);
            float minTop = dp(82);
            float maxBot = getHeight() - dp(150);
            float cx = Math.max(padX, Math.min(getWidth() - padX, x));
            float cy = Math.max(minTop, Math.min(maxBot, y));
            if (handle == HANDLE_TL) {
                cropRect.left = Math.min(cx, cropRect.right - minSz);
                cropRect.top = Math.min(cy, cropRect.bottom - minSz);
            } else if (handle == HANDLE_TR) {
                cropRect.right = Math.max(cx, cropRect.left + minSz);
                cropRect.top = Math.min(cy, cropRect.bottom - minSz);
            } else if (handle == HANDLE_BL) {
                cropRect.left = Math.min(cx, cropRect.right - minSz);
                cropRect.bottom = Math.max(cy, cropRect.top + minSz);
            } else if (handle == HANDLE_BR) {
                cropRect.right = Math.max(cx, cropRect.left + minSz);
                cropRect.bottom = Math.max(cy, cropRect.top + minSz);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bmp == null || bmp.isRecycled()) return;
            imgMatrix.reset();
            imgMatrix.postScale(scale, scale);
            imgMatrix.postTranslate(transX, transY);
            canvas.drawBitmap(bmp, imgMatrix, imgPaint);

            // Dark scrim outside crop box
            canvas.drawRect(0, 0, getWidth(), cropRect.top, maskPaint);
            canvas.drawRect(0, cropRect.bottom, getWidth(), getHeight(), maskPaint);
            canvas.drawRect(0, cropRect.top, cropRect.left, cropRect.bottom, maskPaint);
            canvas.drawRect(cropRect.right, cropRect.top, getWidth(), cropRect.bottom, maskPaint);

            // Rule-of-thirds guides
            float thirdW = cropRect.width() / 3f;
            float thirdH = cropRect.height() / 3f;
            canvas.drawLine(cropRect.left + thirdW, cropRect.top, cropRect.left + thirdW, cropRect.bottom, gridPaint);
            canvas.drawLine(cropRect.left + thirdW * 2, cropRect.top, cropRect.left + thirdW * 2, cropRect.bottom, gridPaint);
            canvas.drawLine(cropRect.left, cropRect.top + thirdH, cropRect.right, cropRect.top + thirdH, gridPaint);
            canvas.drawLine(cropRect.left, cropRect.top + thirdH * 2, cropRect.right, cropRect.top + thirdH * 2, gridPaint);

            // Crisp border + custom corner handles
            canvas.drawRect(cropRect, borderPaint);
            if (cropMode == MODE_CUSTOM) {
                float r = dp(10);
                canvas.drawCircle(cropRect.left, cropRect.top, r, handlePaint);
                canvas.drawCircle(cropRect.right, cropRect.top, r, handlePaint);
                canvas.drawCircle(cropRect.left, cropRect.bottom, r, handlePaint);
                canvas.drawCircle(cropRect.right, cropRect.bottom, r, handlePaint);
            }
        }

        Bitmap renderCroppedBitmap() {
            if (bmp == null || bmp.isRecycled() || cropRect.isEmpty()) return null;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int outW = Math.max(540, dm.widthPixels);
            if (cropMode == MODE_PARALLAX) outW = Math.round(outW * 1.25f);
            float ratio = cropRect.height() / Math.max(1f, cropRect.width());
            int outH = Math.max(540, Math.round(outW * ratio));
            // Cap max bitmap dimension to avoid OOM
            if (outH > 2600) {
                float shrink = 2600f / outH;
                outH = 2600;
                outW = Math.round(outW * shrink);
            }
            if (outW > 2600) {
                float shrink = 2600f / outW;
                outW = 2600;
                outH = Math.round(outH * shrink);
            }

            Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(Color.BLACK);

            float sx = outW / cropRect.width();
            float sy = outH / cropRect.height();
            Matrix m = new Matrix();
            m.postScale(scale, scale);
            m.postTranslate(transX - cropRect.left, transY - cropRect.top);
            m.postScale(sx, sy);
            c.drawBitmap(bmp, m, imgPaint);
            return out;
        }

        private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    }
}
