package com.nextlauncher3d.ui;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fast, crash-proof glassmorphic Widget Picker overlay:
 * - Opens instantly (no synchronous blocking on AppWidgetManager!)
 * - Live mini previews for Built-in Next Launcher 3D Widgets
 * - Background-loaded downsampled previewImage bitmaps + safe offscreen RemoteViews
 *   previewLayout snapshots (API 31+) + clean grid-wireframe icon fallback for system widgets
 * - Built-in live Search filter
 */
public class WidgetPickerOverlayView extends FrameLayout {
    public static final String BUILTIN_CLOCK = "builtin_clock";
    public static final String BUILTIN_RAM = "builtin_ram";
    public static final String BUILTIN_QUICK = "builtin_quick";

    public interface Listener {
        void onBuiltInSelected(String type);
        void onSystemWidgetSelected(AppWidgetProviderInfo info);
    }

    private static final class LoadedWidget {
        final AppWidgetProviderInfo info;
        final String label;
        final String pkg;
        final String searchKey;
        final int cols;
        final int rows;
        final Bitmap iconBmp;
        final Bitmap previewBmp;

        LoadedWidget(AppWidgetProviderInfo info, String label, String pkg,
                     int cols, int rows, Bitmap iconBmp, Bitmap previewBmp) {
            this.info = info;
            this.label = label;
            this.pkg = pkg;
            this.searchKey = (label + " " + pkg).toLowerCase(Locale.getDefault());
            this.cols = cols;
            this.rows = rows;
            this.iconBmp = iconBmp;
            this.previewBmp = previewBmp;
        }
    }

    private final LinearLayout panel;
    private final LinearLayout list;
    private final ScrollView scroll;
    private final TextView titleView;
    private final EditText searchInput;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger loadGen = new AtomicInteger(0);
    private ExecutorService executor;

    private final List<LoadedWidget> cachedSystemWidgets = new ArrayList<>();
    private String currentQuery = "";
    private Listener listener;
    private int accent = Color.parseColor("#00E5FF");
    private boolean isLoadingProviders = false;

