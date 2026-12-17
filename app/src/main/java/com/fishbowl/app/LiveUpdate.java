package com.fishbowl.app;

import androidx.core.app.NotificationCompat;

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

    /** Samsung's One UI shows Live Updates only for apps on its own list, whatever Android allows. */
    public static boolean limitedByMaker(String manufacturer) {
        return "samsung".equalsIgnoreCase(manufacturer);
    }

    static int clamp(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    /** A job with a known share done, such as an import. */
    static void applyProgress(NotificationCompat.Builder builder, int percent) {
        builder.setStyle(new NotificationCompat.ProgressStyle()
                .setProgressSegments(Collections.singletonList(new NotificationCompat.ProgressStyle.Segment(100)))
                .setProgress(clamp(percent)));
        builder.setShortCriticalText(clamp(percent) + "%");
        builder.setRequestPromotedOngoing(true);
    }

    static void apply(NotificationCompat.Builder builder, boolean initializing, boolean running, int percent) {
        if (initializing) {
            builder.setStyle(new NotificationCompat.ProgressStyle()
                    .setProgressSegments(Collections.singletonList(new NotificationCompat.ProgressStyle.Segment(100)))
                    .setProgress(clamp(percent)));
        }
        builder.setShortCriticalText(chipText(initializing, running, percent));
        builder.setRequestPromotedOngoing(true);
    }
}
