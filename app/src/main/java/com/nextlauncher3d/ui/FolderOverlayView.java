package com.nextlauncher3d.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.Animation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextlauncher3d.animations.ClickIconAnim;
import com.nextlauncher3d.animations.JellyShakeAnimation;
import com.nextlauncher3d.animations.QuickInOutAnimation;
import com.nextlauncher3d.model.LauncherItem;

/**
 * Glassmorphic 3D Folder popup driven by {@link QuickInOutAnimation}.
 * Supports inline folder renaming and active theme colors/icon shapes!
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
    private LauncherItem currentFolder;
    private FolderListener listener;

    private int accentColor = Color.parseColor("#00E5FF");
    private int secondaryColor = Color.parseColor("#2979FF");
    private int iconShape = 0;

    public FolderOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#9902060E"));
        setVisibility(GONE);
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
        hint.setTextColor(Color.parseColor("#77C0D8F0"));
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
                new int[]{Color.parseColor("#EC0A1526"), Color.parseColor("#EC050B16")});
        bg.setCornerRadius(dp(26));
        bg.setStroke(Math.max(2, dp(1)), Color.argb(170, Color.red(accent), Color.green(accent), Color.blue(accent)));
        panel.setBackground(bg);
    }

    public void setFolderListener(FolderListener listener) {
        this.listener = listener;
    }

    public void open(LauncherItem folder) {
        this.currentFolder = folder;
        titleEdit.setText(folder.title);
        grid.removeAllViews();

        for (LauncherItem child : folder.children) {
            IconView iconView = new IconView(getContext(), child, true, iconShape, accentColor, secondaryColor);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(86);
            lp.height = dp(94);
            lp.setMargins(dp(1), dp(4), dp(1), dp(4));
            iconView.setOnClickListener(v -> {
                iconView.playJellyShake(JellyShakeAnimation.MODE_ALL_FOUR_CORNERS);
                iconView.startAnimation(new ClickIconAnim(iconView));
                postDelayed(() -> {
                    close();
                    if (listener != null) listener.onAppClick(child, iconView);
                }, 160L);
            });
            iconView.setOnLongClickListener(v -> {
                if (listener != null && currentFolder != null) {
                    listener.onRemoveFromFolder(currentFolder, child);
                    if (currentFolder.children.isEmpty()) close();
                    else open(currentFolder);
                }
                return true;
            });
            grid.addView(iconView, lp);
        }

        setVisibility(VISIBLE);
        setAlpha(1f);
        panel.setAlpha(1f);
        panel.startAnimation(new QuickInOutAnimation(panel, true, 250L));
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
        QuickInOutAnimation out = new QuickInOutAnimation(panel, false, 220L);
        out.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                panel.clearAnimation();
                setVisibility(GONE);
                currentFolder = null;
            }
        });
        panel.startAnimation(out);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
