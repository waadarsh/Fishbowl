package com.fishbowl.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.fishbowl.app.importer.BatchImport;
import com.fishbowl.app.importer.MovieImportActivity;
import com.termux.R;

/**
 * Shows an import's progress in a notification and keeps the app working while it runs, also when
 * it is minimised. The import itself stays in {@link BatchImport}. Main thread only.
 */
public final class ImportService extends Service {

    private static final String TAG = "ImportService";
    private static final String CHANNEL_PROGRESS = "pocketfin_import";
    private static final String CHANNEL_RESULT = "pocketfin_import_result";
    private static final int PROGRESS_ID = 2001;
    private static final int RESULT_ID = 2002;
    private static final String ACTION_CANCEL = "com.fishbowl.app.IMPORT_CANCEL";
    private static final String ACTION_DISMISSED = "com.fishbowl.app.IMPORT_DISMISSED";
    private static final long WAKE_LIMIT_MS = 6L * 60 * 60 * 1000;

    private static BatchImport batch;
    private static boolean move;
    private static ImportService running;
    private static boolean dismissed;
    private static String shown = "";
    private static long shownAt;

    private PowerManager.WakeLock wakeLock;

    /** Call just before {@link BatchImport#start()}, while the app is on screen. */
    public static void track(Context context, BatchImport next, boolean isMove) {
        Context app = context.getApplicationContext();
        batch = next;
        move = isMove;
        dismissed = false;
        shown = "";
        createChannels(app);
        clearResult(app);
        next.setWatcher(current -> changed(app, current));
        try {
            ContextCompat.startForegroundService(app, new Intent(app, ImportService.class));
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not start the import notification: " + e.getMessage());
        }
    }

    public static void clearResult(Context context) {
        notifications(context).cancel(RESULT_ID);
    }

    private static void changed(Context context, BatchImport current) {
        if (current != batch) return;
        if (current.isFinished()) {
            notifications(context).notify(RESULT_ID, result(context, current));
            batch = null;
            if (running != null) running.end();
            return;
        }
        // Android drops updates that come too fast, so send only real changes, twice a second at most
        String now = current.position() + " " + current.percent() + " " + current.isCancelled();
        boolean urgent = current.isCancelled() && !shown.endsWith("true");
        if (now.equals(shown) || (!urgent && SystemClock.elapsedRealtime() - shownAt < 500)) return;
        shown = now;
        shownAt = SystemClock.elapsedRealtime();
        if (running != null) notifications(context).notify(PROGRESS_ID, progress(context, current));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_CANCEL.equals(action)) {
            if (batch != null) batch.cancel();
            else if (running == null) stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_DISMISSED.equals(action)) {
            dismissed = true;
            if (running == null) stopSelf();
            return START_NOT_STICKY;
        }
        createChannels(this);
        // Must go to the foreground even if the import has already ended
        Notification notification = batch == null
                ? base(this, CHANNEL_PROGRESS).setContentTitle("Import").build()
                : progress(this, batch);
        try {
            startForeground(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not show the import notification: " + e.getMessage());
            stopSelf();
            return START_NOT_STICKY;
        }
        running = this;
        if (batch == null) {
            end();
        } else if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager.class)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pocketfin:import");
            wakeLock.acquire(WAKE_LIMIT_MS);
        }
        return START_NOT_STICKY;
    }

    private void end() {
        running = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /** Android limits how long this kind of service may run. The import carries on without it. */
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

    private static Notification progress(Context context, BatchImport current) {
        String title = current.isCancelled() ? "Cancelling"
                : (move ? "Moving" : "Copying") + " file " + current.position() + " of " + current.total();
        NotificationCompat.Builder builder = base(context, CHANNEL_PROGRESS)
                .setContentTitle(title)
                .setContentText(current.currentName())
                .setSubText(current.percent() + "%")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setDeleteIntent(command(context, ACTION_DISMISSED, 11))
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        if (LiveUpdate.wanted(Build.VERSION.SDK_INT, false, dismissed)) {
            LiveUpdate.applyProgress(builder, current.percent());
        } else {
            builder.setProgress(100, current.percent(), false);
        }
        if (!current.isCancelled()) {
            builder.addAction(R.drawable.ic_stop, "Cancel", command(context, ACTION_CANCEL, 10));
        }
        return builder.build();
    }

    private static Notification result(Context context, BatchImport done) {
        String title = done.failed() > 0 ? "Import finished with errors"
                : done.isCancelled() ? "Import cancelled" : "Import finished";
        String text = done.summary(move);
        if (!done.problems().isEmpty()) text += "\n" + done.problems().get(0);
        return base(context, CHANNEL_RESULT)
                .setContentTitle(title)
                .setContentText(done.summary(move))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .build();
    }

    private static NotificationCompat.Builder base(Context context, String channel) {
        Intent open = new Intent(context, MovieImportActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification_jellyfin)
                .setContentIntent(PendingIntent.getActivity(context, 12, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static PendingIntent command(Context context, String action, int request) {
        return PendingIntent.getService(context, request,
                new Intent(context, ImportService.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static NotificationManager notifications(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static void createChannels(Context context) {
        notifications(context).createNotificationChannel(new NotificationChannel(
                CHANNEL_PROGRESS, "Import progress", NotificationManager.IMPORTANCE_LOW));
        notifications(context).createNotificationChannel(new NotificationChannel(
                CHANNEL_RESULT, "Import results", NotificationManager.IMPORTANCE_DEFAULT));
    }
}
