package com.fishbowl.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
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
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Android Home Screen Widget Provider for Fishbowl.
 * Provides glanceable server status, live endpoint details, active companion services,
 * real-time runtime/uptime counters, and quick controls (START, RESTART, STOP, WEB UI).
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

        // Build list of active services and detailed companion runtime info
        List<String> runningServices = new ArrayList<>();
        List<String> serviceRuntimeDetails = new ArrayList<>();

        long serverUptimeSec = 0;
        if (controller != null && jfState == JellyfinController.State.RUNNING) {
            serverUptimeSec = controller.getServerHealth().uptimeSeconds;
            runningServices.add("Jellyfin");
            String jfUp = (serverUptimeSec > 0) ? formatShortTime(serverUptimeSec) : "up";
            serviceRuntimeDetails.add("● Jellyfin:8096 (" + jfUp + ")");
        }

        int totalInstalled = 1;

        boolean anyRunning = !runningServices.isEmpty();
        boolean isStarting = (jfState == JellyfinController.State.STARTING || jfState == JellyfinController.State.INITIALIZING);
        boolean isStopping = (jfState == JellyfinController.State.STOPPING);
        boolean isCrashed = (jfState == JellyfinController.State.CRASHED
                || jfState == JellyfinController.State.CRASH_LOOP
                || jfState == JellyfinController.State.FAILED);
        String lanEndpoint = getLanAddress();

        // 1. Header: Uptime & Status Beacon
        if (anyRunning) {
            views.setImageViewResource(R.id.widget_dot, R.drawable.widget_status_dot_green);
            views.setTextViewText(R.id.widget_status_text, "RUNNING");
            views.setTextColor(R.id.widget_status_text, Color.parseColor("#10B981"));

            views.setTextViewText(R.id.widget_uptime, formatUptime(serverUptimeSec));
            views.setTextColor(R.id.widget_uptime, Color.parseColor("#34D399"));

            views.setTextViewText(R.id.widget_text_endpoint, "http://" + lanEndpoint);
            views.setTextColor(R.id.widget_text_endpoint, Color.parseColor("#38BDF8"));

            String svcsHeader = runningServices.size() + " / " + totalInstalled + " Services Online";
            views.setTextViewText(R.id.widget_text_services, svcsHeader);
            views.setTextColor(R.id.widget_text_services, Color.parseColor("#E4E4E7"));

            // 2-column or formatted companion breakdown with individual runtime
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < serviceRuntimeDetails.size(); i++) {
                sb.append(serviceRuntimeDetails.get(i));
                if (i % 2 == 1 && i < serviceRuntimeDetails.size() - 1) {
                    sb.append("\n");
                } else if (i < serviceRuntimeDetails.size() - 1) {
                    sb.append("   ");
                }
            }
            views.setTextViewText(R.id.widget_text_services_detail, sb.toString());
            views.setTextColor(R.id.widget_text_services_detail, Color.parseColor("#A1A1AA"));

            // Action buttons states
            views.setTextColor(R.id.widget_btn_start, Color.parseColor("#52525B"));   // dimmed
            views.setTextColor(R.id.widget_btn_restart, Color.parseColor("#F59E0B")); // active amber
            views.setTextColor(R.id.widget_btn_stop, Color.parseColor("#E11D48"));    // active crimson
            views.setTextColor(R.id.widget_btn_web, Color.parseColor("#38BDF8"));     // active sky-blue
        } else if (isStarting) {
            views.setImageViewResource(R.id.widget_dot, R.drawable.widget_status_dot_amber);
            views.setTextViewText(R.id.widget_status_text, "STARTING...");
            views.setTextColor(R.id.widget_status_text, Color.parseColor("#F59E0B"));

            views.setTextViewText(R.id.widget_uptime, "BOOTING");
            views.setTextColor(R.id.widget_uptime, Color.parseColor("#F59E0B"));

            views.setTextViewText(R.id.widget_text_endpoint, "Initializing server...");
            views.setTextColor(R.id.widget_text_endpoint, Color.parseColor("#A1A1AA"));

            views.setTextViewText(R.id.widget_text_services, "Services starting up...");
            views.setTextColor(R.id.widget_text_services, Color.parseColor("#71717A"));

            views.setTextViewText(R.id.widget_text_services_detail, "Binding ports & launching daemons");
            views.setTextColor(R.id.widget_text_services_detail, Color.parseColor("#52525B"));

            views.setTextColor(R.id.widget_btn_start, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_restart, Color.parseColor("#F59E0B"));
            views.setTextColor(R.id.widget_btn_stop, Color.parseColor("#E11D48"));
            views.setTextColor(R.id.widget_btn_web, Color.parseColor("#52525B"));
        } else if (isStopping) {
            views.setImageViewResource(R.id.widget_dot, R.drawable.widget_status_dot_amber);
            views.setTextViewText(R.id.widget_status_text, "STOPPING...");
            views.setTextColor(R.id.widget_status_text, Color.parseColor("#F97316"));

            views.setTextViewText(R.id.widget_uptime, "--:--:--");
            views.setTextColor(R.id.widget_uptime, Color.parseColor("#52525B"));

            views.setTextViewText(R.id.widget_text_endpoint, "Terminating services...");
            views.setTextColor(R.id.widget_text_endpoint, Color.parseColor("#71717A"));

            views.setTextViewText(R.id.widget_text_services, "Flushing sessions & state");
            views.setTextColor(R.id.widget_text_services, Color.parseColor("#71717A"));

            views.setTextViewText(R.id.widget_text_services_detail, "Releasing process locks and network sockets");
            views.setTextColor(R.id.widget_text_services_detail, Color.parseColor("#52525B"));

            views.setTextColor(R.id.widget_btn_start, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_restart, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_stop, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_web, Color.parseColor("#52525B"));
        } else {
            views.setImageViewResource(R.id.widget_dot, R.drawable.widget_status_dot_red);
            views.setTextViewText(R.id.widget_status_text, "STOPPED");
            views.setTextColor(R.id.widget_status_text, Color.parseColor("#71717A"));

            views.setTextViewText(R.id.widget_uptime, "--:--:--");
            views.setTextColor(R.id.widget_uptime, Color.parseColor("#52525B"));

            views.setTextViewText(R.id.widget_text_endpoint, "Server offline");
            views.setTextColor(R.id.widget_text_endpoint, Color.parseColor("#71717A"));

            views.setTextViewText(R.id.widget_text_services, "All services offline (0/" + totalInstalled + " Active)");
            views.setTextColor(R.id.widget_text_services, Color.parseColor("#52525B"));

            views.setTextViewText(R.id.widget_text_services_detail, "Tap START to boot Jellyfin");
            views.setTextColor(R.id.widget_text_services_detail, Color.parseColor("#3F3F46"));

            views.setTextColor(R.id.widget_btn_start, Color.parseColor("#FFFFFF"));
            views.setTextColor(R.id.widget_btn_restart, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_stop, Color.parseColor("#52525B"));
            views.setTextColor(R.id.widget_btn_web, Color.parseColor("#52525B"));
        }

        views.setViewVisibility(R.id.widget_download_container, android.view.View.GONE);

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

    private static String formatUptime(long sec) {
        if (sec <= 0) return "--:--:--";
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s);
    }

    private static String formatShortTime(long sec) {
        if (sec <= 0) return "<1m";
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) {
            return String.format(Locale.ROOT, "%dh %02dm", h, m);
        }
        return String.format(Locale.ROOT, "%dm %02ds", m, s);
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
