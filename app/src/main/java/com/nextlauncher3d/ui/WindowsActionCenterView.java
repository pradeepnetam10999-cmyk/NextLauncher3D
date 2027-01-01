package com.nextlauncher3d.ui;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.notif.LauncherNotificationService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Full-featured Windows 10 Mobile Action Center drop-down panel:
 * - Pure black Metro aesthetic matching user screenshot
 * - 16 sharp-cornered tiles (4x4) with iconic Metro 3D press tilt & REAL 1-click toggles!
 * - Real Brightness Slider (WRITE_SETTINGS) + Real Media Volume Slider (AudioManager)
 * - Automatic System Navigation Bar & Status Bar WindowInsets handling
 * - Grouped real Android notifications with Expand/Collapse chevron, single X dismiss,
 *   swipe-to-dismiss, tap-to-open, app notif settings, and cascading Clear All!
 */
public class WindowsActionCenterView extends FrameLayout {
    public interface Callback {
        void onOpenAllSettings();
        void onClosed();
    }

    private static final int TILE_COUNT = 16;
    private static final int WIN_BLUE_DEFAULT = Color.parseColor("#1BA1E2");
    private static final int TILE_OFF = Color.parseColor("#1E1E1E");

    private final LinearLayout sheet;
    private final FrameLayout handleWrap;
    private final TextView timeView;
    private final TextView subStatusView;
    private final GridLayout tileGrid;
    private final View[] tileViews = new View[TILE_COUNT];
    private final TextView[] tileIcons = new TextView[TILE_COUNT];
    private final TextView[] tileLabels = new TextView[TILE_COUNT];
    private final boolean[] tileActive = new boolean[TILE_COUNT];
    private final LinearLayout slidersBox;
    private final SeekBar brightnessBar;
    private final SeekBar volumeBar;
    private final TextView collapseBtn;
    private final LinearLayout notifList;
    private final View handleBar;
    private final Set<String> expandedNotifKeys = new HashSet<>();

    private int accentColor = WIN_BLUE_DEFAULT;
    private int batteryPct = 100;
    private boolean expanded = true;
    private boolean isOpen = false;
    private boolean torchOn = false;
    private int insetTop = 0;
    private int insetBottom = 0;
    private Callback callback;
    private float dragStartY = 0f;
    private boolean draggingHandle = false;

    private final AudioManager audioManager;
    private final NotificationManager notifManager;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("M/d", Locale.getDefault());
    private final SimpleDateFormat notifTimeFmt = new SimpleDateFormat("h:mma", Locale.getDefault());

