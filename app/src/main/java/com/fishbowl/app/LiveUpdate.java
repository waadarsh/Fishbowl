package com.fishbowl.app;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.RequiresApi;

import java.util.Collections;

/**
 * Turns the server notification into an Android Live Update, which the system can show as a status
 * bar chip and on the lock screen. Android 15 and older keep the ordinary notification.
 */
public final class LiveUpdate {

    private LiveUpdate() {}

    /** Whether to ask for promotion. An error is not something to follow, and a swipe is respected. */
    static boolean wanted(int sdk, boolean failed, boolean dismissed) {
        return sdk >= 36 && !failed && !dismissed;
    }

    /** The few characters in the status bar chip. Android shows them whole only when very short. */
    static String chipText(boolean initializing, boolean running, int percent) {
        if (running) return "Online";
        if (initializing) return clamp(percent) + "%";
        return "Wait";
    }

    static int clamp(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    @RequiresApi(36)
    @SuppressLint("InlinedApi") // the extra is only a string; Android 16.0 ignores it
    static Notification promote(Context context, Notification notification, boolean initializing,
                                boolean running, int percent) {
        Notification.Builder builder = Notification.Builder.recoverBuilder(context, notification);
        if (initializing) {
            builder.setStyle(new Notification.ProgressStyle()
                    .setProgressSegments(Collections.singletonList(new Notification.ProgressStyle.Segment(100)))
                    .setProgress(clamp(percent)));
        }
        builder.setShortCriticalText(chipText(initializing, running, percent));
        // Set as an extra: the method of the same name only arrived in Android 16's second release.
        Bundle extras = new Bundle();
        extras.putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true);
        builder.addExtras(extras);
        return builder.build();
    }
}
