package com.nextlauncher3d.ui;

import android.animation.ValueAnimator;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.nextlauncher3d.notif.LauncherNotificationService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Windows 10 Mobile Action Center drop-down notification & quick settings shade
 * modeled directly after the user's reference screenshot:
 * - Pure black Metro layout with crisp status bar (battery %, clock, date)
 * - 4x3 sharp-cornered quick action tiles with iconic Metro 3D press tilt!
 * - Smooth Expand/Collapse toggle (1 row <-> 3 rows)
 * - Clear All cascade animation + swipe-to-dismiss real grouped notifications
 * - Interactive finger-tracking drag pull-down & push-up close!
 */
public class WindowsActionCenterView extends FrameLayout {
    public interface Callback {
        void onOpenAllSettings();
        void onClosed();
    }

    private static final int WIN_BLUE_DEFAULT = Color.parseColor("#1BA1E2");
    private static final int TILE_OFF = Color.parseColor("#1F1F1F");

    private final LinearLayout sheet;
    private final TextView statusIcons;
    private final TextView timeView;
    private final TextView subStatusView;
    private final GridLayout tileGrid;
    private final View[] tileViews = new View[12];
    private final TextView[] tileIcons = new TextView[12];
    private final TextView[] tileLabels = new TextView[12];
    private final boolean[] tileActive = new boolean[12];
    private final TextView collapseBtn;
    private final TextView clearAllBtn;
    private final LinearLayout notifList;
    private final ScrollView notifScroll;
    private final View handleBar;

    private int accentColor = WIN_BLUE_DEFAULT;
    private int batteryPct = 100;
    private boolean expanded = true;
    private boolean isOpen = false;
    private boolean torchOn = false;
    private Callback callback;
    private float dragStartY = 0f;
    private boolean draggingHandle = false;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("M/d", Locale.getDefault());
    private final SimpleDateFormat notifTimeFmt = new SimpleDateFormat("h:mma", Locale.getDefault());

    public WindowsActionCenterView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(true);
        setBackgroundColor(Color.parseColor("#000000"));

        sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(Color.parseColor("#000000"));
        sheet.setPadding(0, getStatusBarHeight() + dp(4), 0, 0);

        // Top Windows status header (signals + battery % + clock + date)
        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(dp(12), dp(2), dp(12), dp(8));

        statusIcons = new TextView(context);
        statusIcons.setText("▲  ◔  ◉");
        statusIcons.setTextColor(Color.WHITE);
        statusIcons.setTextSize(11.5f);
        statusRow.addView(statusIcons, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout rightMeta = new LinearLayout(context);
        rightMeta.setOrientation(LinearLayout.VERTICAL);
        rightMeta.setGravity(Gravity.END);

        timeView = new TextView(context);
        timeView.setText("12:00");
        timeView.setTextColor(Color.WHITE);
        timeView.setTextSize(15f);
        timeView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        rightMeta.addView(timeView);

        subStatusView = new TextView(context);
        subStatusView.setText("100%   12/31");
        subStatusView.setTextColor(Color.parseColor("#B8B8B8"));
        subStatusView.setTextSize(10.5f);
        rightMeta.addView(subStatusView);
        statusRow.addView(rightMeta);
        sheet.addView(statusRow);

        // 4x3 Sharp-Cornered Windows Metro Action Tiles
        tileGrid = new GridLayout(context);
        tileGrid.setColumnCount(4);
        tileGrid.setPadding(dp(4), 0, dp(4), 0);

        String[] glyphs = {"📷", "✈", "((•))", "☀", "☾", "⚡", "◎", "▣", "◔", "ᛒ", "↻", "⚙"};
        String[] labels = {
                "CAMERA", "AIRPLANE MODE", "HOTSPOT", "BRIGHTNESS",
                "QUIET HOURS", "FLASHLIGHT", "LOCATION", "CAST SCREEN",
                "WI-FI", "BLUETOOTH", "ROTATION LOCK", "ALL SETTINGS"
        };

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int tileW = (screenW - dp(8) - dp(16)) / 4;
        for (int i = 0; i < 12; i++) {
            final int idx = i;
            LinearLayout tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.TOP | Gravity.START);
            tile.setPadding(dp(8), dp(8), dp(6), dp(7));
            tile.setBackgroundColor(TILE_OFF);
            tile.setClickable(true);
            tile.setCameraDistance(1600f);

            TextView glyph = new TextView(context);
            glyph.setText(glyphs[i]);
            glyph.setTextColor(Color.WHITE);
            glyph.setTextSize(17f);
            tile.addView(glyph, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(26)));