    public WindowsActionCenterView(Context context) {
        super(context);
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.notifManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        setVisibility(GONE);
        setClickable(true);
        setBackgroundColor(Color.parseColor("#000000"));

        insetTop = getStatusBarHeight();
        insetBottom = getNavBarHeight();

        sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(Color.parseColor("#000000"));
        applyInsetsPadding();

        // Status header row
        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(dp(12), dp(4), dp(12), dp(6));

        TextView signals = new TextView(context);
        signals.setText("▲  ◔  ◉  WIN SHADE");
        signals.setTextColor(Color.parseColor("#CCCCCC"));
        signals.setTextSize(10.5f);
        signals.setLetterSpacing(0.08f);
        statusRow.addView(signals, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout rightMeta = new LinearLayout(context);
        rightMeta.setOrientation(LinearLayout.VERTICAL);
        rightMeta.setGravity(Gravity.END);

        timeView = new TextView(context);
        timeView.setText("12:00");
        timeView.setTextColor(Color.WHITE);
        timeView.setTextSize(15.5f);
        timeView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        rightMeta.addView(timeView);

        subStatusView = new TextView(context);
        subStatusView.setText("100%   12/31");
        subStatusView.setTextColor(Color.parseColor("#B8B8B8"));
        subStatusView.setTextSize(10.5f);
        rightMeta.addView(subStatusView);
        statusRow.addView(rightMeta);
        sheet.addView(statusRow);

        // 4x4 Windows Metro quick tiles
        tileGrid = new GridLayout(context);
        tileGrid.setColumnCount(4);
        tileGrid.setPadding(dp(4), 0, dp(4), 0);

        String[] glyphs = {
                "📷", "✈", "((•))", "☀",
                "☾", "⚡", "◎", "▣",
                "◔", "ᛒ", "↻", "♪",
                "🔋", "◐", "▤", "⚙"
        };
        String[] labels = {
                "CAMERA", "AIRPLANE", "HOTSPOT", "AUTO BRIGHT",
                "QUIET / DND", "FLASHLIGHT", "LOCATION", "CAST",
                "WI-FI", "BLUETOOTH", "ROTATION", "SOUND MODE",
                "BATT SAVER", "DARK/DISP", "SYS SHADE", "LAUNCHER SET"
        };

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int tileW = (screenW - dp(8) - dp(16)) / 4;
        for (int i = 0; i < TILE_COUNT; i++) {
            final int idx = i;
            LinearLayout tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.TOP | Gravity.START);
            tile.setPadding(dp(7), dp(7), dp(5), dp(6));
            tile.setBackgroundColor(TILE_OFF);
            tile.setClickable(true);
            tile.setCameraDistance(1600f);

            TextView glyph = new TextView(context);
            glyph.setText(glyphs[i]);
            glyph.setTextColor(Color.WHITE);
            glyph.setTextSize(16f);
            tile.addView(glyph, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(23)));

            tile.addView(new View(context), new LinearLayout.LayoutParams(1, 0, 1f));

            TextView lbl = new TextView(context);
            lbl.setText(labels[i]);
            lbl.setTextColor(Color.WHITE);
            lbl.setTextSize(8.8f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(lbl, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            tile.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        float nx = (ev.getX() / Math.max(1f, v.getWidth())) - 0.5f;
                        float ny = (ev.getY() / Math.max(1f, v.getHeight())) - 0.5f;
                        v.animate().cancel();
                        v.animate().rotationY(nx * 14f).rotationX(-ny * 14f).scaleX(0.92f).scaleY(0.92f).setDuration(85L).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().cancel();
                        v.animate().rotationY(0f).rotationX(0f).scaleX(1f).scaleY(1f)
                                .setDuration(240L).setInterpolator(new OvershootInterpolator(1.8f)).start();
                        break;
                }
                return false;
            });
            tile.setOnClickListener(v -> onTileClicked(idx));

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = tileW;
            lp.height = dp(56);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            tileGrid.addView(tile, lp);

