package com.nextlauncher3d;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

/**
 * Trampoline entry Activity matching the exact pattern from Next Launcher 3D's
 * {@code MainActivity.smali}. Fires {@code ACTION_MAIN} + {@code CATEGORY_HOME} scoped
 * to this package, falling back to an explicit component launch if needed, then finishes.
 */
public class MainActivity extends Activity {
    private static final String TAG = "NextLauncher3D.Main";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = new Intent();
        intent.setAction(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        intent.addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        try {
            intent.setPackage(getPackageName());
            startActivity(intent);
        } catch (Throwable t) {
            Log.i(TAG, "Fallback explicit launch SDK Version: " + Build.VERSION.SDK_INT, t);
            try {
                ComponentName cn = new ComponentName(getApplicationContext(), LauncherActivity.class);
                intent.setComponent(cn);
                startActivity(intent);
            } catch (Throwable ignored) {
                // Ignore if already launching
            }
        } finally {
            finish();
        }
    }
}
