package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextlauncher3d.model.LauncherItem;

/**
 * Fluid origin-expanding Folder Overlay: expands smoothly straight out of the exact
 * tapped folder icon (x, y) and collapses smoothly back into that exact folder icon!
 */
public class FolderOverlayView extends FrameLayout {
    public interface FolderListener {
        void onAppClick(LauncherItem item, IconView view);
        void onRemoveFromFolder(LauncherItem folder, LauncherItem child);
        void onFolderRenamed(LauncherItem folder, String newName);
    }

    private final LinearLayout panel;
    private final EditText titleEdit;
    private final GridLayout grid;
    private final Rect originRect = new Rect();
    private LauncherItem currentFolder;
    private FolderListener listener;

    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#2979FF");
    private int iconShape = 0;

    public FolderOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#9902060E"));
        setVisibility(GONE);
        setAlpha(0f);
        setOnClickListener(v -> close());

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        panel.setPadding(pad, dp(16), pad, pad);
        panel.setClickable(true);

        titleEdit = new EditText(context);
        titleEdit.setTextColor(accentColor);
        titleEdit.setTextSize(18.5f);
        titleEdit.setSingleLine(true);
        titleEdit.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titleEdit.setGravity(Gravity.CENTER);
        titleEdit.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams tParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tParams.bottomMargin = dp(10);
        panel.addView(titleEdit, tParams);

        grid = new GridLayout(context);
        grid.setColumnCount(3);
        panel.addView(grid, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView hint = new TextView(context);
        hint.setText("Tap title to rename  •  Long-press icon to pull out");
        hint.setTextColor(Color.parseColor("#88C0D8F0"));
        hint.setTextSize(10.5f);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hLp.topMargin = dp(10);
        panel.addView(hint, hLp);

        LayoutParams pParams = new LayoutParams(dp(304), LayoutParams.WRAP_CONTENT);
        pParams.gravity = Gravity.CENTER;
        addView(panel, pParams);
    }

    public void applyTheme(int accent, int secondary, int shape) {
        this.accentColor = accent;
        this.secondaryColor = secondary;
        this.iconShape = shape;
        titleEdit.setTextColor(accent);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F20A1526"), Color.parseColor("#F2050B16")});
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public void setFolderListener(FolderListener listener) { this.listener = listener; }

    public void open(LauncherItem folder, Rect srcRect) {
        this.currentFolder = folder;
        if (srcRect != null && !srcRect.isEmpty()) originRect.set(srcRect);
        else originRect.setEmpty();

        titleEdit.setText(folder.title);
        grid.removeAllViews();

        for (int i = 0; i < folder.children.size(); i++) {
            final LauncherItem child = folder.children.get(i);
            IconView iconView = new IconView(getContext(), child, true, iconShape, accentColor, secondaryColor);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(86);
            lp.height = dp(94);
            lp.setMargins(dp(1), dp(4), dp(1), dp(4));
            iconView.setOnClickListener(v -> {
                if (listener != null) listener.onAppClick(child, iconView);
                close();
            });
            iconView.setOnLongClickListener(v -> {
                if (listener != null && currentFolder != null) {
                    listener.onRemoveFromFolder(currentFolder, child);
                    if (currentFolder.children.isEmpty()) close();
                    else open(currentFolder, originRect);
                }
                return true;
            });
            grid.addView(iconView, lp);
            iconView.playElasticPop(i * 30);
        }

        float dx = 0f, dy = 0f;
        if (!originRect.isEmpty() && getWidth() > 0 && getHeight() > 0) {
            dx = originRect.exactCenterX() - getWidth() * 0.5f;
            dy = originRect.exactCenterY() - getHeight() * 0.5f;
        }

        animate().cancel();
        panel.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        panel.setTranslationX(dx);
        panel.setTranslationY(dy);
        panel.setScaleX(0.22f);
        panel.setScaleY(0.22f);
        panel.setAlpha(0.2f);

        animate().alpha(1f).setDuration(300L).start();
        panel.animate()
                .translationX(0f).translationY(0f)
                .scaleX(1f).scaleY(1f)
                .alpha(1f)
                .setDuration(420L)
                .setInterpolator(new OvershootInterpolator(0.95f))
                .start();
    }

    public void close() {
        if (getVisibility() != VISIBLE) return;
        if (currentFolder != null && listener != null) {
            String newTitle = titleEdit.getText() == null ? "" : titleEdit.getText().toString().trim();
            if (!newTitle.isEmpty() && !newTitle.equals(currentFolder.title)) {
                currentFolder.title = newTitle;
                listener.onFolderRenamed(currentFolder, newTitle);
            }
        }
        float dx = 0f, dy = 0f;
        if (!originRect.isEmpty() && getWidth() > 0 && getHeight() > 0) {
            dx = originRect.exactCenterX() - getWidth() * 0.5f;
            dy = originRect.exactCenterY() - getHeight() * 0.5f;
        }

        animate().cancel();
        panel.animate().cancel();
        animate().alpha(0f).setDuration(280L).start();
        panel.animate()
                .translationX(dx).translationY(dy)
                .scaleX(0.18f).scaleY(0.18f)
                .alpha(0f)
                .setDuration(320L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    setVisibility(GONE);
                    panel.setTranslationX(0f);
                    panel.setTranslationY(0f);
                    currentFolder = null;
                }).start();
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