            View spacer = new View(context);
            tile.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

            TextView lbl = new TextView(context);
            lbl.setText(labels[i]);
            lbl.setTextColor(Color.WHITE);
            lbl.setTextSize(9.2f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            lbl.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
            tile.addView(lbl, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            // Iconic Windows Phone Metro 3D PlaneProjection Tilt on touch!
            tile.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        float nx = (ev.getX() / Math.max(1f, v.getWidth())) - 0.5f;
                        float ny = (ev.getY() / Math.max(1f, v.getHeight())) - 0.5f;
                        v.animate().cancel();
                        v.animate()
                                .rotationY(nx * 14f)
                                .rotationX(-ny * 14f)
                                .scaleX(0.93f)
                                .scaleY(0.93f)
                                .setDuration(90L)
                                .start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().cancel();
                        v.animate()
                                .rotationY(0f)
                                .rotationX(0f)
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(240L)
                                .setInterpolator(new OvershootInterpolator(1.8f))
                                .start();
                        break;
                }
                return false;
            });

            tile.setOnClickListener(v -> onTileClicked(idx));

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = tileW;
            lp.height = dp(64);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            tileGrid.addView(tile, lp);

            tileViews[i] = tile;
            tileIcons[i] = glyph;
            tileLabels[i] = lbl;
        }
        sheet.addView(tileGrid);

        // Action strip: CLEAR ALL X   ...   COLLAPSE ^
        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        actionRow.setPadding(dp(12), dp(12), dp(12), dp(10));

        clearAllBtn = new TextView(context);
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

        // Grouped real notifications list
        notifScroll = new ScrollView(context);
        notifScroll.setVerticalScrollBarEnabled(false);
        notifList = new LinearLayout(context);
        notifList.setOrientation(LinearLayout.VERTICAL);
        notifList.setPadding(0, dp(4), 0, dp(24));
        notifScroll.addView(notifList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        sheet.addView(notifScroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // Windows-style bottom accent grab handle (drag UP to close!)
        FrameLayout handleWrap = new FrameLayout(context);
        handleWrap.setPadding(0, dp(10), 0, dp(14));
        handleBar = new View(context);
        handleBar.setBackgroundColor(accentColor);
        handleWrap.addView(handleBar, new LayoutParams(dp(44), dp(4), Gravity.CENTER));
        handleWrap.setOnTouchListener((v, ev) -> handleCloseDrag(ev));
        handleWrap.setOnClickListener(v -> close());
        sheet.addView(handleWrap, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        addView(sheet, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refreshTileStates();
    }

    public void setCallback(Callback cb) { this.callback = cb; }

    public void applyTheme(int accent) {
        // Keep iconic crisp Windows cyan unless user picks a different bold theme color
        this.accentColor = accent;
        if (handleBar != null) handleBar.setBackgroundColor(accentColor);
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

    /** Interactive drag while user swipes DOWN on Home Screen! */
    public void beginPullDrag() {
        if (isOpen) return;
        updateClockStatus();
        refreshTileStates();
        refreshNotifications(false);
        setVisibility(VISIBLE);
        int h = Math.max(1, getHeight());
        sheet.setTranslationY(-h);
        setAlpha(1f);
    }

    public void updatePullDrag(float dy) {
        int h = Math.max(1, getHeight());
        float ty = Math.min(0f, -h + Math.max(0f, dy));
        sheet.setTranslationY(ty);
        float frac = 1f + ty / h;
        getBackground().setAlpha((int) (Math.max(0f, Math.min(1f, frac)) * 255));
    }

    public void endPullDrag(float dy, float velocityY) {
        int h = Math.max(1, getHeight());
        if (dy > h * 0.20f || velocityY > 900f) {
            open();
        } else {
            close();
        }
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
        sheet.animate()
                .translationY(0f)
                .setDuration(380L)
                .setInterpolator(new DecelerateInterpolator(2.2f))
                .start();

        // Subtle Windows staggered tile cascade
        int count = expanded ? 12 : 4;
        for (int i = 0; i < count; i++) {
            View tv = tileViews[i];
            tv.setAlpha(0.25f);
            tv.setTranslationY(-dp(12));
            tv.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 18L)
                    .setDuration(260L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    public void close() {
        isOpen = false;
        int h = Math.max(getResources().getDisplayMetrics().heightPixels, getHeight());
        sheet.animate().cancel();
        sheet.animate()
                .translationY(-h)
                .setDuration(320L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (!isOpen) setVisibility(GONE);
                    if (callback != null) callback.onClosed();
                })
                .start();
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
                if (delta < -dp(60)) close();
                else sheet.animate().translationY(0f).setDuration(220L).start();
                return true;
        }
        return false;
    }

    private void toggleExpanded() {
        expanded = !expanded;
        collapseBtn.setText(expanded ? "COLLAPSE   ⌃" : "EXPAND   ⌄");
        for (int i = 4; i < 12; i++) {
            final View v = tileViews[i];
            v.animate().cancel();
            if (expanded) {
                v.setVisibility(VISIBLE);
                v.setAlpha(0f);
                v.setRotationX(-45f);
                v.animate().alpha(1f).rotationX(0f)
                        .setStartDelay((i - 4) * 24L)
                        .setDuration(260L)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            } else {
                v.animate().alpha(0f).rotationX(-35f).setDuration(180L)
                        .withEndAction(() -> v.setVisibility(GONE)).start();
            }
        }
    }

    private void refreshTileStates() {
        // Read live Wi-Fi / Bluetooth states safely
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
        tileActive[0] = true; // Camera tile always highlighted like screenshot!
        tileActive[5] = torchOn;
        tileActive[11] = true; // All Settings highlighted like screenshot!

        for (int i = 0; i < 12; i++) {
            tileViews[i].setBackgroundColor(tileActive[i] ? accentColor : TILE_OFF);
            int fg = tileActive[i] ? Color.WHITE : Color.parseColor("#EAEAEA");
            tileIcons[i].setTextColor(fg);
            tileLabels[i].setTextColor(fg);
        }
    }

    private void onTileClicked(int idx) {
        try {
            switch (idx) {
                case 0: // Camera
                    safeLaunch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
                    close();
                    break;
                case 1: // Airplane mode
                    safeLaunch(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS));
                    break;
                case 2: // Hotspot
                    safeLaunch(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
                    break;
                case 3: // Brightness
                    safeLaunch(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                    break;
                case 4: // Quiet Hours / DND
                    safeLaunch(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    break;
                case 5: // Real Flashlight Torch!
                    toggleTorch();
                    break;
                case 6: // Location
                    safeLaunch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    break;
                case 7: // Cast Screen
                    safeLaunch(new Intent(Settings.ACTION_CAST_SETTINGS));
                    break;
                case 8: // Wi-Fi
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        safeLaunch(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
                    } else {
                        safeLaunch(new Intent(Settings.ACTION_WIFI_SETTINGS));
                    }
                    break;
                case 9: // Bluetooth
                    safeLaunch(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                    break;
                case 10: // Rotation Lock
                    safeLaunch(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                    break;
                case 11: // All Settings -> opens Launcher Settings!
                    close();
                    if (callback != null) callback.onOpenAllSettings();
                    break;
            }
        } catch (Exception e) {
            Toast.makeText(getContext(), "Setting unavailable on this device", Toast.LENGTH_SHORT).show();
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
            // Prompt user cleanly to enable real Notification Access
            LinearLayout banner = new LinearLayout(getContext());
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setBackgroundColor(Color.parseColor("#141414"));
            banner.setPadding(dp(16), dp(16), dp(16), dp(16));
            banner.setClickable(true);

            TextView t = new TextView(getContext());
            t.setText("Enable Live Windows Notifications");
            t.setTextColor(accentColor);
            t.setTextSize(15f);
            t.setTypeface(null, Typeface.BOLD);
            banner.addView(t);

            TextView s = new TextView(getContext());
            s.setText("Tap here to allow Notification Access so real WhatsApp, SMS, Gmail & app notifications appear right here in Windows 10 Mobile style.");
            s.setTextColor(Color.parseColor("#C8C8C8"));
            s.setTextSize(12.2f);
            s.setPadding(0, dp(6), 0, 0);
            banner.addView(s);

            banner.setOnClickListener(v -> safeLaunch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            bLp.setMargins(dp(12), dp(12), dp(12), dp(8));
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
            empty.setPadding(dp(16), dp(48), dp(16), dp(24));
            notifList.addView(empty);
            return;
        }

        int idx = 0;
        for (Map.Entry<String, List<LauncherNotificationService.NotifItem>> entry : grouped.entrySet()) {
            // Iconic large light Windows app header (like "Facebook", "Outlook")
            TextView groupHdr = new TextView(getContext());
            groupHdr.setText(entry.getKey());
            groupHdr.setTextColor(Color.WHITE);
            groupHdr.setTextSize(21f);
            groupHdr.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            groupHdr.setPadding(dp(12), dp(14), dp(12), dp(6));
            notifList.addView(groupHdr);

            View sep = new View(getContext());
            sep.setBackgroundColor(Color.parseColor("#2A2A2A"));
            notifList.addView(sep, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1)));

            for (LauncherNotificationService.NotifItem item : entry.getValue()) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(12), dp(12), dp(12));
                row.setBackgroundColor(Color.parseColor("#0A0A0A"));
                row.setClickable(true);

                if (item.appIcon != null) {
                    ImageView iv = new ImageView(getContext());
                    iv.setImageDrawable(item.appIcon);
                    LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                    iLp.rightMargin = dp(12);
                    row.addView(iv, iLp);
                }

                LinearLayout textCol = new LinearLayout(getContext());
                textCol.setOrientation(LinearLayout.VERTICAL);

                TextView t = new TextView(getContext());
                t.setText(item.title);
                t.setTextColor(Color.WHITE);
                t.setTextSize(14f);
                t.setTypeface(null, Typeface.BOLD);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(t);

                if (!item.text.isEmpty()) {
                    TextView msg = new TextView(getContext());
                    msg.setText(item.text);
                    msg.setTextColor(Color.parseColor("#BDBDBD"));
                    msg.setTextSize(12.5f);
                    msg.setMaxLines(2);
                    msg.setEllipsize(TextUtils.TruncateAt.END);
                    textCol.addView(msg);
                }
                row.addView(textCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

                TextView ts = new TextView(getContext());
                ts.setText(notifTimeFmt.format(new Date(item.postTime)).toLowerCase(Locale.getDefault()));
                ts.setTextColor(Color.parseColor("#B0B0B0"));
                ts.setTextSize(11f);
                ts.setPadding(dp(8), 0, 0, 0);
                row.addView(ts);

                row.setOnClickListener(v -> {
                    if (item.contentIntent != null) {
                        try { item.contentIntent.send(); close(); }
                        catch (Exception ignored) {}
                    }
                });
                row.setOnLongClickListener(v -> {
                    if (item.clearable) {
                        v.animate().translationX(getWidth()).alpha(0f).setDuration(240L)
                                .withEndAction(() -> LauncherNotificationService.dismiss(item.key)).start();
                    }
                    return true;
                });

                if (animateItems) {
                    row.setAlpha(0f);
                    row.setTranslationX(-dp(28));
                    row.animate().alpha(1f).translationX(0f)
                            .setStartDelay(Math.min(idx * 35L, 280L))
                            .setDuration(280L)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                }
                notifList.addView(row);

                View itemLine = new View(getContext());
                itemLine.setBackgroundColor(Color.parseColor("#1D1D1D"));
                notifList.addView(itemLine, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(1)));
                idx++;
            }
        }
    }

    private void clearNotificationsCascade() {
        List<View> children = new ArrayList<>();
        for (int i = 0; i < notifList.getChildCount(); i++) children.add(notifList.getChildAt(i));
        for (int i = 0; i < children.size(); i++) {
            final View c = children.get(i);
            c.animate().translationX(getWidth()).alpha(0f)
                    .setStartDelay(Math.min(i * 22L, 220L))
                    .setDuration(240L)
                    .start();
        }
        postDelayed(() -> {
            LauncherNotificationService.clearAll();
            refreshNotifications(false);
        }, 320L);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private int getStatusBarHeight() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : dp(24);
    }
}
