package com.fishbowl.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;

import com.fishbowl.app.JellyfinController;
import com.fishbowl.app.NetworkUtils;
import com.fishbowl.app.FishbowlActivity;
import com.fishbowl.app.JellyfinServerService;
import com.fishbowl.app.JellyfinWebActivity;
import com.termux.R;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Android Home Screen Widget Provider for Fishbowl.
 * Shows the server's status and address, with Start or Open, Restart and Stop buttons.
 */
public class FishbowlWidgetProvider extends AppWidgetProvider {

    private static final String TAG = "FishbowlWidgetProvider";

    private static final Handler sWidgetHandler = new Handler(Looper.getMainLooper());
    private static final ExecutorService sAsyncExecutor = Executors.newSingleThreadExecutor();

    public static final String ACTION_START_JELLYFIN = "com.fishbowl.app.widget.ACTION_START_JELLYFIN";
    public static final String ACTION_START_ALL      = "com.fishbowl.app.widget.ACTION_START_ALL";
    public static final String ACTION_RESTART_ALL    = "com.fishbowl.app.widget.ACTION_RESTART_ALL";
    public static final String ACTION_STOP_ALL       = "com.fishbowl.app.widget.ACTION_STOP_ALL";
    public static final String ACTION_PIN_WIDGET     = "com.fishbowl.app.widget.ACTION_PIN_WIDGET";
    public static final String ACTION_TOGGLE_SERVER  = "com.fishbowl.app.widget.ACTION_TOGGLE_SERVER";
    public static final String ACTION_WIDGET_UPDATE  = "com.fishbowl.app.widget.ACTION_WIDGET_UPDATE";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    public static void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_fishbowl_status);

        JellyfinController controller = JellyfinController.getInstance();

        JellyfinController.State jfState = (controller != null) ? controller.getState() : JellyfinController.State.STOPPED;

        boolean isRunning = jfState == JellyfinController.State.RUNNING;
        // A restart passes through a stopped moment; it is still on its way up
        boolean restarting = controller != null && controller.isRestarting() && jfState == JellyfinController.State.STOPPED;
        boolean isStarting = (restarting || jfState == JellyfinController.State.STARTING
                || jfState == JellyfinController.State.INITIALIZING);
        boolean isStopping = (jfState == JellyfinController.State.STOPPING);
        boolean isCrashed = (jfState == JellyfinController.State.CRASHED
                || jfState == JellyfinController.State.CRASH_LOOP
                || jfState == JellyfinController.State.FAILED);

        if (isRunning) {
            showState(views, "Running", R.drawable.widget_chip_running, "#99F7C3",
                    "Server running", getLanAddress());
        } else if (isStarting) {
            showState(views, "Starting", R.drawable.widget_chip_busy, "#C5E7FF",
                    "Starting server\u2026", controller == null ? "Jellyfin on this phone"
                            : startupStep(controller.getStartupStage(), controller.getBootstrapProgressMessage(),
                                    controller.getBootstrapProgressPercent()));
        } else if (isStopping) {
            showState(views, "Stopping", R.drawable.widget_chip_busy, "#C5E7FF",
                    "Stopping server\u2026", "Waiting for Jellyfin to close");
        } else if (isCrashed) {
            showState(views, "Problem", R.drawable.widget_chip_problem, "#FFDAD6",
                    "Server problem", "Tap to see what happened");
        } else {
            showState(views, "Stopped", R.drawable.widget_chip_stopped, "#C6C5D8",
                    "Server stopped", "Jellyfin on this phone");
        }

        // While running, a clock that ticks by itself stands in for the plain subtitle
        views.setViewVisibility(R.id.widget_subtitle, isRunning ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.widget_uptime, isRunning ? View.VISIBLE : View.GONE);
        long uptime = isRunning ? controller.getServerHealth().uptimeSeconds : 0;
        views.setChronometer(R.id.widget_uptime, SystemClock.elapsedRealtime() - uptime * 1000,
                getLanAddress() + " \u00b7 up %s", isRunning);

        // The first button is Open while the server runs, and Start otherwise
        views.setViewVisibility(R.id.widget_btn_web, isRunning ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.widget_btn_start, isRunning ? View.GONE : View.VISIBLE);
        boolean canStart = !isStarting && !isStopping;
        styleButton(views, R.id.widget_btn_start, canStart, R.drawable.widget_btn_primary, "#45105A");
        boolean canControl = isRunning || isStarting;
        styleButton(views, R.id.widget_btn_restart, canControl, R.drawable.widget_btn_tonal, "#C5E7FF");
        styleButton(views, R.id.widget_btn_stop, canControl, R.drawable.widget_btn_outline, "#E2E2EF");

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        // Tap entire card -> open main Fishbowl dashboard
        Intent openAppIntent = new Intent(context, FishbowlActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent piApp = PendingIntent.getActivity(context, 100, openAppIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_root, piApp);

        // Tap START -> starts Jellyfin service directly via ForegroundService PendingIntent
        Intent startIntent = new Intent(context, JellyfinServerService.class);
        startIntent.setAction(JellyfinServerService.ACTION_START_JELLYFIN);
        PendingIntent piStart;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            piStart = PendingIntent.getForegroundService(context, 104, startIntent, flags);
        } else {
            piStart = PendingIntent.getService(context, 104, startIntent, flags);
        }
        views.setOnClickPendingIntent(R.id.widget_btn_start, piStart);

        // Tap RESTART -> starts restart via ForegroundService PendingIntent
        Intent restartIntent = new Intent(context, JellyfinServerService.class);
        restartIntent.setAction(JellyfinServerService.ACTION_RESTART_ALL);
        PendingIntent piRestart;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            piRestart = PendingIntent.getForegroundService(context, 105, restartIntent, flags);
        } else {
            piRestart = PendingIntent.getService(context, 105, restartIntent, flags);
        }
        views.setOnClickPendingIntent(R.id.widget_btn_restart, piRestart);

        // Tap STOP -> stops all services via Service PendingIntent
        Intent stopIntent = new Intent(context, JellyfinServerService.class);
        stopIntent.setAction(JellyfinServerService.ACTION_STOP_ALL);
        PendingIntent piStop = PendingIntent.getService(context, 106, stopIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_btn_stop, piStop);

        // Tap WEB UI -> open internal web activity
        Intent openWebIntent = new Intent(context, JellyfinWebActivity.class);
        openWebIntent.putExtra(JellyfinWebActivity.EXTRA_URL, "http://127.0.0.1:8096");
        openWebIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent piWeb = PendingIntent.getActivity(context, 101, openWebIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_btn_web, piWeb);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    /** The step the server is on, worded as on the app's Home screen. */
    static String startupStep(JellyfinController.StartupStage stage, String runtimeMessage, int runtimePercent) {
        switch (stage) {
            case STARTING_RUNTIME:
                return runtimeMessage == null || runtimeMessage.isEmpty()
                        ? "Starting runtime environment" : runtimeMessage + " (" + runtimePercent + "%)";
            case LAUNCHING_SERVER:
                return "Launching the server";
            case WAITING_FOR_SERVER:
                return "Waiting for port 8096";
            case CHECKING_READINESS:
                return "Checking the database";
            default:
                return "Jellyfin on this phone";
        }
    }

    private static void showState(RemoteViews views, String chip, int chipBackground, String chipText,
            String title, String subtitle) {
        views.setTextViewText(R.id.widget_chip, chip);
        views.setInt(R.id.widget_chip, "setBackgroundResource", chipBackground);
        views.setTextColor(R.id.widget_chip, Color.parseColor(chipText));
        views.setTextViewText(R.id.widget_title, title);
        views.setTextViewText(R.id.widget_subtitle, subtitle);
    }

    private static void styleButton(RemoteViews views, int button, boolean active, int background, String text) {
        views.setInt(button, "setBackgroundResource", active ? background : R.drawable.widget_btn_disabled);
        views.setTextColor(button, Color.parseColor(active ? text : "#767688"));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;

        String action = intent.getAction();
        Log.d(TAG, "onReceive action=" + action);

        // Security: Widget control actions are executed strictly via explicit PendingIntents
        // to JellyfinServerService (exported="false"). The broadcast receiver handles only
        // layout refresh and launcher lifecycle events.
        if (ACTION_PIN_WIDGET.equals(action)) {
            Log.i(TAG, "Requesting launcher to pin Fishbowl widget");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
                    ComponentName myProvider = new ComponentName(context, FishbowlWidgetProvider.class);
                    if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported()) {
                        appWidgetManager.requestPinAppWidget(myProvider, null, null);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "requestPinAppWidget error: " + t.getMessage());
                }
            }
        } else if (ACTION_WIDGET_UPDATE.equals(action)
                || AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)
                || AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(action)) {
            updateAllWidgets(context);
        }
    }

    public static void updateAllWidgets(Context context) {
        if (context == null) return;
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, FishbowlWidgetProvider.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                for (int id : ids) {
                    updateAppWidget(context, mgr, id);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "updateAllWidgets failed: " + t.getMessage());
        }
    }

        private static String getLanAddress() {
        String ip = NetworkUtils.getRawLanIp();
        return (ip != null ? ip : "127.0.0.1") + ":8096";
    }

    public static String formatSpeed(long bytesPerSec) {
        if (bytesPerSec <= 0) return "0 B/s";
        if (bytesPerSec < 1024) return bytesPerSec + " B/s";
        if (bytesPerSec < 1024 * 1024) return String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0);
        return String.format(Locale.US, "%.2f MB/s", bytesPerSec / (1024.0 * 1024.0));
    }

    private static void updateStatusWidgetsOnly(Context context) {
        if (context == null) return;
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, FishbowlWidgetProvider.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                for (int id : ids) {
                    updateAppWidget(context, mgr, id);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "updateStatusWidgetsOnly failed: " + t.getMessage());
        }
    }
}