    public WidgetPickerOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#BD020610"));
        setVisibility(GONE);
        setAlpha(0f);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(14), dp(14), dp(14));
        panel.setClickable(true);

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setText("ADD WIDGET");
        titleView.setTextSize(16f);
        titleView.setLetterSpacing(0.10f);
        titleView.setTypeface(null, Typeface.BOLD);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕ Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12.5f);
        closeBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(v -> close());
        header.addView(closeBtn);
        panel.addView(header);

        // Search input
        searchInput = new EditText(context);
        searchInput.setHint("Search widgets…");
        searchInput.setHintTextColor(Color.parseColor("#7FA0C4"));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(13f);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(Color.parseColor("#5516243B"));
        sBg.setCornerRadius(dp(12));
        sBg.setStroke(dp(1), Color.parseColor("#33FFFFFF"));
        searchInput.setBackground(sBg);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(8);
        sLp.bottomMargin = dp(4);
        panel.addView(searchInput, sLp);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                currentQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                renderAll();
            }
        });

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(6), 0, dp(8));
        scroll.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        int maxListH = (int) (getResources().getDisplayMetrics().heightPixels * 0.64f);
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, maxListH));

        int panelW = Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(372));
        LayoutParams pLp = new LayoutParams(panelW, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        addView(panel, pLp);

        applyTheme(accent);
    }

    public void setListener(Listener l) { this.listener = l; }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        titleView.setTextColor(accentColor);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F50B1526"), Color.parseColor("#F5050A14")});
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.argb(180, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public void open() {
        // Resize cleanly to current screen metrics in case orientation/size changed
        int maxListH = (int) (getResources().getDisplayMetrics().heightPixels * 0.64f);
        LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) scroll.getLayoutParams();
        if (slp != null && slp.height != maxListH) {
            slp.height = maxListH;
            scroll.setLayoutParams(slp);
        }
        int panelW = Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(372));
        LayoutParams plp = (LayoutParams) panel.getLayoutParams();
        if (plp != null && plp.width != panelW) {
            plp.width = panelW;
            panel.setLayoutParams(plp);
        }

        currentQuery = "";
        searchInput.setText("");
        cachedSystemWidgets.clear();
        isLoadingProviders = true;

        // 1. Show overlay IMMEDIATELY — never block UI thread before making picker visible!
        applyTheme(accent);
        renderAll();
        bringToFront();
        animate().cancel();
        panel.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        panel.setScaleX(0.88f);
        panel.setScaleY(0.88f);
        panel.setAlpha(0f);
        animate().alpha(1f).setDuration(190L).start();
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(260L).setInterpolator(new OvershootInterpolator(0.85f)).start();

        // 2. Load installed system/app widgets & previews asynchronously
        loadSystemWidgetsAsync();
    }

    private void ensureExecutor() {
        if (executor == null || executor.isShutdown()) {
            executor = Executors.newSingleThreadExecutor();
        }
    }

    private void loadSystemWidgetsAsync() {
        ensureExecutor();
        final int gen = loadGen.incrementAndGet();
        final Context appCtx = getContext().getApplicationContext();
        final int densityDpi = getResources().getDisplayMetrics().densityDpi;
        final int previewMaxW = dp(320);
        final int previewMaxH = dp(120);
        final int iconMax = dp(36);

        executor.execute(() -> {
            List<LoadedWidget> results = new ArrayList<>();
            String errorMsg = null;
            try {
                AppWidgetManager awm = AppWidgetManager.getInstance(appCtx);
                PackageManager pm = appCtx.getPackageManager();
                List<AppWidgetProviderInfo> providers = awm != null ? awm.getInstalledProviders() : null;
                if (providers != null && !providers.isEmpty()) {
                    List<AppWidgetProviderInfo> safeList = new ArrayList<>();
                    for (AppWidgetProviderInfo info : providers) {
                        if (info != null && info.provider != null) safeList.add(info);
                    }
                    Collections.sort(safeList, Comparator.comparing(p -> {
                        try {
                            CharSequence lbl = p.loadLabel(pm);
                            return lbl == null ? "" : lbl.toString().toLowerCase(Locale.getDefault());
                        } catch (Throwable t) {
                            return "";
                        }
                    }));

                    for (AppWidgetProviderInfo info : safeList) {
                        if (loadGen.get() != gen) return;
                        String pkg = info.provider.getPackageName();
                        String name;
                        try {
                            CharSequence lbl = info.loadLabel(pm);
                            name = TextUtils.isEmpty(lbl) ? info.provider.getShortClassName() : lbl.toString();
                        } catch (Throwable t) {
                            name = info.provider.getShortClassName();
                        }
                        int cols = Math.max(1, Math.min(5, (Math.max(0, info.minWidth) + 30) / 70));
                        int rows = Math.max(1, Math.min(5, (Math.max(0, info.minHeight) + 30) / 70));

                        Bitmap iconBmp = null;
                        try {
                            Drawable ic = info.loadIcon(appCtx, densityDpi);
                            if (ic == null) ic = pm.getApplicationIcon(pkg);
                            iconBmp = drawableToBitmap(ic, iconMax, iconMax);
                        } catch (Throwable ignored) {}

                        Bitmap previewBmp = null;
                        try {
                            Drawable prev = info.loadPreviewImage(appCtx, densityDpi);
                            if (prev != null) {
                                previewBmp = drawableToBitmap(prev, previewMaxW, previewMaxH);
                            }
                        } catch (Throwable ignored) {}

                        results.add(new LoadedWidget(info, name, pkg, cols, rows, iconBmp, previewBmp));
                    }
                }
            } catch (Throwable t) {
                errorMsg = t.getClass().getSimpleName();
            }

            final String finalErr = errorMsg;
            mainHandler.post(() -> {
                if (loadGen.get() != gen) return;
                isLoadingProviders = false;
                cachedSystemWidgets.clear();
                cachedSystemWidgets.addAll(results);

                // Try safe offscreen RemoteViews snapshots for Android 12+ widgets that lack previewImage
                // (limit to first 20 without preview so picker stays instant and low-RAM)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    int attempted = 0;
                    for (int i = 0; i < cachedSystemWidgets.size() && attempted < 20; i++) {
                        LoadedWidget lw = cachedSystemWidgets.get(i);
                        if (lw.previewBmp == null && lw.info.previewLayout != 0) {
                            attempted++;
                            Bitmap snap = renderPreviewLayoutSnapshot(lw.info, previewMaxW, previewMaxH);
                            if (snap != null) {
                                cachedSystemWidgets.set(i, new LoadedWidget(
                                        lw.info, lw.label, lw.pkg, lw.cols, lw.rows, lw.iconBmp, snap));
                            }
                        }
                    }
                }

                renderAll();
                if (finalErr != null && cachedSystemWidgets.isEmpty()) {
                    addHint("Unable to read system widgets (" + finalErr + "). Built-in widgets remain available.");
                }
            });
        });
    }

    /**
     * Safely renders an Android 12+ widget's previewLayout offscreen into a static Bitmap
     * so a third-party widget layout can NEVER crash onMeasure/onDraw of the picker.
     */
    private Bitmap renderPreviewLayoutSnapshot(AppWidgetProviderInfo info, int targetW, int targetH) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || info.previewLayout == 0) return null;
        try {
            FrameLayout host = new FrameLayout(getContext());
            RemoteViews rv = new RemoteViews(info.provider.getPackageName(), info.previewLayout);
            View applied = rv.apply(getContext(), host);
            if (applied == null) return null;
            int wSpec = MeasureSpec.makeMeasureSpec(targetW, MeasureSpec.EXACTLY);
            int hSpec = MeasureSpec.makeMeasureSpec(targetH, MeasureSpec.EXACTLY);
            applied.measure(wSpec, hSpec);
            int w = Math.max(1, Math.min(targetW, applied.getMeasuredWidth()));
            int h = Math.max(1, Math.min(targetH, applied.getMeasuredHeight()));
            applied.layout(0, 0, w, h);
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            applied.draw(canvas);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void renderAll() {
        list.removeAllViews();
        String q = currentQuery;

        // 1. Built-in widgets with live visual previews
        boolean matchClock = q.isEmpty() || "orbital clock hud time date battery".contains(q);
        boolean matchRam = q.isEmpty() || "live ram storage memory monitor clean".contains(q);
        boolean matchQuick = q.isEmpty() || "quick system controls wifi flashlight search settings".contains(q);

        if (matchClock || matchRam || matchQuick) {
            addSection("NEXT LAUNCHER 3D WIDGETS");
            if (matchClock) {
                View preview = null;
                try {
                    ClockWidgetView cw = new ClockWidgetView(getContext());
                    cw.applyTheme(accent, Color.parseColor("#2979FF"));
                    cw.setBatteryState(88, false);
                    cw.setTicking(false);
                    preview = cw;
                } catch (Throwable ignored) {}
                addCard("Orbital Clock HUD", "4×2  •  3D clock, date & live battery ring", null, preview, null, dp(104), 4, 2,
                        () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_CLOCK); close(); });
            }
            if (matchRam) {
                View preview = null;
                try { preview = BuiltInWidgets.createRamWidget(getContext(), accent); } catch (Throwable ignored) {}
                addCard("Live RAM & Storage Monitor", "4×1  •  Real device memory & quick clean", null, preview, null, dp(76), 4, 1,
                        () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_RAM); close(); });
            }
            if (matchQuick) {
                View preview = null;
                try { preview = BuiltInWidgets.createQuickControlsWidget(getContext(), accent, () -> {}, () -> {}); } catch (Throwable ignored) {}
                addCard("Quick System Controls", "4×1  •  Wi-Fi, Flashlight, Search & Settings", null, preview, null, dp(72), 4, 1,
                        () -> { if (listener != null) listener.onBuiltInSelected(BUILTIN_QUICK); close(); });
            }
        }

        // 2. Installed Android system & app widgets
        addSection("PHONE & APP WIDGETS");
        if (isLoadingProviders) {
            LinearLayout loadRow = new LinearLayout(getContext());
            loadRow.setOrientation(LinearLayout.HORIZONTAL);
            loadRow.setGravity(Gravity.CENTER_VERTICAL);
            loadRow.setPadding(dp(8), dp(14), dp(8), dp(14));
            ProgressBar pb = new ProgressBar(getContext());
            loadRow.addView(pb, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView tv = new TextView(getContext());
            tv.setText("Loading phone widgets & previews…");
            tv.setTextColor(Color.parseColor("#9CC0E2"));
            tv.setTextSize(12f);
            tv.setPadding(dp(10), 0, 0, 0);
            loadRow.addView(tv);
            list.addView(loadRow);
            return;
        }

        int shown = 0;
        for (LoadedWidget lw : cachedSystemWidgets) {
            if (!q.isEmpty() && !lw.searchKey.contains(q)) continue;
            shown++;
            String sub = lw.cols + "×" + lw.rows + "  •  " + lw.pkg;
            View previewView = null;
            if (lw.previewBmp != null) {
                ImageView iv = new ImageView(getContext());
                iv.setImageBitmap(lw.previewBmp);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setPadding(dp(6), dp(6), dp(6), dp(6));
                previewView = iv;
            }
            addCard(lw.label, sub, lw.iconBmp, previewView, lw.iconBmp, dp(96), lw.cols, lw.rows, () -> {
                if (listener != null) listener.onSystemWidgetSelected(lw.info);
                close();
            });
        }
        if (shown == 0) {
            addHint(q.isEmpty()
                    ? "No third-party widgets found on this device."
                    : "No widgets matching \"" + q + "\".");
        }
    }

    public void close() {
        loadGen.incrementAndGet();
        hideKeyboard();
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(170L).start();
        panel.animate().scaleX(0.88f).scaleY(0.88f).alpha(0f)
                .setDuration(200L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        } catch (Throwable ignored) {}
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private void addSection(String title) {
        TextView tv = new TextView(getContext());
        tv.setText(title);
        tv.setTextColor(accent);
        tv.setTextSize(10.8f);
        tv.setLetterSpacing(0.08f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(4), dp(12), dp(4), dp(6));
        list.addView(tv);
    }

    private void addHint(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#88A8C8"));
        tv.setTextSize(12f);
        tv.setPadding(dp(8), dp(10), dp(8), dp(10));
        list.addView(tv);
    }

    private void addCard(String title, String subtitle, Bitmap headerIcon,
                         View previewView, Bitmap fallbackIcon, int previewHeightPx,
                         int cols, int rows, Runnable onClick) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setClickable(true);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#88122036"));
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), Color.argb(105, Color.red(accent), Color.green(accent), Color.blue(accent)));
        card.setBackground(gd);

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        if (headerIcon != null) {
            ImageView iv = new ImageView(getContext());
            iv.setImageBitmap(headerIcon);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(26), dp(26));
            iLp.rightMargin = dp(9);
            top.addView(iv, iLp);
        }

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13f);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(t);

        TextView s = new TextView(getContext());
        s.setText(subtitle);
        s.setTextColor(Color.parseColor("#95B2CE"));
        s.setTextSize(10.2f);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(s);
        top.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView add = new TextView(getContext());
        add.setText("+ ADD");
        add.setTextColor(accent);
        add.setTextSize(11.5f);
        add.setTypeface(null, Typeface.BOLD);
        add.setPadding(dp(8), dp(4), dp(4), dp(4));
        top.addView(add);
        card.addView(top);

        // Preview container (always non-interactive so tapping anywhere adds the widget!)
        FrameLayout previewBox = new FrameLayout(getContext()) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                return true;
            }
        };
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(Color.parseColor("#66050B16"));
        pBg.setCornerRadius(dp(12));
        pBg.setStroke(dp(1), Color.parseColor("#24FFFFFF"));
        previewBox.setBackground(pBg);
        previewBox.setClipChildren(true);

        if (previewView != null) {
            previewView.setClickable(false);
            previewView.setFocusable(false);
            previewBox.addView(previewView, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        } else {
            // Styled grid-wireframe preview card when provider has no previewImage / previewLayout
            LinearLayout wire = new LinearLayout(getContext());
            wire.setOrientation(LinearLayout.VERTICAL);
            wire.setGravity(Gravity.CENTER);
            wire.setPadding(dp(12), dp(8), dp(12), dp(8));

            LinearLayout badge = new LinearLayout(getContext());
            badge.setOrientation(LinearLayout.HORIZONTAL);
            badge.setGravity(Gravity.CENTER);
            badge.setPadding(dp(12), dp(8), dp(12), dp(8));
            GradientDrawable bBg = new GradientDrawable();
            bBg.setColor(Color.parseColor("#44142847"));
            bBg.setCornerRadius(dp(14));
            bBg.setStroke(dp(1), Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
            badge.setBackground(bBg);

            if (fallbackIcon != null) {
                ImageView ic = new ImageView(getContext());
                ic.setImageBitmap(fallbackIcon);
                LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                icLp.rightMargin = dp(10);
                badge.addView(ic, icLp);
            }

            LinearLayout meta = new LinearLayout(getContext());
            meta.setOrientation(LinearLayout.VERTICAL);
            TextView wName = new TextView(getContext());
            wName.setText(title);
            wName.setTextColor(Color.WHITE);
            wName.setTextSize(12f);
            wName.setTypeface(null, Typeface.BOLD);
            wName.setSingleLine(true);
            wName.setEllipsize(TextUtils.TruncateAt.END);
            meta.addView(wName);

            TextView wSize = new TextView(getContext());
            wSize.setText(cols + " × " + rows + " widget  •  Tap to add");
            wSize.setTextColor(accent);
            wSize.setTextSize(10f);
            meta.addView(wSize);
            badge.addView(meta);

            wire.addView(badge, new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            previewBox.addView(wire, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }

        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, previewHeightPx);
        pLp.topMargin = dp(8);
        card.addView(previewBox, pLp);

        card.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        list.addView(card, lp);
    }

    private static Bitmap drawableToBitmap(Drawable d, int maxW, int maxH) {
        if (d == null) return null;
        try {
            if (d instanceof BitmapDrawable) {
                Bitmap src = ((BitmapDrawable) d).getBitmap();
                if (src != null && !src.isRecycled()) {
                    return scaleBitmap(src, maxW, maxH);
                }
            }
            int iw = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : maxW;
            int ih = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : maxH;
            float ratio = Math.min(1f, Math.min((float) maxW / iw, (float) maxH / ih));
            int w = Math.max(1, Math.round(iw * ratio));
            int h = Math.max(1, Math.round(ih * ratio));
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, w, h);
            d.draw(c);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap scaleBitmap(Bitmap src, int maxW, int maxH) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxW && h <= maxH) return src;
        float ratio = Math.min((float) maxW / w, (float) maxH / h);
        int nw = Math.max(1, Math.round(w * ratio));
        int nh = Math.max(1, Math.round(h * ratio));
        try {
            return Bitmap.createScaledBitmap(src, nw, nh, true);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        loadGen.incrementAndGet();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onDetachedFromWindow();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