            tileViews[i] = tile;
            tileIcons[i] = glyph;
            tileLabels[i] = lbl;
        }
        sheet.addView(tileGrid);

        // Live Brightness & Volume Sliders
        slidersBox = new LinearLayout(context);
        slidersBox.setOrientation(LinearLayout.VERTICAL);
        slidersBox.setPadding(dp(12), dp(8), dp(12), dp(2));

        brightnessBar = makeSliderRow("☀  Brightness", 255);
        brightnessBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                if (canWriteSettings()) {
                    try {
                        Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                        Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(10, progress));
                    } catch (Exception ignored) {}
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                if (!canWriteSettings()) {
                    Toast.makeText(getContext(), "Allow 'Modify system settings' in Settings → Permissions", Toast.LENGTH_SHORT).show();
                    safeLaunch(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            android.net.Uri.parse("package:" + getContext().getPackageName())));
                }
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        int maxVol = audioManager != null ? audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        volumeBar = makeSliderRow("♪  Volume", Math.max(1, maxVol));
        volumeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && audioManager != null) {
                    try { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0); }
                    catch (Exception ignored) {}
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        sheet.addView(slidersBox);

        // Action row: CLEAR ALL   ...   COLLAPSE
        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        actionRow.setPadding(dp(12), dp(8), dp(12), dp(8));

        TextView clearAllBtn = new TextView(context);
        clearAllBtn.setText("CLEAR ALL   ✕");
        clearAllBtn.setTextColor(Color.WHITE);
        clearAllBtn.setTextSize(11f);
        clearAllBtn.setTypeface(null, Typeface.BOLD);
        clearAllBtn.setPadding(dp(6), dp(6), dp(12), dp(6));
        clearAllBtn.setClickable(true);
        clearAllBtn.setOnClickListener(v -> clearNotificationsCascade());
        actionRow.addView(clearAllBtn);

        actionRow.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));

        collapseBtn = new TextView(context);
        collapseBtn.setText("COLLAPSE   ⌃");
        collapseBtn.setTextColor(Color.WHITE);
        collapseBtn.setTextSize(11f);
        collapseBtn.setTypeface(null, Typeface.BOLD);
        collapseBtn.setPadding(dp(12), dp(6), dp(6), dp(6));
        collapseBtn.setClickable(true);
        collapseBtn.setOnClickListener(v -> toggleExpanded());
        actionRow.addView(collapseBtn);
        sheet.addView(actionRow);

        View topDivider = new View(context);
        topDivider.setBackgroundColor(Color.parseColor("#2A2A2A"));
        sheet.addView(topDivider, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1)));

        ScrollView notifScroll = new ScrollView(context);
        notifScroll.setVerticalScrollBarEnabled(false);
        notifList = new LinearLayout(context);
        notifList.setOrientation(LinearLayout.VERTICAL);
        notifList.setPadding(0, dp(4), 0, dp(18));
        notifScroll.addView(notifList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        sheet.addView(notifScroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Windows grab handle bar (respects system navigation bar inset!)
        handleWrap = new FrameLayout(context);
        handleWrap.setPadding(0, dp(10), 0, dp(12));
        handleBar = new View(context);
        handleBar.setBackgroundColor(accentColor);
        handleWrap.addView(handleBar, new LayoutParams(dp(48), dp(4), Gravity.CENTER));
        handleWrap.setOnTouchListener((v, ev) -> handleCloseDrag(ev));
        handleWrap.setOnClickListener(v -> close());
        sheet.addView(handleWrap, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        addView(sheet, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refreshTileStates();
    }

    private SeekBar makeSliderRow(String label, int max) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#D8D8D8"));
        tv.setTextSize(10.5f);
        row.addView(tv, new LinearLayout.LayoutParams(dp(86), LayoutParams.WRAP_CONTENT));

        SeekBar sb = new SeekBar(getContext());
        sb.setMax(max);
        row.addView(sb, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        slidersBox.addView(row, lp);
        return sb;
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
            insetTop = Math.max(getStatusBarHeight(), sys.top);
            insetBottom = sys.bottom;
        } else {
            insetTop = Math.max(getStatusBarHeight(), insets.getSystemWindowInsetTop());
            insetBottom = insets.getSystemWindowInsetBottom();
        }
        applyInsetsPadding();
        return super.onApplyWindowInsets(insets);
    }

    private void applyInsetsPadding() {
        sheet.setPadding(0, insetTop + dp(2), 0, Math.max(dp(6), insetBottom));
    }

    public void setCallback(Callback cb) { this.callback = cb; }

    public void applyTheme(int accent) {
        this.accentColor = accent;
        handleBar.setBackgroundColor(accentColor);
        refreshTileStates();
    }

    public void setBatteryPct(int pct) {
        this.batteryPct = pct;
        updateClockStatus();
    }

    public boolean isOpen() { return isOpen; }

    public void updateClockStatus() {
        Date now = new Date();
        timeView.setText(timeFmt.format(now));
        subStatusView.setText(batteryPct + "%   " + dateFmt.format(now));
    }

    public void beginPullDrag() {
        if (isOpen) return;
        updateClockStatus();
        refreshTileStates();
        refreshNotifications(false);
        setVisibility(VISIBLE);
        int h = Math.max(getResources().getDisplayMetrics().heightPixels, getHeight());
        sheet.setTranslationY(-h);
        setAlpha(1f);
    }

    public void updatePullDrag(float dy) {
        int h = Math.max(getResources().getDisplayMetrics().heightPixels, getHeight());
        float ty = Math.min(0f, -h + Math.max(0f, dy));
        sheet.setTranslationY(ty);
        float frac = 1f + ty / h;
        getBackground().setAlpha((int) (Math.max(0f, Math.min(1f, frac)) * 255));
    }

    public void endPullDrag(float dy, float velocityY) {
        int h = Math.max(getResources().getDisplayMetrics().heightPixels, getHeight());
        if (dy > h * 0.18f || velocityY > 850f) open();
        else close();
    }

    public void open() {
        isOpen = true;
        updateClockStatus();
        refreshTileStates();
        refreshNotifications(true);
        setVisibility(VISIBLE);
        setAlpha(1f);
        getBackground().setAlpha(255);
        sheet.animate().cancel();
        sheet.animate().translationY(0f).setDuration(380L).setInterpolator(new DecelerateInterpolator(2.2f)).start();

        int count = expanded ? TILE_COUNT : 4;
        for (int i = 0; i < count; i++) {
            View tv = tileViews[i];
            tv.setAlpha(0.25f);
            tv.setTranslationY(-dp(10));
            tv.animate().alpha(1f).translationY(0f).setStartDelay(i * 15L).setDuration(250L)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    public void close() {
        isOpen = false;
        int h = Math.max(getResources().getDisplayMetrics().heightPixels, getHeight());
        sheet.animate().cancel();
        sheet.animate().translationY(-h).setDuration(320L).setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (!isOpen) setVisibility(GONE);
                    if (callback != null) callback.onClosed();
                }).start();
    }

    private boolean handleCloseDrag(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragStartY = ev.getRawY();
                draggingHandle = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!draggingHandle) return false;
                float dy = ev.getRawY() - dragStartY;
                if (dy < 0) sheet.setTranslationY(dy);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float delta = ev.getRawY() - dragStartY;
                draggingHandle = false;
                if (delta < -dp(56)) close();
                else sheet.animate().translationY(0f).setDuration(220L).start();
                return true;
        }
        return false;
    }

    private void toggleExpanded() {
        expanded = !expanded;
        collapseBtn.setText(expanded ? "COLLAPSE   ⌃" : "EXPAND   ⌄");
        slidersBox.setVisibility(expanded ? VISIBLE : GONE);
        for (int i = 4; i < TILE_COUNT; i++) {
            final View v = tileViews[i];
            v.animate().cancel();
            if (expanded) {
                v.setVisibility(VISIBLE);
                v.setAlpha(0f);
                v.setRotationX(-45f);
                v.animate().alpha(1f).rotationX(0f).setStartDelay((i - 4) * 18L).setDuration(240L).start();
            } else {
                v.animate().alpha(0f).rotationX(-35f).setDuration(160L).withEndAction(() -> v.setVisibility(GONE)).start();
            }
        }
    }

    private boolean canWriteSettings() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(getContext());
    }

    private void refreshTileStates() {
        tileActive[0] = true; // Camera accent
        try {
            int autoBright = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
            tileActive[3] = (autoBright == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
            int curB = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            brightnessBar.setProgress(curB);
        } catch (Exception ignored) {}
        if (audioManager != null) {
            try {
                volumeBar.setProgress(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
                int rm = audioManager.getRingerMode();
                tileActive[11] = (rm != AudioManager.RINGER_MODE_SILENT);
                tileLabels[11].setText(rm == AudioManager.RINGER_MODE_NORMAL ? "SOUND"
                        : (rm == AudioManager.RINGER_MODE_VIBRATE ? "VIBRATE" : "SILENT"));
            } catch (Exception ignored) {}
        }
        if (notifManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                int f = notifManager.getCurrentInterruptionFilter();
                tileActive[4] = (f != NotificationManager.INTERRUPTION_FILTER_ALL);
            } catch (Exception ignored) {}
        }
        tileActive[5] = torchOn;
        try {
            WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            tileActive[8] = wm != null && wm.isWifiEnabled();
        } catch (Exception ignored) {}
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            tileActive[9] = ba != null && ba.isEnabled();
        } catch (Exception ignored) {}
        try {
            tileActive[10] = Settings.System.getInt(getContext().getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1) == 0;
        } catch (Exception ignored) {}
        try {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            tileActive[12] = pm != null && pm.isPowerSaveMode();
        } catch (Exception ignored) {}
        tileActive[15] = true; // Launcher Settings

        for (int i = 0; i < TILE_COUNT; i++) {
            tileViews[i].setBackgroundColor(tileActive[i] ? accentColor : TILE_OFF);
            int fg = tileActive[i] ? Color.WHITE : Color.parseColor("#E6E6E6");
            tileIcons[i].setTextColor(fg);
            tileLabels[i].setTextColor(fg);
        }
    }

    private void onTileClicked(int idx) {
        try {
            switch (idx) {
                case 0: safeLaunch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); close(); break;
                case 1: safeLaunch(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); break;
                case 2: safeLaunch(new Intent(Settings.ACTION_WIRELESS_SETTINGS)); break;
                case 3: // Real 1-click Auto Brightness toggle!
                    if (canWriteSettings()) {
                        int cur = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                        int next = (cur == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC)
                                ? Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                : Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
                        Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, next);
                        refreshTileStates();
                    } else {
                        safeLaunch(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                android.net.Uri.parse("package:" + getContext().getPackageName())));
                    }
                    break;
                case 4: // Real 1-click Do Not Disturb toggle!
                    if (notifManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                            && notifManager.isNotificationPolicyAccessGranted()) {
                        int cur = notifManager.getCurrentInterruptionFilter();
                        notifManager.setInterruptionFilter(cur == NotificationManager.INTERRUPTION_FILTER_ALL
                                ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                                : NotificationManager.INTERRUPTION_FILTER_ALL);
                        refreshTileStates();
                    } else {
                        safeLaunch(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    }
                    break;
                case 5: toggleTorch(); break;
                case 6: safeLaunch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); break;
                case 7: safeLaunch(new Intent(Settings.ACTION_CAST_SETTINGS)); break;
                case 8: // Real 1-click Wi-Fi toggle (Android 9-) / floating Internet Panel (Android 10+)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                        if (wm != null) { wm.setWifiEnabled(!wm.isWifiEnabled()); postDelayed(this::refreshTileStates, 350L); }
                    } else {
                        safeLaunch(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
                    }
                    break;
                case 9: // Real 1-click Bluetooth toggle (Android 12-) / settings (13+)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
                        if (ba != null) {
                            if (ba.isEnabled()) ba.disable(); else ba.enable();
                            postDelayed(this::refreshTileStates, 400L);
                            break;
                        }
                    }
                    safeLaunch(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                    break;
                case 10: // Real 1-click Rotation Lock toggle!
                    if (canWriteSettings()) {
                        int cur = Settings.System.getInt(getContext().getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1);
                        Settings.System.putInt(getContext().getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, cur == 0 ? 1 : 0);
                        refreshTileStates();
                    } else {
                        safeLaunch(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                android.net.Uri.parse("package:" + getContext().getPackageName())));
                    }
                    break;
                case 11: // Real 1-click Sound -> Vibrate -> Silent cycle!
                    if (audioManager != null) {
                        int cur = audioManager.getRingerMode();
                        int next = (cur == AudioManager.RINGER_MODE_NORMAL) ? AudioManager.RINGER_MODE_VIBRATE
                                : (cur == AudioManager.RINGER_MODE_VIBRATE ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL);
                        try { audioManager.setRingerMode(next); }
                        catch (SecurityException e) { safeLaunch(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
                        refreshTileStates();
                    }
                    break;
                case 12: safeLaunch(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)); break;
                case 13: safeLaunch(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
                case 14: safeLaunch(new Intent(Settings.ACTION_SETTINGS)); break;
                case 15: close(); if (callback != null) callback.onOpenAllSettings(); break;
            }
        } catch (Exception e) {
            Toast.makeText(getContext(), "Option unavailable on this device", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    refreshTileStates();
                    return;
                }
            }
            Toast.makeText(getContext(), "No flashlight found", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(getContext(), "Flashlight unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void safeLaunch(Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { getContext().startActivity(intent); }
        catch (Exception e) {
            try { getContext().startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Exception ignored) {}
        }
    }

    public void refreshNotifications(boolean animateItems) {
        notifList.removeAllViews();

        if (!LauncherNotificationService.isConnected()) {
            LinearLayout banner = new LinearLayout(getContext());
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setBackgroundColor(Color.parseColor("#141414"));
            banner.setPadding(dp(16), dp(14), dp(16), dp(14));
            banner.setClickable(true);

            TextView t = new TextView(getContext());
            t.setText("Enable Live Windows Notifications");
            t.setTextColor(accentColor);
            t.setTextSize(14.5f);
            t.setTypeface(null, Typeface.BOLD);
            banner.addView(t);

            TextView s = new TextView(getContext());
            s.setText("Tap here to grant Notification Access so live WhatsApp, SMS, Gmail & app notifications show here grouped by app.");
            s.setTextColor(Color.parseColor("#C8C8C8"));
            s.setTextSize(12f);
            s.setPadding(0, dp(5), 0, 0);
            banner.addView(s);

            banner.setOnClickListener(v -> safeLaunch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            bLp.setMargins(dp(12), dp(10), dp(12), dp(8));
            notifList.addView(banner, bLp);
            return;
        }

        Map<String, List<LauncherNotificationService.NotifItem>> grouped =
                LauncherNotificationService.getGroupedNotifications(getContext().getPackageManager());

        if (grouped.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText("No new notifications");
            empty.setTextColor(Color.parseColor("#888888"));
            empty.setTextSize(15f);
            empty.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(36), dp(16), dp(20));
            notifList.addView(empty);
            return;
        }

        int idx = 0;
        for (Map.Entry<String, List<LauncherNotificationService.NotifItem>> entry : grouped.entrySet()) {
            String appPkg = entry.getValue().isEmpty() ? "" : entry.getValue().get(0).packageName;
            TextView groupHdr = new TextView(getContext());
            groupHdr.setText(entry.getKey());
            groupHdr.setTextColor(Color.WHITE);
            groupHdr.setTextSize(20f);
            groupHdr.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            groupHdr.setPadding(dp(12), dp(12), dp(12), dp(5));
            groupHdr.setOnLongClickListener(v -> {
                if (!appPkg.isEmpty()) {
                    Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, appPkg);
                    safeLaunch(i);
                }
                return true;
            });
            notifList.addView(groupHdr);

            View sep = new View(getContext());
            sep.setBackgroundColor(Color.parseColor("#2A2A2A"));
            notifList.addView(sep, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1)));

            for (LauncherNotificationService.NotifItem item : entry.getValue()) {
                boolean isExp = expandedNotifKeys.contains(item.key);
                LinearLayout card = new LinearLayout(getContext());
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(12), dp(10), dp(10), dp(10));
                card.setBackgroundColor(Color.parseColor("#0D0D0D"));
                card.setClickable(true);

                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                // Prefer rich largeIcon (avatar / thumbnail) with appIcon fallback
                ImageView iv = new ImageView(getContext());
                if (item.largeIcon != null) {
                    iv.setImageBitmap(item.largeIcon);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                } else if (item.appIcon != null) {
                    iv.setImageDrawable(item.appIcon);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                }
                android.graphics.drawable.GradientDrawable iconClip = new android.graphics.drawable.GradientDrawable();
                iconClip.setCornerRadius(dp(8));
                iconClip.setColor(Color.parseColor("#1A1A1A"));
                iv.setBackground(iconClip);
                iv.setClipToOutline(true);
                if (item.largeIcon != null || item.appIcon != null) {
                    LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(40), dp(40));
                    iLp.rightMargin = dp(11);
                    row.addView(iv, iLp);
                }

                LinearLayout textCol = new LinearLayout(getContext());
                textCol.setOrientation(LinearLayout.VERTICAL);

                TextView t = new TextView(getContext());
                t.setText(item.title);
                t.setTextColor(Color.WHITE);
                t.setTextSize(13.8f);
                t.setTypeface(null, Typeface.BOLD);
                t.setSingleLine(!isExp);
                t.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(t);

                if (!item.subText.isEmpty()) {
                    TextView sub = new TextView(getContext());
                    sub.setText(item.subText);
                    sub.setTextColor(accentColor);
                    sub.setTextSize(10.5f);
                    sub.setSingleLine(true);
                    sub.setEllipsize(TextUtils.TruncateAt.END);
                    textCol.addView(sub);
                }

                String displayBody = (!item.bigText.isEmpty()) ? item.bigText : item.text;
                if (!displayBody.isEmpty()) {
                    TextView msg = new TextView(getContext());
                    msg.setText(displayBody);
                    msg.setTextColor(Color.parseColor("#CCCCCC"));
                    msg.setTextSize(12.2f);
                    msg.setMaxLines(isExp ? 12 : 2);
                    msg.setEllipsize(TextUtils.TruncateAt.END);
                    msg.setPadding(0, dp(2), 0, 0);
                    textCol.addView(msg);
                }
                row.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

                LinearLayout rightCol = new LinearLayout(getContext());
                rightCol.setOrientation(LinearLayout.VERTICAL);
                rightCol.setGravity(Gravity.END);

                TextView ts = new TextView(getContext());
                ts.setText(notifTimeFmt.format(new Date(item.postTime)).toLowerCase(Locale.getDefault()));
                ts.setTextColor(Color.parseColor("#AEAEAE"));
                ts.setTextSize(10.5f);
                rightCol.addView(ts);

                LinearLayout ctrlRow = new LinearLayout(getContext());
                ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
                TextView expBtn = new TextView(getContext());
                expBtn.setText(isExp ? "⌃" : "⌄");
                expBtn.setTextColor(accentColor);
                expBtn.setTextSize(16f);
                expBtn.setPadding(dp(10), dp(4), dp(8), dp(4));
                expBtn.setClickable(true);
                expBtn.setOnClickListener(v -> {
                    if (expandedNotifKeys.contains(item.key)) expandedNotifKeys.remove(item.key);
                    else expandedNotifKeys.add(item.key);
                    refreshNotifications(false);
                });
                ctrlRow.addView(expBtn);

                if (item.clearable) {
                    TextView disBtn = new TextView(getContext());
                    disBtn.setText("✕");
                    disBtn.setTextColor(Color.parseColor("#B0B0B0"));
                    disBtn.setTextSize(12.5f);
                    disBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
                    disBtn.setClickable(true);
                    disBtn.setOnClickListener(v -> card.animate().translationX(getWidth()).alpha(0f).setDuration(220L)
                            .withEndAction(() -> LauncherNotificationService.dismiss(item.key)).start());
                    ctrlRow.addView(disBtn);
                }
                rightCol.addView(ctrlRow);
                row.addView(rightCol);
                card.addView(row);

                // Wide media / photo / screenshot preview (BigPictureStyle)
                if (item.bigPicture != null) {
                    ImageView pic = new ImageView(getContext());
                    pic.setImageBitmap(item.bigPicture);
                    pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    android.graphics.drawable.GradientDrawable picBg = new android.graphics.drawable.GradientDrawable();
                    picBg.setCornerRadius(dp(10));
                    picBg.setColor(Color.parseColor("#181818"));
                    pic.setBackground(picBg);
                    pic.setClipToOutline(true);
                    LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                            LayoutParams.MATCH_PARENT, isExp ? dp(200) : dp(116));
                    pLp.topMargin = dp(8);
                    card.addView(pic, pLp);
                }

                // Notification action buttons (e.g. Mark Read / Open / Reply)
                if (isExp && item.actions != null && item.actions.length > 0) {
                    LinearLayout actRow = new LinearLayout(getContext());
                    actRow.setOrientation(LinearLayout.HORIZONTAL);
                    actRow.setPadding(0, dp(8), 0, 0);
                    int actLimit = Math.min(item.actions.length, 3);
                    for (int ai = 0; ai < actLimit; ai++) {
                        final android.app.Notification.Action action = item.actions[ai];
                        if (action == null || TextUtils.isEmpty(action.title)) continue;
                        TextView aBtn = new TextView(getContext());
                        aBtn.setText(action.title.toString().toUpperCase(Locale.getDefault()));
                        aBtn.setTextColor(accentColor);
                        aBtn.setTextSize(10.5f);
                        aBtn.setTypeface(null, Typeface.BOLD);
                        aBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
                        aBtn.setBackgroundColor(Color.parseColor("#1E1E1E"));
                        aBtn.setClickable(true);
                        aBtn.setOnClickListener(v -> {
                            sendPendingIntentSafely(action.actionIntent, item.packageName);
                        });
                        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                        aLp.rightMargin = dp(6);
                        actRow.addView(aBtn, aLp);
                    }
                    card.addView(actRow);
                }

                card.setOnClickListener(v -> openNotificationSource(item));

                if (animateItems) {
                    card.setAlpha(0f);
                    card.setTranslationX(-dp(24));
                    card.animate().alpha(1f).translationX(0f).setStartDelay(Math.min(idx * 30L, 260L))
                            .setDuration(260L).setInterpolator(new DecelerateInterpolator()).start();
                }
                notifList.addView(card);

                View line = new View(getContext());
                line.setBackgroundColor(Color.parseColor("#1D1D1D"));
                notifList.addView(line, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1)));
                idx++;
            }
        }
    }

    private void openNotificationSource(LauncherNotificationService.NotifItem item) {
        if (item == null) return;
        sendPendingIntentSafely(item.contentIntent, item.packageName);
    }

    private void sendPendingIntentSafely(android.app.PendingIntent pi, String fallbackPkg) {
        boolean launched = false;
        if (pi != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    android.app.ActivityOptions opts = android.app.ActivityOptions.makeBasic();
                    opts.setPendingIntentBackgroundActivityStartMode(
                            android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    pi.send(getContext(), 0, null, null, null, null, opts.toBundle());
                } else {
                    pi.send();
                }
                launched = true;
            } catch (Throwable ignored) {}
        }
        if (!launched && fallbackPkg != null && !fallbackPkg.isEmpty()) {
            try {
                Intent launch = getContext().getPackageManager().getLaunchIntentForPackage(fallbackPkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(launch);
                    launched = true;
                }
            } catch (Throwable ignored) {}
        }
        if (launched) {
            close();
        } else {
            Toast.makeText(getContext(), "Unable to open notification source", Toast.LENGTH_SHORT).show();
        }
    }

    private void clearNotificationsCascade() {
        List<View> children = new ArrayList<>();
        for (int i = 0; i < notifList.getChildCount(); i++) children.add(notifList.getChildAt(i));
        for (int i = 0; i < children.size(); i++) {
            children.get(i).animate().translationX(getWidth()).alpha(0f)
                    .setStartDelay(Math.min(i * 20L, 200L)).setDuration(220L).start();
        }
        postDelayed(() -> {
            LauncherNotificationService.clearAll();
            refreshNotifications(false);
        }, 300L);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }

    private int getNavBarHeight() {
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(16);
    }
}
