package com.nextlauncher3d.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.nextlauncher3d.R;
import com.nextlauncher3d.theme.ThemeManager;

/**
 * Low-latency futuristic UI Sound FX engine backed by {@link SoundPool}.
 */
public class SoundFXManager {
    private final SoundPool pool;
    private final ThemeManager themeManager;

    private final int sfxTap;
    private final int sfxPickup;
    private final int sfxDrop;
    private final int sfxJelly;
    private final int sfxDrawer;
    private final int sfxDelete;
    private final int sfxSwipe;

    public SoundFXManager(Context context, ThemeManager themeManager) {
        this.themeManager = themeManager;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        this.pool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build();

        sfxTap = pool.load(context, R.raw.sfx_tap, 1);
        sfxPickup = pool.load(context, R.raw.sfx_pickup, 1);
        sfxDrop = pool.load(context, R.raw.sfx_drop, 1);
        sfxJelly = pool.load(context, R.raw.sfx_jelly, 1);
        sfxDrawer = pool.load(context, R.raw.sfx_drawer, 1);
        sfxDelete = pool.load(context, R.raw.sfx_delete, 1);
        sfxSwipe = pool.load(context, R.raw.sfx_swipe, 1);
    }

    private void play(int id, float volume, float rate) {
        if (themeManager.isSoundEnabled() && id != 0) {
            pool.play(id, volume, volume, 1, 0, rate);
        }
    }

    public void playTap() { play(sfxTap, 0.55f, 1.0f); }
    public void playPickup() { play(sfxPickup, 0.6f, 1.0f); }
    public void playDrop() { play(sfxDrop, 0.55f, 1.0f); }
    public void playJelly() { play(sfxJelly, 0.6f, 1.0f); }
    public void playDrawer() { play(sfxDrawer, 0.5f, 1.0f); }
    public void playDelete() { play(sfxDelete, 0.6f, 1.0f); }
    public void playSwipe() { play(sfxSwipe, 0.35f, 1.0f); }

    public void release() {
        pool.release();
    }
}
