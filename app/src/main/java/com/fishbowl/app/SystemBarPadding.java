package com.fishbowl.app;

import android.app.Activity;
import android.app.Application;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * From targetSdk 35 Android draws every screen behind the status and navigation bars. The screens
 * here were not laid out for that, so their content is padded by the size of the bars.
 */
final class SystemBarPadding implements Application.ActivityLifecycleCallbacks {
    @Override
    public void onActivityStarted(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return;
        // The main screen places its own content around the bars, so its theme reaches behind them
        if (activity instanceof FishbowlActivity || activity instanceof JellyfinStorageActivity
                || activity instanceof com.fishbowl.app.importer.MovieImportActivity) return;
        View content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        content.setBackgroundColor(Color.BLACK);
        WindowCompat.getInsetsController(activity.getWindow(), content).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(activity.getWindow(), content).setAppearanceLightNavigationBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(content);
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
