package com.fishbowl.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.termux.R;

/**
 * Shows an update download in a notification and keeps the app working while it runs, also when it
 * is minimised. The download itself stays in {@link UpdateManager}. Main thread only.
 */
public final class UpdateService extends Service {

    private static final String TAG = "UpdateService";
    private static final String CHANNEL_PROGRESS = "pocketfin_update";
    private static final String CHANNEL_RESULT = "pocketfin_update_result";
    private static final int PROGRESS_ID = 2003;
    private static final int RESULT_ID = 2004;
    private static final String ACTION_CANCEL = "com.fishbowl.app.UPDATE_CANCEL";
    private static final long WAKE_LIMIT_MS = 60L * 60 * 1000;

    private static UpdateManager.UpdateListener watcher;
    private static UpdateService running;
    private static boolean verifying;
    private static int percent;
    private static long shownAt;

    private PowerManager.WakeLock wakeLock;

    /** Call as a download starts, while the app is on screen. */
    static void track(Context context, UpdateManager manager) {
        Context app = context.getApplicationContext();
        if (watcher != null) manager.removeListener(watcher);
        verifying = false;
        percent = 0;
        shownAt = 0;
        createChannels(app);
        notifications(app).cancel(RESULT_ID);
        watcher = new UpdateManager.UpdateListener() {
            @Override
            public void onUpdateStateChanged(UpdateManager.State state) {
                changed(app, manager, state);
            }

            @Override
            public void onDownloadProgress(long downloaded, long total) {
                progressed(app, manager, percentOf(downloaded, total));
            }
        };
        manager.addListener(watcher);
        ContextCompat.startForegroundService(app, new Intent(app, UpdateService.class));
    }

    static int percentOf(long downloaded, long total) {
        return total <= 0 ? 0 : (int) Math.max(0, Math.min(100, downloaded * 100 / total));
    }

    private static void progressed(Context context, UpdateManager manager, int next) {
        // The download reports every few kilobytes; a notification a second is plenty
        if (next == percent || SystemClock.elapsedRealtime() - shownAt < 1000) return;
        percent = next;
        show(context, manager);
    }

    private static void show(Context context, UpdateManager manager) {
        shownAt = SystemClock.elapsedRealtime();
        if (running != null) notifications(context).notify(PROGRESS_ID, progress(context, manager));
    }

    private static void changed(Context context, UpdateManager manager, UpdateManager.State state) {
        if (manager.wasCancelled() && (state == UpdateManager.State.UPDATE_AVAILABLE
                || state == UpdateManager.State.UP_TO_DATE)) {
            stopWatching(manager);
        } else if (state == UpdateManager.State.VERIFYING) {
            verifying = true;
            show(context, manager);
        } else if (state == UpdateManager.State.VERIFICATION_SUCCESSFUL) {
            finish(context, manager, "Update ready to install",
                    "Tap to install Pocketfin " + manager.getLatestVersionName());
        } else if (state == UpdateManager.State.DOWNLOAD_FAILED) {
            finish(context, manager, "Update download failed", "Tap to try again");
        } else if (state == UpdateManager.State.VERIFICATION_FAILED) {
            finish(context, manager, "Update could not be verified", "Tap to download it again");
        }
    }

    private static void finish(Context context, UpdateManager manager, String title, String text) {
        notifications(context).notify(RESULT_ID, base(context, CHANNEL_RESULT)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .build());
        stopWatching(manager);
    }

    private static void stopWatching(UpdateManager manager) {
        manager.removeListener(watcher);
        watcher = null;
        if (running != null) running.end();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createChannels(this);
        UpdateManager manager = UpdateManager.getInstance(this);
        if (intent != null && ACTION_CANCEL.equals(intent.getAction())) {
            manager.cancelDownload();
            if (running == null) stopSelf();
            return START_NOT_STICKY;
        }
        // Must go to the foreground even if the download has already ended
        try {
            startForeground(PROGRESS_ID, progress(this, manager), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not show the download notification: " + e.getMessage());
            stopSelf();
            return START_NOT_STICKY;
        }
        running = this;
        if (watcher == null) {
            end();
        } else if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager.class)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pocketfin:update");
            wakeLock.acquire(WAKE_LIMIT_MS);
        }
        return START_NOT_STICKY;
    }

    private void end() {
        running = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /** Android limits how long this kind of service may run. The download carries on without it. */
    @Override
    public void onTimeout(int startId, int fgsType) {
        end();
    }

    @Override
    public void onDestroy() {
        if (running == this) running = null;
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private static Notification progress(Context context, UpdateManager manager) {
        NotificationCompat.Builder builder = base(context, CHANNEL_PROGRESS)
                .setContentTitle(verifying ? "Checking the download"
                        : "Downloading Pocketfin " + manager.getLatestVersionName())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, percent, verifying)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        if (!verifying) {
            builder.setContentText(percent + "%");
            builder.addAction(R.drawable.ic_stop, "Cancel", PendingIntent.getService(context, 14,
                    new Intent(context, UpdateService.class).setAction(ACTION_CANCEL),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return builder.build();
    }

    private static NotificationCompat.Builder base(Context context, String channel) {
        Intent open = new Intent(context, FishbowlActivity.class)
                .putExtra(FishbowlActivity.EXTRA_SHOW_UPDATES, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification_jellyfin)
                .setContentIntent(PendingIntent.getActivity(context, 13, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static NotificationManager notifications(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static void createChannels(Context context) {
        notifications(context).createNotificationChannel(new NotificationChannel(
                CHANNEL_PROGRESS, "Update download", NotificationManager.IMPORTANCE_LOW));
        notifications(context).createNotificationChannel(new NotificationChannel(
                CHANNEL_RESULT, "Update results", NotificationManager.IMPORTANCE_DEFAULT));
    }
}
