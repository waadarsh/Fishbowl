package com.fishbowl.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.app.ActivityManager;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.text.style.StyleSpan;
import android.widget.HorizontalScrollView;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import java.nio.charset.StandardCharsets;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.core.app.NotificationManagerCompat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Date;
import java.util.Map;
import java.util.HashMap;
import java.util.Enumeration;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.termux.R;
import com.termux.shared.termux.TermuxConstants;


import android.util.Log;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Map;
import java.util.HashMap;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.commons.compress.archivers.ar.ArArchiveEntry;
import org.apache.commons.compress.archivers.ar.ArArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;
import org.json.JSONObject;
import org.json.JSONArray;

/**
 * Phase 15: FishBowl UI Polish, Simplified 3-Tab Navigation & Network Connection Card.
 *  - High-visibility Pure Dark Mode (#121316 surface background) with clean separation.
 *  - Fully functional 3-Tab Bottom Navigation: Home (Hero, Stages, Actions, Network Cards), Logs, Settings (Server Config & Storage).
 *  - Dual-band IP presentation (Local + LAN IP) with individual COPY IP buttons.
 *  - Material Ripple touch effects and high-contrast Action buttons (Red STOP SERVER).
 *  - Transparent FishBowl white header logo.
 *  - Strict NO-EMOJI enforcement across all views.
 */
public final class FishbowlActivity extends AppCompatActivity
        implements JellyfinController.Listener, JellyfinController.LogListener {

    private static final String TAG = "FishbowlActivity";
    private JellyfinController controller;
    private SharedPreferences settingsPrefs;

    // Active tab state (0: Home, 1: Logs, 2: Settings)
    private int activeTab = 0;

    // Containers
    private LinearLayout rootLayout;
    private View headerBar;
    private FrameLayout contentContainer;
    private LinearLayout bottomNavLayout;
    private View navDivider;
    private int statusBarInsetTop = 0;
    private int statusBarInsetBottom = 0;

    // Dynamic UI References for Dashboard
    private TextView statusBadge;
    private TextView healthStatusBadge;
    private TextView healthDetailText;
    private TextView healthUptimeText;
    private TextView healthRamText;
    private TextView healthStorageText;
    private TextView defaultIpValueText;
    private TextView localIpValueText;
    private TextView lanIpValueText;
    private TextView tailscaleIpValueText;
    private ImageView btnCopyDefaultIp;
    private ImageView btnCopyLocalIp;
    private ImageView btnCopyLanIp;
    private ImageView btnCopyTailscaleIp;
    private View rowDefaultView;
    private View rowLanView;
    private View rowLocalView;
    private View rowTailscaleView;
    private final java.util.Map<String, ImageView> serviceTileMap = new java.util.HashMap<>();

    // Download Center References
    private LinearLayout downloadItemsContainer;
    private TextView downloadSummaryBadge;

    // Activity Timeline References
    private LinearLayout timelineContainer;
    private String selectedTimelineFilter = "ALL";

    private View homeActionDock;
    private Button btnOpenJellyfin;
    private Button btnStartServer;
    private Button btnStopServer;
    private Button btnRestartServer;
    private Button btnResetCrash;
    private Button btnReinstallRuntime;

    // Button Debounce & Immediate In-Progress States
    private long lastButtonActionTimestamp = 0;
    private static final long BUTTON_DEBOUNCE_MS = 1500;

    // Error Diagnosis Card References
    private View errorDiagnosticCard;
    private TextView errorCardCategoryText;
    private TextView errorCardWhatText;
    private TextView errorCardWhyText;
    private TextView errorCardFixText;
    private TextView errorCardRawText;
    private View errorCardRawContainer;
    private Button btnErrorClearCache;
    private Button btnErrorOpenStorage;
    private boolean errorCardDismissed = false;
    private boolean hasShownErrorPopupForIncident = false;
    private String lastPoppedIncident = "";

    // Permissions Card References
    private TextView permStorageBadge;
    private TextView permStorageAction;
    private TextView permBatteryBadge;
    private TextView permBatteryAction;
    private TextView permNotifBadge;
    private TextView permNotifAction;
    private Button btnGrantAllPermissions;
    private Button setupBtnGrantAll;

    // Password Reset In-App Notification Banner (Dynamic: 5-minute auto removal)
    private View homePasswordResetBanner;
    private TextView resetBannerUserText;
    private TextView resetBannerPinText;
    private TextView resetBannerTimerText;
    private final Handler resetBannerCountdownHandler = new Handler(Looper.getMainLooper());
    private Runnable resetBannerCountdownRunnable;
    private PasswordResetManager.ResetStateListener passwordResetListener;

    // Home Linked Account References
    private TextView homeLinkedAccountValueText;
    private ImageView btnCopyLinkedAccount;
    private View rowAccountView;
    private volatile String cachedCleanAccountUsername = null;

    // Dynamic Multi-LAN Endpoints Container
    private LinearLayout clientEndpointsContainer;

    // Setup Permissions Card References
    private TextView setupPermStorageBadge;
    private TextView setupPermBatteryBadge;
    private TextView setupPermNotifBadge;
    private TextView setupPermOemBadge;

    // Security Section References
    private LinearLayout securityUsersContainer;

    // Real Startup Progress Card References
    private View startupProgressCard;
    private TextView startupProgressHeader;
    private ProgressBar startupProgressBar;
    private TextView txtStage1, txtStage2, txtStage3, txtStage4, txtStage5;
    private long startupCompletedTimeMs = 0;
    private final Runnable startupProgressPoller = () -> renderCurrentState();

    // Transcoding & Hardware Dashboard References
    private TextView transcodeEngineBadge;
    private TextView transcodeActiveBadge;
    private TextView transcodeDetailsText;
    private TextView transcodeCodecSummaryText;

    // External Storage Space Dashboard References
    private TextView healthExternalStorageText;
    private View healthExternalStorageRow;

    // Slim Header Loading Bar & Status Banner
    private ProgressBar headerProgressBar;
    private TextView headerStatusBanner;

    // Logs & Settings/Storage References
    private TextView logsOutputText;
    private ScrollView logsScrollView;
    private TextView storageInfoText;
    private TextView storageHeaderTitle;
    private TextView storageHeaderSubtitle;
    private LinearLayout storageBarContainer;
    private LinearLayout storageLegendContainer;
    private LinearLayout externalStorageSection;
    private volatile boolean isCalculatingStorage = false;
    private TextView updateStatusText;
    private Button updateActionBtn;
    private Button updateForceDownloadBtn;
    private TextView runtimeStatusText;
    private Button btnSettingsReinstall;
    private Button btnSettingsRetry;

    // Logs & Console Tab Enhancements
    private String selectedLogService = "ALL";
    private String selectedLogLevel = "ALL";
    private LinearLayout logServiceChipsContainer;
    private LinearLayout logLevelChipsContainer;
    private String logFilter = "ALL";
    private boolean autoScrollEnabled = true;
    private Button btnFilterAll;
    private Button btnFilterError;
    private Button btnFilterWarn;
    private Button btnFilterInfo;
    private Button btnToggleAutoScroll;
    private TextView logsStatusSubtitle;

    // Updates Channel UI References
    private TextView updateChannelBadge;
    private Button btnChannelStable;
    private Button btnChannelBeta;

    // Backup & Restore References
    private ActivityResultLauncher<Intent> restoreFilePickerLauncher;
    private TextView backupStatusTv;

    // Cached Tab Views to prevent recreation and crashes on tab click (4 Destinations + Logs)
    private View cachedHomeView;
    private View cachedServicesView;
    private View cachedActivityView;
    private View cachedSettingsView;
    private View cachedLogsView;

    // Home Downloads Summary references
    private TextView homeDownloadsSummaryText;
    private TextView homeDownloadsCountBadge;

    // High-performance background thread pool for smooth asynchronous operations
    private final ExecutorService bgExecutor = Executors.newFixedThreadPool(3, new ThreadFactory() {
        private final AtomicInteger count = new AtomicInteger(1);
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "fishbowl-opt-" + count.getAndIncrement());
            t.setPriority(Thread.NORM_PRIORITY - 1);
            t.setDaemon(true);
            return t;
        }
    });

    // Download Center Auto-Refresh Poller (Dynamic throttle: 1.5s active, 3.5s idle)
    private final Handler downloadAutoRefreshHandler = new Handler(Looper.getMainLooper());
    private volatile boolean hasActiveDownloads = false;
    private final Runnable downloadRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (activeTab == 1 && !isFinishing() && (Build.VERSION.SDK_INT < Build.VERSION_CODES.JELLY_BEAN_MR1 || !isDestroyed())) {
                long delay = hasActiveDownloads ? 1500L : 3500L;
                downloadAutoRefreshHandler.postDelayed(this, delay);
            }
        }
    };

    // Services Manager UI References
    private LinearLayout servicesCardsContainer;
    private TextView servicesSummaryBadge;
    private Button masterStackToggleBtn;
    private TextView homeServicesCountBadge;
    private LinearLayout homeServicesRow;
    private boolean isAvailableServicesDrawerOpen = false;

    // Server Kill & Crash History Tracker Container
    private LinearLayout killTrackerContentContainer;

    // Dedicated Full-Screen Setup / Loading Overlay
    private View setupOverlayView;
    private LinearLayout setupOverlayContainer;
    private ProgressBar setupProgressBar;
    private TextView setupProgressText;
    private TextView setupDetailText;
    private Button setupRetryBtn;
    private Button setupDismissBtn;
    private TextView setupLogSummaryText;
    private boolean isSetupOverlayManuallyOpened = false;

    // Throttled Log Handler (Section 4 UI Thread Protection)
    private final android.os.Handler logUpdateHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean logUpdatePending = false;
    private boolean showingDiskLog = true;
    private static final long LOG_REFRESH_THROTTLE_MS = 500;

    // Server Health Poller
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final android.os.Handler healthHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable healthPollRunnable = new Runnable() {
        @Override
        public void run() {
            refreshServerHealthUI();
            healthHandler.postDelayed(this, 4000);
        }
    };

    // Network Callback & Receiver
    private ConnectivityManager.NetworkCallback networkCallback;
    private BroadcastReceiver connectivityReceiver;

    // USB-OTG Receiver for Live Hot-Plug Detection
    private BroadcastReceiver usbReceiver;

    private void registerUsbReceiver() {
        if (usbReceiver != null) return;
        usbReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                mainHandler.postDelayed(() -> {
                    refreshServerHealthUI();
                }, 1000);
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_MEDIA_MOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_EJECT);
        filter.addAction(Intent.ACTION_MEDIA_REMOVED);
        filter.addDataScheme("file");
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(usbReceiver, filter);
            }
        } catch (Throwable t) {
            try {
                registerReceiver(usbReceiver, filter);
            } catch (Throwable ignored) {}
        }

        try {
            IntentFilter usbFilter = new IntentFilter();
            usbFilter.addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED);
            usbFilter.addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbReceiver, usbFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(usbReceiver, usbFilter);
            }
        } catch (Throwable ignored) {}
    }

    private void unregisterUsbReceiver() {
        if (usbReceiver != null) {
            try {
                unregisterReceiver(usbReceiver);
            } catch (Throwable ignored) {}
            usbReceiver = null;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        settingsPrefs = getSharedPreferences("fishbowl_settings", MODE_PRIVATE);
        applySavedThemeMode();

        super.onCreate(savedInstanceState);
        controller = JellyfinController.getInstance();
        controller.setContext(getApplicationContext());

        restoreFilePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        Uri uri = result.getData().getData();
                        confirmAndRestoreFromUri(uri);
                    }
                }
        );

        try {
            android.system.Os.chmod(getApplicationInfo().dataDir, 0700);
        } catch (Throwable ignored) {}

        // Request Android 13+ Notification Permission if needed (non-blocking)
        requestNotificationPermissionIfNeeded();

        // Shared internal storage initialization & permissions (v1.4.8-beta.1)
        requestStoragePermissionIfNeeded();
        new Thread(() -> {
            MediaStorageManager.getInstance(getApplicationContext()).initializeOnLaunch(getApplicationContext());
        }, "FishbowlStorageInit").start();

        // Start watching for Jellyfin password reset token files and notify user
        PasswordResetManager.getInstance(getApplicationContext()).startMonitoring();
        passwordResetListener = info -> runOnUiThread(() -> updatePasswordResetBanner(info));
        PasswordResetManager.registerListener(passwordResetListener);

        setContentView(buildMainPixelShell());
        setupSystemBarsAndInsets();
        setupNetworkMonitor();
        registerUsbReceiver();

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt("activeTab", 0);
            updateBottomNavSelection();
            renderActiveTab();
        }

        // Auto-start server on app launch ONLY if explicitly enabled in preferences or uninitialized
        if (!JellyfinBootstrapper.isInitialized(this)) {
            Log.i(TAG, "Fishbowl runtime uninitialized on app launch. Automatically initiating initial setup & extraction.");
            showSetupOverlay(false);
            ensureBootstrapStartedIfNeeded();
        } else {
            triggerAutoStartOnAppLaunchIfEnabled();
        }
    }

    private void triggerAutoStartOnAppLaunchIfEnabled() {
        if (!JellyfinBootstrapper.isInitialized(this)) return;
        SharedPreferences launchPrefs = getFishbowlPrefs();
        boolean startOnAppLaunch = launchPrefs.getBoolean("auto_start_app", launchPrefs.getBoolean("auto_start", false));
        if (startOnAppLaunch) {
            JellyfinController.State state = controller != null ? controller.getState() : JellyfinController.State.UNINITIALIZED;
            if (state != JellyfinController.State.RUNNING && state != JellyfinController.State.STARTING && state != JellyfinController.State.INITIALIZING) {
                Log.i(TAG, "Auto-start on app launch triggered: launching Jellyfin server only (current state=" + state + ")");
                if (controller != null) {
                    controller.start(getApplicationContext());
                }
                triggerServerAction(JellyfinServerService.ACTION_START_JELLYFIN);
                renderCurrentState();
            }
        }
    }

    private SharedPreferences getFishbowlPrefs() {
        return getSharedPreferences("fishbowl", MODE_PRIVATE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && Intent.ACTION_MAIN.equals(intent.getAction()) && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            triggerAutoStartOnAppLaunchIfEnabled();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        controller.addListener(this);
        controller.reconcileStateAsync();
        controller.addLogListener(this);
        UpdateManager.getInstance(this).addListener(updateListener);
        UpdateManager.getInstance(this).checkForUpdates(this, false);
        refreshLanAddress();
        renderCurrentState();
        refreshUpdateUI();
    }

    @Override
    protected void onResume() {
        super.onResume();
        PasswordResetManager.getInstance(getApplicationContext()).checkOnce();
        if (controller != null) {
            controller.reconcileStateAsync();
        }
        refreshUpdateUI();
        healthHandler.removeCallbacks(healthPollRunnable);
        healthHandler.post(healthPollRunnable);
        refreshPermissionsUI();
        updatePasswordResetBanner(PasswordResetManager.getActiveResetInfo());
        refreshHomeAccountsUI();

        // Background automatic cleanup for orphan media folders (e.g. movies deleted in Jellyfin leaving only .nfo or empty folders)
        bgExecutor.execute(() -> {
            try {
                MediaStorageManager.getInstance(FishbowlActivity.this).cleanupOrphanMediaFolders();
            } catch (Throwable ignored) {}
        });
        if (!JellyfinBootstrapper.isInitialized(this)) {
            showSetupOverlay(false);
            ensureBootstrapStartedIfNeeded();
        } else {
            triggerAutoStartOnAppLaunchIfEnabled();
        }
    }

    @Override
    protected void onStop() {
        controller.removeListener(this);
        controller.removeLogListener(this);
        UpdateManager.getInstance(this).removeListener(updateListener);
        logUpdateHandler.removeCallbacksAndMessages(null);
        logUpdatePending = false;
        healthHandler.removeCallbacks(healthPollRunnable);
        downloadAutoRefreshHandler.removeCallbacksAndMessages(null);
        mainHandler.removeCallbacks(startupProgressPoller);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        unregisterUsbReceiver();
        teardownNetworkMonitor();
        controller.removeLogListener(this);
        logUpdateHandler.removeCallbacksAndMessages(null);
        downloadAutoRefreshHandler.removeCallbacksAndMessages(null);
        bgExecutor.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("activeTab", activeTab);
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt("activeTab", 0);
            updateBottomNavSelection();
            renderActiveTab();
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Configuration changes handled without destroying or restarting activity
    }

    @Override
    public void onBackPressed() {
        if (activeTab != 0) {
            activeTab = 0;
            updateBottomNavSelection();
            renderActiveTab();
            return;
        }
        if (setupOverlayView != null && setupOverlayView.getVisibility() == View.VISIBLE) {
            if (isSetupOverlayManuallyOpened || JellyfinBootstrapper.isInitialized(this)) {
                isSetupOverlayManuallyOpened = false;
                setupOverlayView.setVisibility(View.GONE);
                setChromeVisibilityForSetup(false);
                if (setupDismissBtn != null) setupDismissBtn.setVisibility(View.GONE);
                renderActiveTab();
                return;
            }
            Toast.makeText(this, "Setup in progress. Please keep Pocketfin open.", Toast.LENGTH_SHORT).show();
            moveTaskToBack(true);
            return;
        }
        moveTaskToBack(true);
    }

    // -- System Bar & Inset Management -----------------------------------------

    private void setupSystemBarsAndInsets() {
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);

        WindowInsetsControllerCompat controllerCompat = new WindowInsetsControllerCompat(window, window.getDecorView());
        controllerCompat.setAppearanceLightStatusBars(false);
        controllerCompat.setAppearanceLightNavigationBars(false);

        int color = getSurfaceColor();
        window.setStatusBarColor(color);
        window.setNavigationBarColor(color);

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (v, insets) -> {
            androidx.core.graphics.Insets statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            androidx.core.graphics.Insets navBarInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars());

            statusBarInsetTop = statusBarInset.top;
            statusBarInsetBottom = navBarInset.bottom;
            if (headerBar != null) {
                headerBar.setPadding(dp(20), statusBarInset.top + dp(10), dp(20), dp(10));
            }
            if (bottomNavLayout != null) {
                bottomNavLayout.setPadding(0, dp(6), 0, navBarInset.bottom + dp(6));
            }
            if (setupOverlayContainer != null) {
                setupOverlayContainer.setPadding(dp(24), statusBarInset.top + dp(28), dp(24), navBarInset.bottom + dp(24));
            }
            updateContentInsetsForTab();
            return insets;
        });
    }

    private void updateContentInsetsForTab() {
        if (contentContainer == null) return;
        if (activeTab == 0) {
            contentContainer.setPadding(0, 0, 0, 0);
        } else {
            contentContainer.setPadding(0, statusBarInsetTop > 0 ? statusBarInsetTop : dp(24), 0, 0);
        }
    }

    // -- Theme Engine (Pure Dark Mode Only) -----------------------------------

    private void applySavedThemeMode() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
    }

    private boolean isDarkTheme() {
        return true;
    }

    // -- Colors & Design Tokens (Google Stitch Minimalist) --------------------

    private int getBgColor() { return Color.parseColor("#000000"); }
    private int getSurfaceColor() { return Color.parseColor("#000000"); }
    private int getSurfaceElevatedColor() { return Color.parseColor("#0C0C0E"); }
    private int getBorderColor() { return Color.argb(20, 255, 255, 255); }
    private int getPrimaryTextColor() { return Color.parseColor("#F4F4F5"); }
    private int getSecondaryTextColor() { return Color.parseColor("#A1A1AA"); }
    private int getAccentColor() { return Color.parseColor("#38BDF8"); }
    private int getSuccessColor() { return Color.parseColor("#34D399"); }
    private int getWarningColor() { return Color.parseColor("#FFD51E"); }
    private int getDangerColor() { return Color.parseColor("#FF1744"); }

    private GradientDrawable createCardDrawable(int bgColor, int radiusDp) {
        int r = radiusDp > 0 ? radiusDp : dp(14);
        return createBorderedRoundedDrawable(bgColor, getBorderColor(), dp(1), r);
    }

    // -- Root UI Shell Construction ---------------------------------------------

    private View buildMainPixelShell() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(getBgColor());

        // Header Bar
        headerBar = buildHeaderBar();
        rootLayout.addView(headerBar);

        // Slim Non-Intrusive Progress Bar (Small loading indicator right under header)
        headerProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        headerProgressBar.setIndeterminate(false);
        headerProgressBar.setMax(100);
        headerProgressBar.setProgress(0);
        headerProgressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams hpbParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        rootLayout.addView(headerProgressBar, hpbParams);

        // Slim Status Notification Banner right below progress bar
        headerStatusBanner = new TextView(this);
        headerStatusBanner.setTextSize(12);
        headerStatusBanner.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerStatusBanner.setPadding(dp(16), dp(6), dp(16), dp(6));
        headerStatusBanner.setBackgroundColor(getSurfaceElevatedColor());
        headerStatusBanner.setTextColor(getSecondaryTextColor());
        headerStatusBanner.setVisibility(View.GONE);
        rootLayout.addView(headerStatusBanner);

        // Content Area
        contentContainer = new FrameLayout(this);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        rootLayout.addView(contentContainer, contentParams);

        // Pre-build and cache tab views to guarantee zero crashes and instant tab switching
        cachedHomeView = buildHomeTab();
        contentContainer.addView(cachedHomeView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cachedActivityView = buildActivityTab();
        cachedActivityView.setVisibility(View.GONE);
        contentContainer.addView(cachedActivityView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cachedSettingsView = buildSettingsTab();
        cachedSettingsView.setVisibility(View.GONE);
        contentContainer.addView(cachedSettingsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cachedLogsView = buildLogsTab();
        cachedLogsView.setVisibility(View.GONE);
        contentContainer.addView(cachedLogsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Dedicated Full-Screen Setup / Loading Overlay (placed on top of tabs)
        setupOverlayView = buildSetupOverlay();
        contentContainer.addView(setupOverlayView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Bottom Navigation Bar (4 Destinations: Home, Services, Activity, Settings)
        navDivider = new View(this);
        navDivider.setBackgroundColor(Color.argb(10, 255, 255, 255));
        rootLayout.addView(navDivider, new LinearLayout.LayoutParams(-1, dp(1)));

        bottomNavLayout = buildBottomNavBar();
        rootLayout.addView(bottomNavLayout);

        // Initial tab render
        renderActiveTab();

        return rootLayout;
    }

    private View buildHeaderBar() {
        LinearLayout rootHeader = new LinearLayout(this);
        rootHeader.setOrientation(LinearLayout.VERTICAL);
        rootHeader.setBackgroundColor(getBgColor());
        rootHeader.setPadding(dp(20), dp(10), dp(20), dp(10));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(2), 0, dp(2));

        // Logo Mark (Fishbowl Logo, White)
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_fishbowl_logo);
        logo.setColorFilter(Color.WHITE);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        logoParams.rightMargin = dp(10);
        header.addView(logo, logoParams);

        // App Branding Name: FISHBOWL (Uppercase, tracking-widest)
        TextView title = new TextView(this);
        title.setText("POCKETFIN");
        title.setTextSize(14f);
        title.setLetterSpacing(0.14f);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setTextColor(Color.WHITE);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView verBadge = new TextView(this);
        verBadge.setText("v" + com.termux.BuildConfig.VERSION_NAME + " • JF v12.3.0");
        verBadge.setTextSize(10);
        verBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        verBadge.setTextColor(Color.parseColor("#71717A"));
        header.addView(verBadge);

        rootHeader.addView(header);

        // Hairline divider
        View border = new View(this);
        border.setBackgroundColor(Color.argb(12, 255, 255, 255));
        rootHeader.addView(border, new LinearLayout.LayoutParams(-1, dp(1)));

        return rootHeader;
    }

    private LinearLayout buildBottomNavBar() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(getBgColor());
        nav.setPadding(dp(16), dp(4), dp(16), dp(4));

        // Icon-Only 4-Tab Bottom Navigation: Home (0), Media Stack & Downloads (1), Activity (2), Settings (3)
        addNavTab(nav, 0, R.drawable.ic_home);
        addNavTab(nav, 2, R.drawable.ic_activity);
        addNavTab(nav, 3, R.drawable.ic_settings);

        return nav;
    }

    private void addNavTab(LinearLayout parent, int tabIndex, int iconRes) {
        FrameLayout tab = new FrameLayout(this);
        tab.setTag(tabIndex);
        tab.setPadding(0, dp(4), 0, dp(4));
        tab.setOnClickListener(v -> {
            if (activeTab != tabIndex) {
                activeTab = tabIndex;
                updateBottomNavSelection();
                renderActiveTab();
            }
        });

        View pill = new View(this);
        pill.setTag("pill");
        pill.setVisibility(View.GONE);
        tab.addView(pill, new FrameLayout.LayoutParams(0, 0));

        ImageView icon = new ImageView(this);
        icon.setTag("icon");
        icon.setImageResource(iconRes);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dp(22), dp(22));
        iconParams.gravity = Gravity.CENTER;
        tab.addView(icon, iconParams);

        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(0, dp(48), 1.0f);
        parent.addView(tab, tabParams);
    }

    private void updateBottomNavSelection() {
        if (bottomNavLayout == null) return;
        for (int i = 0; i < bottomNavLayout.getChildCount(); i++) {
            View child = bottomNavLayout.getChildAt(i);
            if (!(child instanceof FrameLayout)) continue;
            FrameLayout tab = (FrameLayout) child;
            ImageView icon = tab.findViewWithTag("icon");
            Object tagVal = tab.getTag();
            int tabIndex = (tagVal instanceof Integer) ? (Integer) tagVal : i;

            boolean selected = (tabIndex == activeTab);
            int color = selected ? Color.WHITE : Color.parseColor("#71717A");
            if (icon != null) {
                icon.setColorFilter(color);
                if (selected) {
                    icon.setScaleX(1.05f);
                    icon.setScaleY(1.05f);
                } else {
                    icon.setScaleX(1.0f);
                    icon.setScaleY(1.0f);
                }
            }
        }
    }

    // -- Tab View Router (Cached & Zero-Recreation) ---------------------------

    private void renderActiveTab() {
        updateBottomNavSelection();

        if (setupOverlayView != null && setupOverlayView.getVisibility() == View.VISIBLE) {
            setChromeVisibilityForSetup(true);
        } else {
            if (headerBar != null) {
                headerBar.setVisibility(activeTab == 0 ? View.VISIBLE : View.GONE);
            }
            if (bottomNavLayout != null) {
                bottomNavLayout.setVisibility(View.VISIBLE);
            }
            if (navDivider != null) {
                navDivider.setVisibility(View.VISIBLE);
            }
        }
        updateContentInsetsForTab();

        if (cachedHomeView != null) cachedHomeView.setVisibility(activeTab == 0 ? View.VISIBLE : View.GONE);
        if (cachedActivityView != null) cachedActivityView.setVisibility(activeTab == 2 ? View.VISIBLE : View.GONE);
        if (cachedSettingsView != null) cachedSettingsView.setVisibility(activeTab == 3 ? View.VISIBLE : View.GONE);
        if (cachedLogsView != null) cachedLogsView.setVisibility(activeTab == 4 ? View.VISIBLE : View.GONE);

        if (activeTab == 0) {
            refreshLanAddress();
            refreshHomeAccountsUI();
        } else if (activeTab == 2) {
            updateLogLevelChips();
            refreshUnifiedLogsDisplay();
            if (autoScrollEnabled && logsScrollView != null) {
                logsScrollView.postDelayed(() -> logsScrollView.fullScroll(View.FOCUS_DOWN), 30);
            }
        } else if (activeTab == 3) {
            updateStorageInfoText();
            refreshRuntimeStatusUI();
            refreshPermissionsUI();
            UpdateManager uMgr = UpdateManager.getInstance(this);
            if (uMgr.getCurrentState() == UpdateManager.State.IDLE) {
                uMgr.checkForUpdates(this, false);
            }
            refreshUpdateUI();
            refreshKillTrackerUI();
        } else if (activeTab == 4) {
            refreshUnifiedLogsDisplay();
            if (autoScrollEnabled && logsScrollView != null) {
                logsScrollView.post(() -> logsScrollView.fullScroll(View.FOCUS_DOWN));
            }
        }

        if (activeTab == 2 || activeTab == 4 || (setupOverlayView != null && setupOverlayView.getVisibility() == View.VISIBLE)) {
            controller.addLogListener(this);
        } else {
            controller.removeLogListener(this);
            logUpdateHandler.removeCallbacksAndMessages(null);
            logUpdatePending = false;
        }

        renderCurrentState();
    }

    // -- Dedicated Full-Screen Setup & Extraction Screen -----------------------

    private void setChromeVisibilityForSetup(boolean setupActive) {
        if (setupActive) {
            if (headerBar != null) headerBar.setVisibility(View.GONE);
            if (headerProgressBar != null) headerProgressBar.setVisibility(View.GONE);
            if (headerStatusBanner != null) headerStatusBanner.setVisibility(View.GONE);
            if (bottomNavLayout != null) bottomNavLayout.setVisibility(View.GONE);
            if (navDivider != null) navDivider.setVisibility(View.GONE);
        } else {
            if (bottomNavLayout != null) bottomNavLayout.setVisibility(View.VISIBLE);
            if (navDivider != null) navDivider.setVisibility(View.VISIBLE);
            if (headerBar != null) headerBar.setVisibility(activeTab == 0 ? View.VISIBLE : View.GONE);
            updateContentInsetsForTab();
        }
    }

    private View buildSetupOverlay() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setSmoothScrollingEnabled(true);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(getBgColor());
        scroll.setVisibility(JellyfinBootstrapper.isInitialized(this) ? View.GONE : View.VISIBLE);

        setupOverlayContainer = new LinearLayout(this);
        setupOverlayContainer.setOrientation(LinearLayout.VERTICAL);
        setupOverlayContainer.setGravity(Gravity.CENTER_HORIZONTAL);
        int topPad = statusBarInsetTop > 0 ? statusBarInsetTop + dp(28) : dp(48);
        int btmPad = statusBarInsetBottom > 0 ? statusBarInsetBottom + dp(24) : dp(32);
        setupOverlayContainer.setPadding(dp(24), topPad, dp(24), btmPad);
        LinearLayout container = setupOverlayContainer;

        // Setup Brand Logo with subtle glow / accent tint
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_fishbowl_logo);
        logo.setColorFilter(Color.WHITE);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(58), dp(58));
        logoParams.bottomMargin = dp(14);
        container.addView(logo, logoParams);

        // Setup Title
        TextView title = new TextView(this);
        title.setText("Pocketfin System Setup");
        title.setTextSize(20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(getPrimaryTextColor());
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        // Subtitle & Status Details
        setupDetailText = new TextView(this);
        setupDetailText.setText("Preparing runtime environment...");
        setupDetailText.setTextSize(12.5f);
        setupDetailText.setTextColor(getSecondaryTextColor());
        setupDetailText.setGravity(Gravity.CENTER);
        setupDetailText.setPadding(0, dp(6), 0, dp(18));
        container.addView(setupDetailText);

        // Progress Card Container
        LinearLayout progressCard = new LinearLayout(this);
        progressCard.setOrientation(LinearLayout.VERTICAL);
        progressCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        progressCard.setBackground(createBorderedRoundedDrawable(getSurfaceColor(), getBorderColor(), dp(1), dp(12)));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(12);
        progressCard.setLayoutParams(cardParams);

        // Top Row with Stage Label & Percentage
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblProgress = new TextView(this);
        lblProgress.setText("INSTALLATION & RUNTIME SETUP");
        lblProgress.setTextSize(11);
        lblProgress.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblProgress.setTextColor(getSecondaryTextColor());
        topRow.addView(lblProgress, new LinearLayout.LayoutParams(0, -2, 1.0f));

        setupProgressText = new TextView(this);
        setupProgressText.setText("0%");
        setupProgressText.setTextSize(15);
        setupProgressText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        setupProgressText.setTextColor(getAccentColor());
        topRow.addView(setupProgressText);

        progressCard.addView(topRow);

        // Dynamic Setup Progress Bar
        setupProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        setupProgressBar.setMax(100);
        setupProgressBar.setProgress(0);
        setupProgressBar.setIndeterminate(false);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(-1, dp(8));
        pbParams.topMargin = dp(10);
        pbParams.bottomMargin = dp(14);
        progressCard.addView(setupProgressBar, pbParams);

        // Granular Element Stage Rows
        TextView row1 = createSetupCheckItem("1. Recombining split package archives (asset chunks)");
        row1.setTag("setup_step_1");
        progressCard.addView(row1);

        TextView row2 = createSetupCheckItem("2. Extracting Pocketfin & Jellyfin Core 12.3.0 ARM64 runtime");
        row2.setTag("setup_step_2");
        progressCard.addView(row2);

        TextView row3 = createSetupCheckItem("3. Unpacking Microsoft .NET 10 & FFmpeg 7.1.4 transcoder");
        row3.setTag("setup_step_3");
        progressCard.addView(row3);

        TextView row4 = createSetupCheckItem("4. Configuring POSIX permissions & system libraries");
        row4.setTag("setup_step_4");
        progressCard.addView(row4);

        TextView row5 = createSetupCheckItem("5. Verifying server binaries & service readiness");
        row5.setTag("setup_step_5");
        progressCard.addView(row5);

        container.addView(progressCard);

        // Pre-Flight Diagnostics Card (Shown on first install)
        LinearLayout setupDiagCard = new LinearLayout(this);
        setupDiagCard.setOrientation(LinearLayout.VERTICAL);
        setupDiagCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        setupDiagCard.setBackground(createBorderedRoundedDrawable(Color.parseColor("#0B0D12"), Color.parseColor("#1B222C"), dp(1), dp(12)));
        LinearLayout.LayoutParams sdcParams = new LinearLayout.LayoutParams(-1, -2);
        sdcParams.bottomMargin = dp(12);
        setupDiagCard.setLayoutParams(sdcParams);

        TextView sdcTitle = new TextView(this);
        sdcTitle.setText("SYSTEM & PORT PRE-FLIGHT CHECK");
        sdcTitle.setTextSize(11);
        sdcTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        sdcTitle.setTextColor(Color.parseColor("#38BDF8"));
        setupDiagCard.addView(sdcTitle);

        TextView sdcDetails = new TextView(this);
        String abiStr = Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
        sdcDetails.setText("• Architecture: " + abiStr + " (64-bit)\n• Core Port 8096: Probing...");
        sdcDetails.setTextSize(11);
        sdcDetails.setTypeface(Typeface.MONOSPACE);
        sdcDetails.setTextColor(Color.parseColor("#D4D4D8"));
        sdcDetails.setPadding(0, dp(4), 0, 0);
        setupDiagCard.addView(sdcDetails);

        new Thread(() -> {
            boolean coreFree = false;
            try (java.net.ServerSocket ss = new java.net.ServerSocket()) {
                ss.setReuseAddress(true);
                ss.bind(new java.net.InetSocketAddress("127.0.0.1", 8096));
                coreFree = true;
            } catch (Throwable t) {
                coreFree = (controller != null && controller.isRunning());
            }
            final String coreStatus = coreFree ? "Available" : "Port Conflict (In Use)";
            runOnUiThread(() -> {
                sdcDetails.setText("• Architecture: " + abiStr + " (64-bit)\n• Core Port 8096: " + coreStatus);
            });
        }).start();

        container.addView(setupDiagCard);

        // Required Permissions Onboarding Card
        container.addView(buildSetupPermissionsCard());

        // Live Log Preview Box
        LinearLayout logCard = new LinearLayout(this);
        logCard.setOrientation(LinearLayout.VERTICAL);
        logCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        logCard.setBackground(createBorderedRoundedDrawable(Color.parseColor("#08090C"), getBorderColor(), dp(1), dp(10)));
        LinearLayout.LayoutParams logCardParams = new LinearLayout.LayoutParams(-1, -2);
        logCardParams.bottomMargin = dp(12);
        logCard.setLayoutParams(logCardParams);

        TextView logTitle = new TextView(this);
        logTitle.setText("LIVE EXTRACTION LOG");
        logTitle.setTextSize(11);
        logTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        logTitle.setTextColor(getSecondaryTextColor());
        logTitle.setPadding(0, 0, 0, dp(4));
        logCard.addView(logTitle);

        setupLogSummaryText = new TextView(this);
        setupLogSummaryText.setText("Initializing unpacker engine...");
        setupLogSummaryText.setTextSize(11);
        setupLogSummaryText.setTypeface(Typeface.MONOSPACE);
        setupLogSummaryText.setTextColor(Color.parseColor("#10B981"));
        setupLogSummaryText.setMaxLines(4);
        setupLogSummaryText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        logCard.addView(setupLogSummaryText);

        container.addView(logCard);

        // Advisory Note
        TextView note = new TextView(this);
        note.setText("Please keep Pocketfin open while runtime extraction completes.\nThis setup process only runs once.");
        note.setTextSize(11.5f);
        note.setTextColor(getSecondaryTextColor());
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(8), 0, dp(8), dp(14));
        container.addView(note);

        // Continue to FishBowl button (Shown when setup is completed or previewed)
        setupDismissBtn = createPixelButton("CONTINUE TO POCKETFIN", getAccentColor(), Color.WHITE);
        setupDismissBtn.setFocusable(true);
        setupDismissBtn.setFocusableInTouchMode(true);
        setupDismissBtn.setOnClickListener(v -> {
            isSetupOverlayManuallyOpened = false;
            if (setupDismissBtn != null) {
                setupDismissBtn.setVisibility(View.GONE);
            }
            setupOverlayView.setVisibility(View.GONE);
            setChromeVisibilityForSetup(false);
            renderActiveTab();
        });
        setupDismissBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams pDismiss = new LinearLayout.LayoutParams(-1, dp(40));
        pDismiss.bottomMargin = dp(8);
        container.addView(setupDismissBtn, pDismiss);

        // Retry & Reinstall Buttons (Shown only if failure occurs)
        setupRetryBtn = createPixelButton("RETRY SETUP", getAccentColor(), Color.WHITE);
        setupRetryBtn.setOnClickListener(v -> {
            setupRetryBtn.setVisibility(View.GONE);
            triggerServerAction(JellyfinServerService.ACTION_START);
            controller.reinstallRuntime(this);
        });
        setupRetryBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams pRetry = new LinearLayout.LayoutParams(-1, dp(40));
        pRetry.bottomMargin = dp(8);
        container.addView(setupRetryBtn, pRetry);

        Button setupReinstallBtn = createPixelButton("CLEAN REINSTALL", Color.parseColor("#455A64"), Color.WHITE);
        setupReinstallBtn.setOnClickListener(v -> showReinstallConfirmation());
        setupReinstallBtn.setTag("setup_reinstall_btn");
        setupReinstallBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams pReinst = new LinearLayout.LayoutParams(-1, dp(40));
        pReinst.bottomMargin = dp(8);
        container.addView(setupReinstallBtn, pReinst);

        scroll.addView(container);
        return scroll;
    }

    private View buildSetupPermissionsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#0B0D12"), Color.parseColor("#1B222C"), dp(1), dp(12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText("REQUIRED PERMISSIONS ONBOARDING");
        title.setTextSize(11);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#38BDF8"));
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Grant permissions now to enable 24/7 background streaming and external drive access.");
        sub.setTextSize(10.5f);
        sub.setTextColor(Color.parseColor("#71717A"));
        sub.setPadding(0, dp(2), 0, dp(8));
        card.addView(sub);

        // Row 1: Storage
        setupPermStorageBadge = new TextView(this);
        card.addView(buildSetupPermItem(
                "All Files & Media Access",
                "Internal & external media drives",
                setupPermStorageBadge,
                v -> com.fishbowl.app.permissions.AppPermissionManager.requestStorage(this)
        ));
        card.addView(createSettingsDivider());

        // Row 2: Battery Optimization
        setupPermBatteryBadge = new TextView(this);
        card.addView(buildSetupPermItem(
                "Battery Optimization Exemption",
                "Continuous playback when screen is off",
                setupPermBatteryBadge,
                v -> com.fishbowl.app.permissions.AppPermissionManager.requestBatteryOptimizationExemption(this)
        ));
        card.addView(createSettingsDivider());

        // Row 3: Notifications
        setupPermNotifBadge = new TextView(this);
        card.addView(buildSetupPermItem(
                "Foreground Notifications",
                "System service protection & status",
                setupPermNotifBadge,
                v -> com.fishbowl.app.permissions.AppPermissionManager.requestNotification(this)
        ));
        card.addView(createSettingsDivider());

        // Row 4: OEM Autostart
        setupPermOemBadge = new TextView(this);
        setupPermOemBadge.setText("CONFIGURE");
        setupPermOemBadge.setTextColor(Color.parseColor("#F59E0B"));
        setupPermOemBadge.setBackground(createRoundedDrawable(Color.parseColor("#3A2E1A"), dp(6)));
        setupPermOemBadge.setPadding(dp(6), dp(2), dp(6), dp(2));
        setupPermOemBadge.setTextSize(9f);
        setupPermOemBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        card.addView(buildSetupPermItem(
                "OEM Autostart & Background Survival",
                "Power manager settings (Vivo, Xiaomi, Samsung)",
                setupPermOemBadge,
                v -> com.fishbowl.app.permissions.AppPermissionManager.openOemBackgroundSettings(this)
        ));

        // Grant All Button
        setupBtnGrantAll = createPixelButton("GRANT ALL PERMISSIONS", getAccentColor(), Color.WHITE);
        setupBtnGrantAll.setTextSize(10.5f);
        setupBtnGrantAll.setOnClickListener(v -> com.fishbowl.app.permissions.AppPermissionManager.grantNextUngrantedPermission(this));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(-1, dp(36));
        btnLp.topMargin = dp(10);
        card.addView(setupBtnGrantAll, btnLp);

        refreshPermissionsUI();
        return card;
    }

    private View buildSetupPermItem(String title, String desc, TextView badge, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(12f);
        t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        t.setTextColor(Color.WHITE);
        textCol.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(10f);
        d.setTextColor(Color.parseColor("#71717A"));
        textCol.addView(d);

        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        badge.setTextSize(9f);
        badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        row.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        return row;
    }

    private TextView createSetupCheckItem(String text) {
        TextView tv = new TextView(this);
        tv.setText("○  " + text);
        tv.setTextSize(12);
        tv.setTextColor(getSecondaryTextColor());
        tv.setPadding(0, dp(4), 0, dp(4));
        return tv;
    }

    private void ensureBootstrapStartedIfNeeded() {
        if (controller == null) return;
        boolean initialized = JellyfinBootstrapper.isInitialized(this);
        if (!initialized) {
            JellyfinController.State state = controller.getState();
            String lastErr = JellyfinBootstrapper.getLastError();
            boolean hasFailed = (state == JellyfinController.State.FAILED || state == JellyfinController.State.CRASHED)
                    || (lastErr != null && !lastErr.isEmpty() && state != JellyfinController.State.INITIALIZING && state != JellyfinController.State.STARTING);
            if (!hasFailed && state != JellyfinController.State.INITIALIZING && state != JellyfinController.State.STARTING) {
                Log.i(TAG, "ensureBootstrapStartedIfNeeded: initiating automatic Jellyfin runtime extraction & stack start");
                triggerServerAction(JellyfinServerService.ACTION_START);
                controller.start(getApplicationContext());
            }
        }
    }

    public void showSetupOverlay(boolean allowDismiss) {
        if (setupOverlayView == null) return;
        isSetupOverlayManuallyOpened = allowDismiss;
        setChromeVisibilityForSetup(true);
        if (setupDismissBtn != null) {
            boolean showDismiss = (allowDismiss || JellyfinBootstrapper.isInitialized(this));
            setupDismissBtn.setVisibility(showDismiss ? View.VISIBLE : View.GONE);
            if (showDismiss) {
                setupDismissBtn.post(() -> setupDismissBtn.requestFocus());
            }
        }
        setupOverlayView.setVisibility(View.VISIBLE);
        setupOverlayView.bringToFront();
        refreshPermissionsUI();
        renderSetupOverlayState();
    }

    private void renderSetupOverlayState() {
        if (setupOverlayView == null || controller == null) return;

        JellyfinController.State state = controller.getState();
        boolean initialized = JellyfinBootstrapper.isInitialized(this);
        boolean isInitializing = (state == JellyfinController.State.INITIALIZING);
        boolean isStarting = (state == JellyfinController.State.STARTING);
        boolean isRunning = (state == JellyfinController.State.RUNNING);
        boolean isFailed = (state == JellyfinController.State.FAILED || state == JellyfinController.State.CRASHED);

        // Overlay is visible ONLY when uninitialized, or manually opened from settings
        boolean showOverlay = (!initialized && (isInitializing || !isRunning)) || isSetupOverlayManuallyOpened;

        if (!initialized && !isFailed && !isInitializing && !isStarting && !isRunning) {
            ensureBootstrapStartedIfNeeded();
        }

        if (!showOverlay) {
            setupOverlayView.setVisibility(View.GONE);
            setChromeVisibilityForSetup(false);
            if (setupDismissBtn != null) {
                setupDismissBtn.setVisibility(View.GONE);
            }
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            return;
        }

        setupOverlayView.setVisibility(View.VISIBLE);
        setChromeVisibilityForSetup(true);

        if (isInitializing || isStarting) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        setupOverlayView.bringToFront();

        int pct = controller.getBootstrapProgressPercent();
        String msg = controller.getBootstrapProgressMessage();
        String lastErr = JellyfinBootstrapper.getLastError();

        boolean hasFailed = isFailed || (lastErr != null && !lastErr.isEmpty() && !isInitializing && !isStarting);

        if (hasFailed) {
            // Setup failed state
            if (setupDetailText != null) {
                String errSummary = (lastErr != null && !lastErr.isEmpty()) ? lastErr : "Installation failed or incomplete.";
                setupDetailText.setText(errSummary + "\nTap RETRY SETUP or CLEAN REINSTALL to unpack fresh binaries.");
                setupDetailText.setTextColor(Color.parseColor("#E57373"));
            }
            if (setupProgressText != null) {
                setupProgressText.setText("FAILED");
                setupProgressText.setTextColor(Color.parseColor("#E57373"));
            }
            if (setupRetryBtn != null) {
                setupRetryBtn.setVisibility(View.VISIBLE);
                setupRetryBtn.setEnabled(true);
            }
            View reinstallBtn = setupOverlayView.findViewWithTag("setup_reinstall_btn");
            if (reinstallBtn != null) {
                reinstallBtn.setVisibility(View.VISIBLE);
                reinstallBtn.setEnabled(true);
            }
            if (setupDismissBtn != null) {
                setupDismissBtn.setVisibility(View.GONE);
            }
        } else {
            // Active extraction / verification state
            int displayPct = Math.max(isInitializing ? 5 : 0, pct);
            if (setupProgressBar != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    setupProgressBar.setProgress(displayPct, true);
                } else {
                    setupProgressBar.setProgress(displayPct);
                }
            }
            if (setupProgressText != null) {
                setupProgressText.setText(displayPct + "%");
                setupProgressText.setTextColor(getAccentColor());
            }
            if (setupDetailText != null) {
                String detail = (msg != null && !msg.isEmpty()) ? msg : (initialized ? "Runtime components fully verified & ready." : "Configuring runtime files...");
                setupDetailText.setText(detail);
                setupDetailText.setTextColor(initialized ? Color.parseColor("#10B981") : getSecondaryTextColor());
            }
            if (setupRetryBtn != null) {
                setupRetryBtn.setVisibility(View.GONE);
            }
            View reinstallBtn = setupOverlayView.findViewWithTag("setup_reinstall_btn");
            if (reinstallBtn != null) {
                reinstallBtn.setVisibility(View.GONE);
            }
            if (setupDismissBtn != null) {
                boolean showDismiss = (initialized || isSetupOverlayManuallyOpened);
                setupDismissBtn.setVisibility(showDismiss ? View.VISIBLE : View.GONE);
                if (showDismiss) {
                    setupDismissBtn.post(() -> setupDismissBtn.requestFocus());
                }
            }

            // Update stage rows
            updateSetupStageItem("setup_step_1", "1. Recombining split package archives (asset chunks)", pct >= 35 || initialized, pct > 0 && pct < 35);
            updateSetupStageItem("setup_step_2", "2. Extracting Pocketfin & Jellyfin Core 12.3.0 ARM64 runtime", pct >= 65 || initialized, pct >= 35 && pct < 65);
            updateSetupStageItem("setup_step_3", "3. Unpacking Microsoft .NET 10 & FFmpeg 7.1.4 transcoder", pct >= 88 || initialized, pct >= 65 && pct < 88);
            updateSetupStageItem("setup_step_4", "4. Configuring POSIX permissions & system libraries", pct >= 95 || initialized, pct >= 88 && pct < 95);
            updateSetupStageItem("setup_step_5", "5. Verifying server binaries & service readiness", initialized || pct == 100, pct >= 95 && !initialized);
        }

        if (setupLogSummaryText != null) {
            String logs = controller.getLogs();
            if (logs != null && !logs.isEmpty()) {
                String[] lines = logs.split("\n");
                int start = Math.max(0, lines.length - 4);
                StringBuilder lastFew = new StringBuilder();
                for (int i = start; i < lines.length; i++) {
                    if (lines[i].trim().isEmpty()) continue;
                    if (lastFew.length() > 0) lastFew.append("\n");
                    lastFew.append(lines[i].trim());
                }
                setupLogSummaryText.setText(lastFew.toString());
            }
        }
    }

    private void updateSetupStageItem(String tag, String label, boolean completed, boolean active) {
        if (setupOverlayView == null) return;
        TextView tv = setupOverlayView.findViewWithTag(tag);
        if (tv == null) return;
        if (completed) {
            tv.setText("✓  " + label);
            tv.setTextColor(Color.parseColor("#10B981"));
        } else if (active) {
            tv.setText("●  " + label);
            tv.setTextColor(getWarningColor());
        } else {
            tv.setText("○  " + label);
            tv.setTextColor(getSecondaryTextColor());
        }
    }

    // -- Tab 0: Home (Dashboard & Server Controls) ------------------------------

    private View buildHomeTab() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getBgColor());

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setSmoothScrollingEnabled(true);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(getBgColor());
        // Bottom padding ensures content scrolls completely clear of the docked action bar
        scroll.setPadding(dp(20), dp(16), dp(20), dp(130));
        scroll.setClipToPadding(false);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        // 0. Dynamic Emergency Password Reset Banner (Appears only during active reset, auto-hides after 5m)
        homePasswordResetBanner = buildHomePasswordResetBanner();
        layout.addView(homePasswordResetBanner);

        // 1. Hero Status Section (Clean, Unboxed)
        layout.addView(buildServerHeroSection());

        // Gap dp(14) - tightened to eliminate dead void space
        layout.addView(createSectionSpacer(dp(14)));

        // 2. Client Streaming IPs & Linked Account (Seamless Borderless Rows)
        layout.addView(buildClientStreamingIpsSection());

        // Gap dp(32)
        layout.addView(createSectionSpacer());

        // 3. Services Control Plane (Horizontal Icon Row)
        layout.addView(buildHomeToolsSection());

        // 4. Dynamic Alerts (Startup Progress Card & Error Diagnostic Card)
        startupProgressCard = buildRealStartupProgressCard();
        layout.addView(startupProgressCard);

        errorDiagnosticCard = buildErrorDiagnosticCard();
        layout.addView(errorDiagnosticCard);

        scroll.addView(layout);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Docked Server Controls at Bottom
        homeActionDock = buildHomeActionDock();
        FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockParams.gravity = Gravity.BOTTOM;
        root.addView(homeActionDock, dockParams);

        return root;
    }

    private View buildHomePasswordResetBanner() {
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setPadding(dp(16), dp(14), dp(16), dp(14));
        banner.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#1C1917"),
                Color.parseColor("#EF4444"),
                dp(1),
                dp(12)
        ));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        banner.setLayoutParams(lp);
        banner.setVisibility(View.GONE); // ONLY visible when reset is active

        // Top Header Row
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("EMERGENCY PASSWORD RESET ACTIVE");
        title.setTextSize(11f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#F87171"));
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));

        resetBannerTimerText = new TextView(this);
        resetBannerTimerText.setText("Expires in 05:00");
        resetBannerTimerText.setTextSize(10f);
        resetBannerTimerText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        resetBannerTimerText.setTextColor(Color.parseColor("#EF4444"));
        resetBannerTimerText.setPadding(dp(6), dp(2), dp(6), dp(2));
        resetBannerTimerText.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#450A0A"), Color.parseColor("#DC2626"), dp(1), dp(4)));
        top.addView(resetBannerTimerText);

        banner.addView(top);

        // Target user row
        resetBannerUserText = new TextView(this);
        resetBannerUserText.setText("Password reset requested on Jellyfin Web client.");
        resetBannerUserText.setTextSize(11.5f);
        resetBannerUserText.setTextColor(Color.parseColor("#D4D4D8"));
        resetBannerUserText.setPadding(0, dp(6), 0, dp(6));
        banner.addView(resetBannerUserText);

        // PIN display box
        LinearLayout pinBox = new LinearLayout(this);
        pinBox.setOrientation(LinearLayout.VERTICAL);
        pinBox.setGravity(Gravity.CENTER);
        pinBox.setPadding(dp(12), dp(8), dp(12), dp(8));
        pinBox.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#09090B"), Color.parseColor("#7F1D1D"), dp(1), dp(8)));
        LinearLayout.LayoutParams pinBoxLp = new LinearLayout.LayoutParams(-1, -2);
        pinBoxLp.topMargin = dp(4);
        pinBoxLp.bottomMargin = dp(10);
        pinBox.setLayoutParams(pinBoxLp);

        TextView lblPin = new TextView(this);
        lblPin.setText("ONE-TIME RESET PIN CODE");
        lblPin.setTextSize(9f);
        lblPin.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lblPin.setTextColor(Color.parseColor("#A1A1AA"));
        lblPin.setLetterSpacing(0.08f);
        pinBox.addView(lblPin);

        resetBannerPinText = new TextView(this);
        resetBannerPinText.setText("----");
        resetBannerPinText.setTextSize(24f);
        resetBannerPinText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        resetBannerPinText.setTextColor(Color.parseColor("#FCA5A5"));
        resetBannerPinText.setLetterSpacing(0.2f);
        resetBannerPinText.setPadding(0, dp(4), 0, dp(2));
        pinBox.addView(resetBannerPinText);

        banner.addView(pinBox);

        // Action Buttons Row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        Button btnCopyPin = createPixelButton("COPY PIN", Color.parseColor("#DC2626"), Color.WHITE);
        btnCopyPin.setTextSize(10f);
        btnCopyPin.setOnClickListener(v -> {
            CharSequence pin = resetBannerPinText.getText();
            if (pin != null && !pin.toString().contains("-")) {
                copyUrlToClipboard("Reset PIN", pin.toString().trim());
            }
        });
        btnRow.addView(btnCopyPin, new LinearLayout.LayoutParams(0, dp(34), 1.0f));

        View gap = new View(this);
        btnRow.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));

        Button btnOpenReset = createPixelButton("OPEN RESET PAGE", Color.parseColor("#27272A"), Color.WHITE);
        btnOpenReset.setTextSize(10f);
        btnOpenReset.setOnClickListener(v -> {
            String resetUrl = "http://127.0.0.1:8096/web/index.html#!/forgotpasswordpin.html";
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(resetUrl));
                startActivity(i);
            } catch (Throwable t) {
                copyUrlToClipboard("Reset URL", resetUrl);
            }
        });
        btnRow.addView(btnOpenReset, new LinearLayout.LayoutParams(0, dp(34), 1.0f));

        View gap2 = new View(this);
        btnRow.addView(gap2, new LinearLayout.LayoutParams(dp(8), 1));

        Button btnDismiss = createPixelButton("DISMISS", Color.parseColor("#18181B"), Color.parseColor("#A1A1AA"));
        btnDismiss.setTextSize(10f);
        btnDismiss.setOnClickListener(v -> {
            PasswordResetManager.clearActiveResetInfo();
            updatePasswordResetBanner(null);
        });
        btnRow.addView(btnDismiss, new LinearLayout.LayoutParams(0, dp(34), 0.8f));

        banner.addView(btnRow);
        return banner;
    }

    private void updatePasswordResetBanner(PasswordResetManager.ActiveResetInfo info) {
        if (homePasswordResetBanner == null) return;
        if (resetBannerCountdownRunnable != null) {
            resetBannerCountdownHandler.removeCallbacks(resetBannerCountdownRunnable);
            resetBannerCountdownRunnable = null;
        }

        if (info == null || info.isExpired()) {
            homePasswordResetBanner.setVisibility(View.GONE);
            return;
        }

        homePasswordResetBanner.setVisibility(View.VISIBLE);
        if (resetBannerUserText != null) {
            String u = info.userName != null && !info.userName.isEmpty() ? info.userName : "Administrator";
            resetBannerUserText.setText("Password reset requested for user: " + u);
        }
        if (resetBannerPinText != null) {
            resetBannerPinText.setText(info.pin != null ? info.pin : "----");
        }

        resetBannerCountdownRunnable = new Runnable() {
            @Override
            public void run() {
                PasswordResetManager.ActiveResetInfo current = PasswordResetManager.getActiveResetInfo();
                if (current == null || current.isExpired()) {
                    homePasswordResetBanner.setVisibility(View.GONE);
                    return;
                }
                long remSec = current.getRemainingSeconds();
                long mins = remSec / 60;
                long secs = remSec % 60;
                if (resetBannerTimerText != null) {
                    resetBannerTimerText.setText(String.format(Locale.ROOT, "Expires in %02d:%02d", mins, secs));
                }
                if (remSec > 0) {
                    resetBannerCountdownHandler.postDelayed(this, 1000);
                } else {
                    homePasswordResetBanner.setVisibility(View.GONE);
                }
            }
        };
        resetBannerCountdownRunnable.run();
    }

    private void refreshHomeAccountsUI() {
        updateHomeLinkedAccountStatus();
    }

    private void updateHomeLinkedAccountStatus() {
        if (homeLinkedAccountValueText == null) return;
        bgExecutor.execute(() -> {
            List<com.fishbowl.app.security.FishbowlSecurityManager.JellyfinUserRecord> users =
                    com.fishbowl.app.security.FishbowlSecurityManager.getRegisteredUsers(this);
            runOnUiThread(() -> {
                if (homeLinkedAccountValueText == null) return;
                View dotAccount = (rowAccountView != null) ? rowAccountView.findViewWithTag("dot_account") : null;
                if (users == null || users.isEmpty()) {
                    cachedCleanAccountUsername = null;
                    homeLinkedAccountValueText.setText("No account configured");
                    homeLinkedAccountValueText.setTextColor(Color.parseColor("#71717A"));
                    setEndpointCopyState(btnCopyLinkedAccount, rowAccountView, dotAccount, false);
                } else {
                    StringBuilder sb = new StringBuilder();
                    StringBuilder cleanSb = new StringBuilder();
                    for (int i = 0; i < users.size(); i++) {
                        if (i > 0) {
                            sb.append(", ");
                            cleanSb.append(", ");
                        }
                        sb.append(users.get(i).getUsername());
                        cleanSb.append(users.get(i).getUsername());
                        if (users.get(i).isAdmin()) sb.append(" (Admin)");
                    }
                    cachedCleanAccountUsername = cleanSb.toString();
                    homeLinkedAccountValueText.setText(sb.toString());
                    homeLinkedAccountValueText.setTextColor(Color.parseColor("#E4E4E7"));
                    setEndpointCopyState(btnCopyLinkedAccount, rowAccountView, dotAccount, true);
                }
            });
        });
    }

    private View buildHomeActionDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.VERTICAL);
        dock.setBackgroundColor(getBgColor());

        // Hairline top border
        View topBorder = new View(this);
        topBorder.setBackgroundColor(Color.argb(10, 255, 255, 255));
        dock.addView(topBorder, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(20), dp(10), dp(20), dp(12));

        // Primary Action: OPEN JELLYFIN (White button, black text) or START SERVER
        btnOpenJellyfin = createPixelButton("OPEN JELLYFIN", Color.WHITE, Color.BLACK);
        LinearLayout.LayoutParams pOpen = new LinearLayout.LayoutParams(-1, dp(44));
        btnOpenJellyfin.setLayoutParams(pOpen);
        btnOpenJellyfin.setOnClickListener(v -> startActivity(new Intent(this, JellyfinWebActivity.class)));
        applyButtonStyle(btnOpenJellyfin, "OPEN JELLYFIN", Color.WHITE, Color.BLACK, true);
        inner.addView(btnOpenJellyfin);

        btnStartServer = createPixelButton("START SERVER", Color.WHITE, Color.BLACK);
        LinearLayout.LayoutParams pStart = new LinearLayout.LayoutParams(-1, dp(44));
        btnStartServer.setLayoutParams(pStart);
        btnStartServer.setOnClickListener(v -> {
            long now = SystemClock.elapsedRealtime();
            if (now - lastButtonActionTimestamp < BUTTON_DEBOUNCE_MS) return;
            lastButtonActionTimestamp = now;
            errorCardDismissed = false;

            applyButtonStyle(btnStartServer, "STARTING SERVER...", Color.parseColor("#27272A"), Color.parseColor("#F59E0B"), false);
            if (btnStopServer != null) btnStopServer.setEnabled(false);
            if (btnRestartServer != null) btnRestartServer.setEnabled(false);
            controller.start(getApplicationContext());
            triggerServerAction(JellyfinServerService.ACTION_START_JELLYFIN);
        });
        applyButtonStyle(btnStartServer, "START SERVER", Color.WHITE, Color.BLACK, true);
        inner.addView(btnStartServer);

        // Secondary Controls Row: [Restart] and [Stop] side-by-side
        LinearLayout subControls = new LinearLayout(this);
        subControls.setOrientation(LinearLayout.HORIZONTAL);
        subControls.setBaselineAligned(false);
        LinearLayout.LayoutParams pSub = new LinearLayout.LayoutParams(-1, -2);
        pSub.topMargin = dp(8);
        subControls.setLayoutParams(pSub);

        btnRestartServer = createPixelButton("Restart", Color.TRANSPARENT, Color.WHITE);
        btnRestartServer.setOnClickListener(v -> {
            long now = SystemClock.elapsedRealtime();
            if (now - lastButtonActionTimestamp < BUTTON_DEBOUNCE_MS) return;
            lastButtonActionTimestamp = now;
            errorCardDismissed = false;

            applyDockButtonStyle(btnRestartServer, "Restarting...", Color.parseColor("#27272A"), Color.parseColor("#A1A1AA"), R.drawable.ic_restart, false);
            if (btnStartServer != null) btnStartServer.setEnabled(false);
            if (btnStopServer != null) btnStopServer.setEnabled(false);
            controller.stop();
            triggerServerAction(JellyfinServerService.ACTION_STOP_JELLYFIN);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                controller.start(getApplicationContext());
                triggerServerAction(JellyfinServerService.ACTION_START_JELLYFIN);
            }, 1600);
        });
        applyDockButtonStyle(btnRestartServer, "Restart", Color.parseColor("#27272A"), Color.WHITE, R.drawable.ic_restart, true);
        LinearLayout.LayoutParams lpRestart = new LinearLayout.LayoutParams(0, dp(44), 1.0f);
        lpRestart.rightMargin = dp(4);
        subControls.addView(btnRestartServer, lpRestart);

        btnStopServer = createPixelButton("Stop", Color.TRANSPARENT, Color.WHITE);
        btnStopServer.setOnClickListener(v -> {
            long now = SystemClock.elapsedRealtime();
            if (now - lastButtonActionTimestamp < BUTTON_DEBOUNCE_MS) return;
            lastButtonActionTimestamp = now;

            applyDockButtonStyle(btnStopServer, "Stopping...", Color.parseColor("#3F1D24"), Color.parseColor("#F43F5E"), R.drawable.ic_stop, false);
            if (btnStartServer != null) btnStartServer.setEnabled(false);
            if (btnRestartServer != null) btnRestartServer.setEnabled(false);
            controller.stop();
            triggerServerAction(JellyfinServerService.ACTION_STOP_JELLYFIN);
        });
        applyDockButtonStyle(btnStopServer, "Stop", Color.parseColor("#E11D48"), Color.WHITE, R.drawable.ic_stop, true);
        LinearLayout.LayoutParams lpStop = new LinearLayout.LayoutParams(0, dp(44), 1.0f);
        lpStop.leftMargin = dp(4);
        subControls.addView(btnStopServer, lpStop);

        inner.addView(subControls);

        // Emergency action buttons (hidden by default)
        btnResetCrash = createPixelButton("RESET CRASH LOOP", getDangerColor(), Color.WHITE);
        btnResetCrash.setOnClickListener(v -> {
            long now = SystemClock.elapsedRealtime();
            if (now - lastButtonActionTimestamp < BUTTON_DEBOUNCE_MS) return;
            lastButtonActionTimestamp = now;
            controller.resetCrashLoop(this);
        });
        btnResetCrash.setVisibility(View.GONE);
        LinearLayout.LayoutParams pCrash = new LinearLayout.LayoutParams(-1, dp(38));
        pCrash.topMargin = dp(6);
        inner.addView(btnResetCrash, pCrash);

        btnReinstallRuntime = createPixelButton("REINSTALL RUNTIME", Color.parseColor("#455A64"), Color.WHITE);
        btnReinstallRuntime.setOnClickListener(v -> showReinstallConfirmation());
        btnReinstallRuntime.setVisibility(View.GONE);
        LinearLayout.LayoutParams pReinstall = new LinearLayout.LayoutParams(-1, dp(38));
        pReinstall.topMargin = dp(6);
        inner.addView(btnReinstallRuntime, pReinstall);

        dock.addView(inner);
        return dock;
    }

    private View buildServerHealthCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(createCardDrawable(getSurfaceColor(), dp(14)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        card.setLayoutParams(params);

        TextView header = new TextView(this);
        header.setText("STORAGE & PLAYBACK STATUS");
        header.setTextSize(10);
        header.setLetterSpacing(0.08f);
        header.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        header.setTextColor(getSecondaryTextColor());
        header.setPadding(0, 0, 0, dp(10));
        card.addView(header);

        // Row 1: Client Playback & Direct Stream Status
        LinearLayout rowStatus = new LinearLayout(this);
        rowStatus.setOrientation(LinearLayout.HORIZONTAL);
        rowStatus.setGravity(Gravity.CENTER_VERTICAL);
        TextView lblStatus = new TextView(this);
        lblStatus.setText("CLIENT PLAYBACK");
        lblStatus.setTextSize(10);
        lblStatus.setLetterSpacing(0.06f);
        lblStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblStatus.setTextColor(getSecondaryTextColor());
        rowStatus.addView(lblStatus, new LinearLayout.LayoutParams(0, -2, 1.0f));

        transcodeActiveBadge = new TextView(this);
        transcodeActiveBadge.setText("● IDLE / DIRECT PLAY");
        transcodeActiveBadge.setTextSize(11);
        transcodeActiveBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        transcodeActiveBadge.setTextColor(getSuccessColor());
        rowStatus.addView(transcodeActiveBadge);
        card.addView(rowStatus);

        transcodeDetailsText = new TextView(this);
        transcodeDetailsText.setText("Direct stream ready (0% phone CPU load for client devices)");
        transcodeDetailsText.setTextSize(11.5f);
        transcodeDetailsText.setTextColor(getSecondaryTextColor());
        transcodeDetailsText.setPadding(0, dp(4), 0, dp(6));
        card.addView(transcodeDetailsText);

        // Hairline Divider
        View d1 = new View(this);
        d1.setBackgroundColor(getBorderColor());
        LinearLayout.LayoutParams pD1 = new LinearLayout.LayoutParams(-1, dp(1));
        pD1.topMargin = dp(10);
        pD1.bottomMargin = dp(10);
        card.addView(d1, pD1);

        // Row 2: Internal Storage
        LinearLayout rowStorage = new LinearLayout(this);
        rowStorage.setOrientation(LinearLayout.HORIZONTAL);
        rowStorage.setGravity(Gravity.CENTER_VERTICAL);
        TextView lblStorage = new TextView(this);
        lblStorage.setText("INTERNAL STORAGE");
        lblStorage.setTextSize(10);
        lblStorage.setLetterSpacing(0.06f);
        lblStorage.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblStorage.setTextColor(getSecondaryTextColor());
        rowStorage.addView(lblStorage, new LinearLayout.LayoutParams(0, -2, 1.0f));

        healthStorageText = new TextView(this);
        healthStorageText.setText("Checking...");
        healthStorageText.setTextSize(12);
        healthStorageText.setTypeface(Typeface.MONOSPACE);
        healthStorageText.setTextColor(getPrimaryTextColor());
        rowStorage.addView(healthStorageText);
        card.addView(rowStorage);

        // Hairline Divider
        View d2 = new View(this);
        d2.setBackgroundColor(getBorderColor());
        LinearLayout.LayoutParams pD2 = new LinearLayout.LayoutParams(-1, dp(1));
        pD2.topMargin = dp(10);
        pD2.bottomMargin = dp(10);
        card.addView(d2, pD2);

        // Row 3: External Storage (USB OTG)
        healthExternalStorageRow = new LinearLayout(this);
        ((LinearLayout) healthExternalStorageRow).setOrientation(LinearLayout.HORIZONTAL);
        ((LinearLayout) healthExternalStorageRow).setGravity(Gravity.CENTER_VERTICAL);
        TextView lblExt = new TextView(this);
        lblExt.setText("EXTERNAL USB STORAGE");
        lblExt.setTextSize(10);
        lblExt.setLetterSpacing(0.06f);
        lblExt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblExt.setTextColor(getSecondaryTextColor());
        ((LinearLayout) healthExternalStorageRow).addView(lblExt, new LinearLayout.LayoutParams(0, -2, 1.0f));

        healthExternalStorageText = new TextView(this);
        healthExternalStorageText.setText("Checking...");
        healthExternalStorageText.setTextSize(12);
        healthExternalStorageText.setTypeface(Typeface.MONOSPACE);
        healthExternalStorageText.setTextColor(getPrimaryTextColor());
        ((LinearLayout) healthExternalStorageRow).addView(healthExternalStorageText);
        card.addView(healthExternalStorageRow);

        // Manage Media Storage Button
        Button btnManageStorage = createPixelButton("MANAGE MEDIA STORAGE", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnManageStorage.setOnClickListener(v -> startActivity(new Intent(this, JellyfinStorageActivity.class)));
        LinearLayout.LayoutParams pBtn = new LinearLayout.LayoutParams(-1, dp(38));
        pBtn.topMargin = dp(12);
        card.addView(btnManageStorage, pBtn);

        return card;
    }

    private void refreshTranscodeCardUI() {
        if (transcodeEngineBadge == null) return;
        JellyfinEncodingConfig.EncodingOptions opts = JellyfinEncodingConfig.loadEncodingConfig(this);
        boolean isHw = JellyfinEncodingConfig.HW_ACCEL_MEDIACODEC.equalsIgnoreCase(opts.hardwareAccelerationType);
        transcodeEngineBadge.setText(isHw ? "Android MediaCodec (Hardware SoC)" : "ARM NEON SIMD (Multi-threaded Software)");
        transcodeEngineBadge.setTextColor(isHw ? Color.parseColor("#FFB74D") : getAccentColor());
    }

    private void refreshServerHealthUI() {
        if (healthStatusBadge == null && healthUptimeText == null && healthStorageText == null) return;
        bgExecutor.execute(() -> {
            JellyfinController.ServerHealth health = controller.getServerHealth();
            StorageDriveHelper.DriveInfo extDrive = StorageDriveHelper.getPrimaryExternalDrive(this);
            JellyfinEncodingConfig.EncodingOptions encOpts = JellyfinEncodingConfig.loadEncodingConfig(this);
            long freeMb = controller != null ? controller.getAvailableInternalStorageMb() : 500;

            runOnUiThread(() -> {
                if (healthStatusBadge != null) {
                    if (freeMb < 50) {
                        healthStatusBadge.setText("● STORAGE FULL");
                        healthStatusBadge.setTextColor(getDangerColor());
                        healthStatusBadge.setBackground(createBorderedRoundedDrawable(Color.argb(25, 244, 63, 94), Color.argb(60, 244, 63, 94), dp(1), dp(6)));
                    } else if (health.isHealthy) {
                        healthStatusBadge.setText("● HTTP 200");
                        healthStatusBadge.setTextColor(getSuccessColor());
                        healthStatusBadge.setBackground(createBorderedRoundedDrawable(Color.argb(25, 16, 185, 129), Color.argb(60, 16, 185, 129), dp(1), dp(6)));
                    } else if (controller.getState() == JellyfinController.State.RUNNING) {
                        healthStatusBadge.setText("● Responding");
                        healthStatusBadge.setTextColor(getWarningColor());
                        healthStatusBadge.setBackground(createBorderedRoundedDrawable(Color.argb(25, 245, 158, 11), Color.argb(60, 245, 158, 11), dp(1), dp(6)));
                    } else {
                        healthStatusBadge.setText("● Offline");
                        healthStatusBadge.setTextColor(getDangerColor());
                        healthStatusBadge.setBackground(createBorderedRoundedDrawable(Color.argb(25, 244, 63, 94), Color.argb(60, 244, 63, 94), dp(1), dp(6)));
                    }
                }
                if (healthDetailText != null) {
                    if (freeMb < 50) {
                        healthDetailText.setText("Critical: Device storage exhausted (<50 MB free)");
                        healthDetailText.setTextColor(getDangerColor());
                    } else if (health.isHealthy) {
                        healthDetailText.setText("All server subsystems active & listening on port 8096");
                        healthDetailText.setTextColor(getSuccessColor());
                    } else if (controller.getState() == JellyfinController.State.RUNNING) {
                        healthDetailText.setText("Server process running, polling HTTP endpoint...");
                        healthDetailText.setTextColor(getWarningColor());
                    } else {
                        healthDetailText.setText("Server process is stopped");
                        healthDetailText.setTextColor(getSecondaryTextColor());
                    }
                }
                if (healthUptimeText != null) {
                    long s = health.uptimeSeconds;
                    long h = s / 3600;
                    long m = (s % 3600) / 60;
                    long sec = s % 60;
                    String uptimeStr = (h > 0) ? String.format(Locale.ROOT, "%dh %dm %ds", h, m, sec)
                            : (m > 0) ? String.format(Locale.ROOT, "%dm %ds", m, sec)
                            : String.format(Locale.ROOT, "%ds", sec);
                    healthUptimeText.setText(uptimeStr);
                }
                if (healthStorageText != null) {
                    if (health.storageTotalMb > 0) {
                        double freeGb = health.storageFreeMb / 1024.0;
                        double totalGb = health.storageTotalMb / 1024.0;
                        healthStorageText.setText(String.format(Locale.ROOT, "%.1f GB free / %.1f GB", freeGb, totalGb));
                    } else {
                        healthStorageText.setText("N/A");
                    }
                }
                if (healthExternalStorageText != null) {
                    if (extDrive != null && extDrive.totalBytes > 0) {
                        String cap = StorageDriveHelper.formatCapacity(extDrive.freeBytes, extDrive.totalBytes);
                        healthExternalStorageText.setText(extDrive.name + " - " + cap);
                        healthExternalStorageText.setTextColor(getSuccessColor());
                    } else if (extDrive != null) {
                        healthExternalStorageText.setText(extDrive.name + " (Mounted)");
                        healthExternalStorageText.setTextColor(getSuccessColor());
                    } else {
                        healthExternalStorageText.setText("No external drive connected");
                        healthExternalStorageText.setTextColor(getSecondaryTextColor());
                    }
                }
                if (transcodeActiveBadge != null) {
                    if (health.isTranscodingActive) {
                        transcodeActiveBadge.setText("● TRANSCODING ACTIVE (" + health.activeTranscodeCount + " files)");
                        transcodeActiveBadge.setTextColor(getAccentColor());
                        if (transcodeDetailsText != null) {
                            transcodeDetailsText.setText("Active on-the-fly media transcoding to client");
                            transcodeDetailsText.setTextColor(getAccentColor());
                        }
                    } else {
                        transcodeActiveBadge.setText("● IDLE / DIRECT PLAY");
                        transcodeActiveBadge.setTextColor(getSuccessColor());
                    }
                }
                if (transcodeEngineBadge != null) {
                    boolean isHw = JellyfinEncodingConfig.HW_ACCEL_MEDIACODEC.equalsIgnoreCase(encOpts.hardwareAccelerationType);
                    transcodeEngineBadge.setText(isHw ? "Android MediaCodec (Hardware SoC)" : "ARM NEON SIMD (Software)");
                    transcodeEngineBadge.setTextColor(isHw ? Color.parseColor("#FFB74D") : getAccentColor());
                }
            });
        });
    }

    private View buildServerHeroSection() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        // Left Column: Status Badge
        statusBadge = new TextView(this);
        statusBadge.setText("● SERVER STOPPED");
        statusBadge.setTextSize(11.5f);
        statusBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        statusBadge.setLetterSpacing(0.06f);
        statusBadge.setTextColor(Color.parseColor("#A1A1AA"));
        statusBadge.setPadding(0, 0, 0, 0);
        statusBadge.setBackground(null);
        row.addView(statusBadge, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        // Right Column: Inline Uptime
        LinearLayout uptimeRow = new LinearLayout(this);
        uptimeRow.setOrientation(LinearLayout.HORIZONTAL);
        uptimeRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);

        TextView lblUptime = new TextView(this);
        lblUptime.setText("UPTIME  ");
        lblUptime.setTextSize(10f);
        lblUptime.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lblUptime.setLetterSpacing(0.08f);
        lblUptime.setTextColor(Color.parseColor("#71717A"));
        uptimeRow.addView(lblUptime);

        healthUptimeText = new TextView(this);
        healthUptimeText.setText("0s");
        healthUptimeText.setTextSize(11.5f);
        healthUptimeText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        healthUptimeText.setTextColor(Color.WHITE);
        uptimeRow.addView(healthUptimeText);

        row.addView(uptimeRow);
        return row;
    }

    private View buildClientStreamingIpsSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);

        clientEndpointsContainer = new LinearLayout(this);
        clientEndpointsContainer.setOrientation(LinearLayout.VERTICAL);
        section.addView(clientEndpointsContainer);

        renderClientStreamingEndpoints(cachedRawLanIp, cachedRawTailscaleIp);
        return section;
    }

    private void renderClientStreamingEndpoints(String rawLan, String rawTailscale) {
        if (clientEndpointsContainer == null) return;
        clientEndpointsContainer.removeAllViews();

        // 1. DEFAULT Endpoint (192.0.0.2:8096) - Fixed / Carrier Default
        final String defaultIp = NetworkUtils.getDefaultIp();
        defaultIpValueText = new TextView(this);
        defaultIpValueText.setText(defaultIp + ":8096");
        ImageView copyDefault = new ImageView(this);
        btnCopyDefaultIp = copyDefault;
        rowDefaultView = buildEndpointRow("default", "DEFAULT", defaultIpValueText, copyDefault, () -> {
            copyUrlToClipboard("Default Endpoint", "http://" + defaultIp + ":8096");
        });
        View dotDefault = rowDefaultView.findViewWithTag("dot_default");
        setEndpointCopyState(copyDefault, rowDefaultView, dotDefault, true);
        clientEndpointsContainer.addView(rowDefaultView);
        clientEndpointsContainer.addView(createHairlineDivider());

        // 2. Active Mobile / Wi-Fi / LAN Endpoint (Current dynamic connection)
        NetworkUtils.LanEndpoint activeLan = NetworkUtils.getActiveLanEndpoint();
        lanIpValueText = new TextView(this);
        ImageView copyLan = new ImageView(this);
        btnCopyLanIp = copyLan;
        final String lanLabel;
        final String lanVal;
        final boolean lanOperable;
        if (activeLan != null) {
            lanLabel = activeLan.label.toUpperCase(Locale.ROOT);
            lanVal = activeLan.ip + ":8096";
            lanOperable = true;
        } else if (rawLan != null && !rawLan.isEmpty()) {
            lanLabel = "LAN";
            lanVal = rawLan + ":8096";
            lanOperable = true;
        } else {
            lanLabel = "LAN";
            lanVal = "Wi-Fi not connected";
            lanOperable = false;
        }
        lanIpValueText.setText(lanVal);
        rowLanView = buildEndpointRow("lan", lanLabel, lanIpValueText, copyLan, () -> {
            String val = lanIpValueText.getText().toString();
            if (val != null && !val.contains("not connected")) {
                copyUrlToClipboard(lanLabel + " Endpoint", val.startsWith("http") ? val : "http://" + val);
            }
        });
        View dotLan = rowLanView.findViewWithTag("dot_lan");
        setEndpointCopyState(copyLan, rowLanView, dotLan, lanOperable);
        clientEndpointsContainer.addView(rowLanView);

        // 3. Conditional TAILSCALE (Only shown if actively connected to Tailscale)
        if (rawTailscale != null && !rawTailscale.isEmpty()) {
            clientEndpointsContainer.addView(createHairlineDivider());
            tailscaleIpValueText = new TextView(this);
            tailscaleIpValueText.setText(rawTailscale + ":8096");
            ImageView copyTailscale = new ImageView(this);
            btnCopyTailscaleIp = copyTailscale;
            rowTailscaleView = buildEndpointRow("tailscale", "TAILSCALE", tailscaleIpValueText, copyTailscale, () -> {
                copyUrlToClipboard("Tailscale Endpoint", "http://" + rawTailscale + ":8096");
            });
            View dotTailscale = rowTailscaleView.findViewWithTag("dot_tailscale");
            setEndpointCopyState(copyTailscale, rowTailscaleView, dotTailscale, true);
            clientEndpointsContainer.addView(rowTailscaleView);
        }

        // 4. LINKED ACCOUNT (Minimal, seamless integration)
        clientEndpointsContainer.addView(createHairlineDivider());
        homeLinkedAccountValueText = new TextView(this);
        homeLinkedAccountValueText.setText("Checking...");
        ImageView copyAccount = new ImageView(this);
        btnCopyLinkedAccount = copyAccount;
        rowAccountView = buildEndpointRow("account", "ACCOUNT", homeLinkedAccountValueText, copyAccount, () -> {
            if (cachedCleanAccountUsername != null && !cachedCleanAccountUsername.isEmpty()) {
                copyUrlToClipboard("Linked Account", cachedCleanAccountUsername);
            } else {
                String val = homeLinkedAccountValueText.getText().toString();
                if (val != null && !val.contains("No account") && !val.contains("Checking")) {
                    String clean = val.replace(" (Admin)", "").trim();
                    copyUrlToClipboard("Linked Account", clean);
                }
            }
        });
        View dotAccount = rowAccountView.findViewWithTag("dot_account");
        setEndpointCopyState(copyAccount, rowAccountView, dotAccount, true);
        clientEndpointsContainer.addView(rowAccountView);

        updateHomeLinkedAccountStatus();
    }

    private View buildEndpointRow(String tag, String typeLabel, TextView valueView, ImageView copyBtn, Runnable onCopy) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(10), dp(6), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            row.setBackground(createRowRippleDrawable());
        }

        View dot = new View(this);
        dot.setTag("dot_" + tag);
        dot.setBackground(createCircleDrawable(Color.parseColor("#52525B")));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotParams.rightMargin = dp(12);
        row.addView(dot, dotParams);

        TextView lbl = new TextView(this);
        lbl.setText(typeLabel);
        lbl.setTextSize(11);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lbl.setLetterSpacing(0.06f);
        lbl.setTextColor(Color.parseColor("#A1A1AA"));
        LinearLayout.LayoutParams lblParams = new LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(lbl, lblParams);

        valueView.setTextSize(12.5f);
        valueView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        valueView.setTextColor(Color.parseColor("#E4E4E7"));
        valueView.setSingleLine(true);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams valParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        valParams.rightMargin = dp(8);
        row.addView(valueView, valParams);

        copyBtn.setImageResource(R.drawable.ic_copy);
        copyBtn.setColorFilter(Color.parseColor("#52525B"));
        copyBtn.setEnabled(false);
        copyBtn.setAlpha(0.45f);
        LinearLayout.LayoutParams cpParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        copyBtn.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.addView(copyBtn, cpParams);

        row.setOnClickListener(v -> {
            if (copyBtn.isEnabled()) onCopy.run();
        });
        copyBtn.setOnClickListener(v -> {
            if (copyBtn.isEnabled()) onCopy.run();
        });

        return row;
    }

    private void setEndpointCopyState(ImageView icon, View row, View dot, boolean operable) {
        if (icon != null) {
            icon.setEnabled(operable);
            icon.setColorFilter(operable ? Color.WHITE : Color.parseColor("#52525B"));
            icon.setAlpha(operable ? 1.0f : 0.45f);
        }
        if (row != null) {
            row.setEnabled(operable);
        }
        if (dot != null) {
            dot.setBackground(createCircleDrawable(operable ? getSuccessColor() : Color.parseColor("#52525B")));
        }
    }

    private View createHairlineDivider() {
        View v = new View(this);
        v.setBackgroundColor(Color.argb(10, 255, 255, 255));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private View createSectionSpacer() {
        return createSectionSpacer(dp(28));
    }

    private View createSectionSpacer(int heightPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx));
        return v;
    }

    private GradientDrawable createCircleDrawable(int color) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(color);
        return gd;
    }

    private Drawable createRowRippleDrawable() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            return new android.graphics.drawable.RippleDrawable(
                    ColorStateList.valueOf(Color.argb(20, 255, 255, 255)),
                    null,
                    createBorderedRoundedDrawable(Color.TRANSPARENT, Color.TRANSPARENT, 0, dp(6)));
        }
        return null;
    }

    private void copyUrlToClipboard(String label, String url) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, url));
            Toast.makeText(this, "Copied " + label + " to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private View buildRealStartupProgressCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(createCardDrawable(getSurfaceElevatedColor(), dp(14)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        card.setLayoutParams(params);

        startupProgressHeader = new TextView(this);
        startupProgressHeader.setText("Starting Pocketfin Server");
        startupProgressHeader.setTextSize(13);
        startupProgressHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        startupProgressHeader.setTextColor(getPrimaryTextColor());
        card.addView(startupProgressHeader);

        startupProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        startupProgressBar.setIndeterminate(true);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(4));
        progressParams.topMargin = dp(8);
        progressParams.bottomMargin = dp(10);
        card.addView(startupProgressBar, progressParams);

        txtStage1 = createStageText("1. Starting runtime environment");
        txtStage2 = createStageText("2. Launching Pocketfin core server process");
        txtStage3 = createStageText("3. Waiting for server (binding port 8096)");
        txtStage4 = createStageText("4. Checking readiness & migrating database");
        txtStage5 = createStageText("5. Ready");

        card.addView(txtStage1);
        card.addView(txtStage2);
        card.addView(txtStage3);
        card.addView(txtStage4);
        card.addView(txtStage5);

        return card;
    }

    private TextView createStageText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(getSecondaryTextColor());
        tv.setPadding(0, dp(2), 0, dp(2));
        return tv;
    }

    private void triggerServerAction(String action) {
        if (JellyfinServerService.ACTION_STOP_JELLYFIN.equals(action)
                || JellyfinServerService.ACTION_STOP_ALL.equals(action)) {
            startupCompletedTimeMs = 0;
            mainHandler.removeCallbacks(startupProgressPoller);
        }
        Intent svc = new Intent(this, JellyfinServerService.class);
        svc.setAction(action);
        if (JellyfinServerService.ACTION_START.equals(action)
                || JellyfinServerService.ACTION_START_JELLYFIN.equals(action)
                || JellyfinServerService.ACTION_START_ALL.equals(action)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        } else {
            startService(svc);
        }
    }

    // -- Tab 0 Components: Home Services -------------------------------------

    private static class HomeServiceTileSpec {
        final String id;
        final String name;
        final int iconRes;
        final int brandColor;
        HomeServiceTileSpec(String id, String name, int iconRes, int brandColor) {
            this.id = id;
            this.name = name;
            this.iconRes = iconRes;
            this.brandColor = brandColor;
        }
    }

    // -- Home Downloads Summary Card -------------------------------------------

    // -- Tab 2: System Logs & Console View -------------------------------------

    private View buildActivityTab() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(getBgColor());
        layout.setPadding(dp(16), dp(10), dp(16), dp(8));
        layout.setClipToPadding(false);

        // Header Title Row: "SYSTEM CONSOLE" + subtitle
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.VERTICAL);
        headerRow.setPadding(0, 0, 0, dp(10));

        TextView title = new TextView(this);
        title.setText("SYSTEM CONSOLE");
        title.setTextSize(13);
        title.setLetterSpacing(0.12f);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setTextColor(Color.WHITE);
        headerRow.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Live server log and errors");
        subtitle.setTextSize(10.5f);
        subtitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        subtitle.setTextColor(Color.parseColor("#71717A"));
        subtitle.setPadding(0, dp(2), 0, 0);
        headerRow.addView(subtitle);

        layout.addView(headerRow);

        // Controls Toolbar: Level Filters (Left) + Action Buttons (Right)
        LinearLayout controlsRow = new LinearLayout(this);
        controlsRow.setOrientation(LinearLayout.HORIZONTAL);
        controlsRow.setGravity(Gravity.CENTER_VERTICAL);
        controlsRow.setPadding(0, 0, 0, dp(8));

        logLevelChipsContainer = new LinearLayout(this);
        logLevelChipsContainer.setOrientation(LinearLayout.HORIZONTAL);
        String[] levels = {"ALL", "ERR", "WRN", "INF"};
        for (String lvl : levels) {
            Button lvlChip = new Button(this);
            lvlChip.setText(lvl);
            lvlChip.setTextSize(9.5f);
            lvlChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            lvlChip.setAllCaps(true);
            lvlChip.setMinHeight(0);
            lvlChip.setMinimumHeight(0);
            lvlChip.setMinWidth(0);
            lvlChip.setMinimumWidth(0);
            lvlChip.setPadding(dp(7), dp(4), dp(7), dp(4));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                lvlChip.setStateListAnimator(null);
            }
            lvlChip.setOnClickListener(v -> {
                if ("ERR".equals(lvl)) selectedLogLevel = "ERROR";
                else if ("WRN".equals(lvl)) selectedLogLevel = "WARNING";
                else if ("INF".equals(lvl)) selectedLogLevel = "INFO";
                else selectedLogLevel = "ALL";
                updateLogLevelChips();
                refreshUnifiedLogsDisplay();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(26));
            lp.rightMargin = dp(4);
            logLevelChipsContainer.addView(lvlChip, lp);
        }
        controlsRow.addView(logLevelChipsContainer);

        // Spacer between filters and actions
        View spacer = new View(this);
        controlsRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1.0f));

        // Auto-Scroll Toggle Button
        btnToggleAutoScroll = createPixelButton(autoScrollEnabled ? "AUTO: ON" : "AUTO: OFF",
                autoScrollEnabled ? Color.argb(35, 16, 185, 129) : getSurfaceElevatedColor(),
                autoScrollEnabled ? getSuccessColor() : getSecondaryTextColor());
        btnToggleAutoScroll.setTextSize(9);
        btnToggleAutoScroll.setPadding(dp(6), dp(2), dp(6), dp(2));
        btnToggleAutoScroll.setOnClickListener(v -> {
            autoScrollEnabled = !autoScrollEnabled;
            btnToggleAutoScroll.setText(autoScrollEnabled ? "AUTO: ON" : "AUTO: OFF");
            btnToggleAutoScroll.setTextColor(autoScrollEnabled ? getSuccessColor() : getSecondaryTextColor());
            btnToggleAutoScroll.setBackground(createBorderedRoundedDrawable(
                    autoScrollEnabled ? Color.argb(35, 16, 185, 129) : getSurfaceElevatedColor(),
                    autoScrollEnabled ? getSuccessColor() : getBorderColor(), dp(1), dp(8)));
            if (autoScrollEnabled && logsScrollView != null) {
                logsScrollView.post(() -> logsScrollView.fullScroll(View.FOCUS_DOWN));
            }
        });
        LinearLayout.LayoutParams pAuto = new LinearLayout.LayoutParams(-2, dp(26));
        pAuto.rightMargin = dp(4);
        controlsRow.addView(btnToggleAutoScroll, pAuto);

        // Copy Button
        Button btnCopy = createPixelButton("COPY", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnCopy.setTextSize(9);
        btnCopy.setPadding(dp(6), dp(2), dp(6), dp(2));
        btnCopy.setOnClickListener(v -> {
            String content = (logsOutputText != null) ? logsOutputText.getText().toString() : "";
            if (!content.isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Pocketfin Console Logs", content));
                    Toast.makeText(this, "Logs copied", Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams pCopy = new LinearLayout.LayoutParams(-2, dp(26));
        pCopy.rightMargin = dp(4);
        controlsRow.addView(btnCopy, pCopy);

        // Clear Button
        Button btnClear = createPixelButton("CLEAR", getSurfaceElevatedColor(), Color.parseColor("#EF4444"));
        btnClear.setTextSize(9);
        btnClear.setPadding(dp(6), dp(2), dp(6), dp(2));
        btnClear.setOnClickListener(v -> {
            if (controller != null) controller.clearDisplayedLogs();
            if (logsOutputText != null) logsOutputText.setText("--- No logs recorded ---");
            refreshUnifiedLogsDisplay();
            Toast.makeText(this, "Logs cleared", Toast.LENGTH_SHORT).show();
        });
        controlsRow.addView(btnClear, new LinearLayout.LayoutParams(-2, dp(26)));

        layout.addView(controlsRow);

        // Monospace Terminal Box Container (takes remaining height via weight=1.0)
        logsScrollView = new ScrollView(this);
        logsScrollView.setVerticalScrollBarEnabled(false);
        logsScrollView.setHorizontalScrollBarEnabled(false);
        logsScrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        logsScrollView.setFillViewport(true);
        logsScrollView.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#090C10"),
                Color.parseColor("#1B222C"),
                dp(1),
                dp(10)
        ));

        logsOutputText = new TextView(this);
        logsOutputText.setTextColor(Color.parseColor("#D4D4D8"));
        logsOutputText.setTextSize(10.5f);
        logsOutputText.setTypeface(Typeface.MONOSPACE);
        logsOutputText.setLineSpacing(dp(2), 1.15f);
        logsOutputText.setPadding(dp(12), dp(10), dp(12), dp(10));
        logsOutputText.setTextIsSelectable(true);

        logsScrollView.addView(logsOutputText);
        layout.addView(logsScrollView, new LinearLayout.LayoutParams(-1, 0, 1.0f));

        // Subtitle status line at bottom of terminal
        logsStatusSubtitle = new TextView(this);
        logsStatusSubtitle.setTextSize(9.5f);
        logsStatusSubtitle.setTypeface(Typeface.MONOSPACE);
        logsStatusSubtitle.setTextColor(Color.parseColor("#71717A"));
        logsStatusSubtitle.setPadding(dp(4), dp(6), dp(4), 0);
        layout.addView(logsStatusSubtitle);

        updateLogLevelChips();
        refreshUnifiedLogsDisplay();

        return layout;
    }

    // -- Unified Download Center Card -----------------------------------------

    private LinearLayout createOledDialogOptionTile(String title, String subtitle, int accentColor, Runnable onClick) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(14), dp(10), dp(14), dp(10));
        tile.setBackground(createBorderedRoundedDrawable(Color.parseColor("#121316"), Color.parseColor("#27272A"), dp(1), dp(8)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        tile.setLayoutParams(lp);
        tile.setClickable(true);
        tile.setFocusable(true);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(12.5f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextColor(accentColor);
        tile.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextSize(10.5f);
            tvSub.setTextColor(Color.parseColor("#A1A1AA"));
            tvSub.setPadding(0, dp(2), 0, 0);
            tile.addView(tvSub);
        }

        tile.setOnClickListener(v -> {
            if (onClick != null) onClick.run();
        });
        return tile;
    }

    // -- Unified Console & Logs Engine ---------------------------------------

    private void updateLogLevelChips() {
        if (logLevelChipsContainer == null) return;
        for (int i = 0; i < logLevelChipsContainer.getChildCount(); i++) {
            View child = logLevelChipsContainer.getChildAt(i);
            if (!(child instanceof Button)) continue;
            Button chip = (Button) child;
            String text = chip.getText().toString();
            boolean isSel = ("ALL".equals(text) && "ALL".equals(selectedLogLevel))
                    || ("ERR".equals(text) && "ERROR".equals(selectedLogLevel))
                    || ("WRN".equals(text) && "WARNING".equals(selectedLogLevel))
                    || ("INF".equals(text) && "INFO".equals(selectedLogLevel));

            int chipColor = "ERR".equals(text) ? getDangerColor()
                    : ("WRN".equals(text) ? getWarningColor()
                    : ("INF".equals(text) ? Color.parseColor("#34D399") : Color.WHITE));

            if (isSel) {
                chip.setBackground(createBorderedRoundedDrawable(
                        Color.argb(35, Color.red(chipColor), Color.green(chipColor), Color.blue(chipColor)),
                        chipColor,
                        dp(1),
                        dp(6)
                ));
                chip.setTextColor(chipColor);
            } else {
                chip.setBackground(createBorderedRoundedDrawable(
                        Color.BLACK,
                        Color.argb(20, 255, 255, 255),
                        dp(1),
                        dp(6)
                ));
                chip.setTextColor(Color.parseColor("#71717A"));
            }
        }
    }

    private int getServiceColor(String serviceTag) {
        if ("ALL".equalsIgnoreCase(serviceTag)) return Color.WHITE;
        return Color.parseColor("#AA5CC3");
    }

    

    public static class DiagnosticItem {
        public final String name;
        public final String category;
        public final String detail;
        public final String statusText;
        public final int statusColor;

        public DiagnosticItem(String name, String category, String detail, String statusText, int statusColor) {
            this.name = name;
            this.category = category;
            this.detail = detail;
            this.statusText = statusText;
            this.statusColor = statusColor;
        }
    }

    public List<DiagnosticItem> performSystemDiagnostics() {
        List<DiagnosticItem> results = new ArrayList<>();

        // 1. Device Architecture & ABI Check
        String primaryAbi = Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown";
        boolean is64Bit = primaryAbi.contains("arm64") || primaryAbi.contains("aarch64");
        results.add(new DiagnosticItem(
                "Processor Architecture",
                "SYSTEM COMPATIBILITY",
                "Device ABI: " + primaryAbi + (is64Bit ? " (64-bit Bionic)" : " (32-bit legacy)"),
                is64Bit ? "COMPATIBLE" : "INCOMPATIBLE",
                is64Bit ? Color.parseColor("#34D399") : Color.parseColor("#EF4444")
        ));

        // 2. Hardware RAM & Memory Health (Optimized via Kotlin Diagnostics)
        try {
            com.fishbowl.app.diagnostics.DiagnosticsOptimizer.RamHealthInfo ram =
                    com.fishbowl.app.diagnostics.DiagnosticsOptimizer.getRamHealth(this);
            results.add(new DiagnosticItem(
                    "System RAM & Memory Health",
                    "HARDWARE & MEMORY",
                    MediaStorageManager.formatBytes(ram.getUsedBytes()) + " used of " + MediaStorageManager.formatBytes(ram.getTotalBytes()) + (ram.isLowMemory() ? " (Low Memory Alert)" : " (Normal Headroom)"),
                    ram.isLowMemory() ? "LOW MEMORY" : "HEALTHY",
                    ram.isLowMemory() ? Color.parseColor("#EF4444") : Color.parseColor("#34D399")
            ));
        } catch (Throwable ignored) {}

        // 3. Storage Free Space Check
        try {
            File dataDir = getFilesDir();
            android.os.StatFs stat = new android.os.StatFs(dataDir.getAbsolutePath());
            long availBytes = stat.getAvailableBytes();
            long totalBytes = stat.getTotalBytes();
            boolean hasEnough = availBytes >= (500L * 1024L * 1024L); // 500MB
            boolean isOptimal = availBytes >= (2L * 1024L * 1024L * 1024L); // 2GB
            String statText = isOptimal ? "EXCELLENT" : (hasEnough ? "ADEQUATE" : "LOW SPACE");
            int statColor = isOptimal ? Color.parseColor("#34D399") : (hasEnough ? Color.parseColor("#F59E0B") : Color.parseColor("#EF4444"));
            results.add(new DiagnosticItem(
                    "Internal Storage Headroom",
                    "STORAGE",
                    MediaStorageManager.formatBytes(availBytes) + " free of " + MediaStorageManager.formatBytes(totalBytes),
                    statText,
                    statColor
            ));

            // App Cache & Logs Footprint
            com.fishbowl.app.diagnostics.DiagnosticsOptimizer.StorageFootprintInfo fp =
                    com.fishbowl.app.diagnostics.DiagnosticsOptimizer.getStorageFootprint(this);
            results.add(new DiagnosticItem(
                    "App Cache & Stale Logs",
                    "STORAGE",
                    "Cache & Logs: " + MediaStorageManager.formatBytes(fp.getAppCacheBytes()) + " | App Data: " + MediaStorageManager.formatBytes(fp.getAppDataBytes()),
                    "BOUNDED",
                    Color.parseColor("#34D399")
            ));

            // 3b. Jellyfin Database & Journal Health Check
            File jfDbFile = new File(com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR, ".local/share/jellyfin/data/jellyfin.db");
            if (jfDbFile.exists()) {
                boolean isDbOk = BackupRestoreManager.isDatabaseHealthy(jfDbFile);
                File walFile = new File(jfDbFile.getParentFile(), "jellyfin.db-wal");
                String detail = MediaStorageManager.formatBytes(jfDbFile.length()) + (walFile.exists() ? " (WAL journal: " + MediaStorageManager.formatBytes(walFile.length()) + ")" : "");
                results.add(new DiagnosticItem(
                        "Jellyfin SQLite Database",
                        "STORAGE",
                        detail,
                        isDbOk ? "HEALTHY" : "CORRUPT / TORN WAL",
                        isDbOk ? Color.parseColor("#34D399") : Color.parseColor("#EF4444")
                ));
            }
        } catch (Throwable t) {
            results.add(new DiagnosticItem("Storage Check", "STORAGE", "Error: " + t.getMessage(), "UNKNOWN", Color.parseColor("#71717A")));
        }

        // 4. Service Port Occupancy & Zombie Process Conflict Checks (via Kotlin Security Manager)
        List<com.fishbowl.app.security.FishbowlSecurityManager.ZombiePortStatus> portAudits =
                com.fishbowl.app.security.FishbowlSecurityManager.auditPorts(this);

        for (com.fishbowl.app.security.FishbowlSecurityManager.ZombiePortStatus audit : portAudits) {
            String portStatus;
            int portColor;
            String portDetail;

            if (audit.isManagedOnline()) {
                portStatus = "ONLINE";
                portColor = Color.parseColor("#34D399"); // Green
                portDetail = "Port " + audit.getPort() + " (Active daemon)";
            } else if (audit.isZombieConflict()) {
                portStatus = "IN USE";
                portColor = Color.parseColor("#FBBF24");
                portDetail = "Port " + audit.getPort() + " is held by another app. Stop its server first.";
            } else {
                portStatus = "AVAILABLE";
                portColor = Color.parseColor("#71717A"); // Muted
                portDetail = "Port " + audit.getPort() + " (Unoccupied)";
            }

            results.add(new DiagnosticItem(
                    audit.getServiceName(),
                    "NETWORK PORTS & DAEMON AUDIT",
                    portDetail,
                    portStatus,
                    portColor
            ));
        }

        return results;
    }

    public void showDiagnosticsModal() {
        android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getBgColor());
        scroll.setPadding(dp(16), dp(10), dp(16), dp(20));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // Header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, dp(4), 0, dp(8));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("DIAGNOSTICS CENTRE");
        title.setTextSize(16);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.WHITE);
        titleCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Hardware architecture, zombie port collisions, and storage headroom.");
        sub.setTextSize(10f);
        sub.setTextColor(Color.parseColor("#71717A"));
        titleCol.addView(sub);
        hdr.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Button btnClose = createPixelButton("CLOSE", getSurfaceElevatedColor(), Color.WHITE);
        btnClose.setTextSize(9.5f);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        hdr.addView(btnClose, new LinearLayout.LayoutParams(-2, dp(30)));
        content.addView(hdr);

        // Fast Space Recovery Action Buttons
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        actionRow.setPadding(0, 0, 0, dp(8));

        Button btnPurgeCache = createPixelButton("PURGE CACHE & LOGS", Color.parseColor("#27272A"), Color.WHITE);
        btnPurgeCache.setTextSize(9f);
        actionRow.addView(btnPurgeCache, new LinearLayout.LayoutParams(0, dp(30), 1.0f));

        View aGap = new View(this);
        actionRow.addView(aGap, new LinearLayout.LayoutParams(dp(6), 1));

        Button btnKillZombies = createPixelButton("KILL ZOMBIES & RECLAIM PORTS", Color.parseColor("#DC2626"), Color.WHITE);
        btnKillZombies.setTextSize(9f);
        actionRow.addView(btnKillZombies, new LinearLayout.LayoutParams(0, dp(30), 1.2f));

        content.addView(actionRow);

        // Report Container
        LinearLayout reportContainer = new LinearLayout(this);
        reportContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(reportContainer);

        Runnable runAudit = () -> {
            reportContainer.removeAllViews();
            TextView scanning = new TextView(this);
            scanning.setText("Running hardware, memory & port diagnostics...");
            scanning.setTextColor(Color.parseColor("#71717A"));
            scanning.setTextSize(11f);
            scanning.setPadding(0, dp(6), 0, dp(6));
            reportContainer.addView(scanning);

            new Thread(() -> {
                List<DiagnosticItem> items = performSystemDiagnostics();
                runOnUiThread(() -> {
                    reportContainer.removeAllViews();
                    String lastCategory = "";
                    for (DiagnosticItem item : items) {
                        if (!item.category.equals(lastCategory)) {
                            lastCategory = item.category;
                            TextView catHeader = new TextView(this);
                            catHeader.setText(lastCategory);
                            catHeader.setTextSize(9.5f);
                            catHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                            catHeader.setTextColor(Color.parseColor("#A1A1AA"));
                            catHeader.setLetterSpacing(0.08f);
                            catHeader.setPadding(0, dp(8), 0, dp(3));
                            reportContainer.addView(catHeader);
                        }

                        LinearLayout itemCard = new LinearLayout(this);
                        itemCard.setOrientation(LinearLayout.HORIZONTAL);
                        itemCard.setGravity(Gravity.CENTER_VERTICAL);
                        itemCard.setBackground(createBorderedRoundedDrawable(
                                Color.parseColor("#0E1015"),
                                Color.parseColor("#1C2028"),
                                dp(1),
                                dp(6)
                        ));
                        itemCard.setPadding(dp(10), dp(6), dp(10), dp(6));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                        lp.bottomMargin = dp(4);
                        itemCard.setLayoutParams(lp);

                        LinearLayout leftCol = new LinearLayout(this);
                        leftCol.setOrientation(LinearLayout.VERTICAL);
                        TextView nameView = new TextView(this);
                        nameView.setText(item.name);
                        nameView.setTextSize(11.5f);
                        nameView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                        nameView.setTextColor(Color.WHITE);
                        leftCol.addView(nameView);

                        TextView detailView = new TextView(this);
                        detailView.setText(item.detail);
                        detailView.setTextSize(9.5f);
                        detailView.setTextColor(Color.parseColor("#71717A"));
                        leftCol.addView(detailView);
                        itemCard.addView(leftCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

                        TextView statusBadge = new TextView(this);
                        statusBadge.setText(item.statusText);
                        statusBadge.setTextSize(8f);
                        statusBadge.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                        statusBadge.setTextColor(item.statusColor);
                        statusBadge.setBackground(createRoundedDrawable(Color.argb(35, Color.red(item.statusColor), Color.green(item.statusColor), Color.blue(item.statusColor)), dp(5)));
                        statusBadge.setPadding(dp(6), dp(2), dp(6), dp(2));
                        itemCard.addView(statusBadge);

                        reportContainer.addView(itemCard);
                    }
                });
            }).start();
        };

        btnPurgeCache.setOnClickListener(v -> {
            long freed = com.fishbowl.app.diagnostics.DiagnosticsOptimizer.purgeTemporaryCache(this);
            Toast.makeText(this, "Purged temporary cache: " + MediaStorageManager.formatBytes(freed) + " reclaimed.", Toast.LENGTH_SHORT).show();
            runAudit.run();
        });

        btnKillZombies.setOnClickListener(v -> {
            com.fishbowl.app.ServerPrograms.killLeftoverServer();
            Toast.makeText(this, "Ended any leftover Pocketfin server process.", Toast.LENGTH_SHORT).show();
            runAudit.run();
        });

        // Re-run Button
        Button btnRefresh = createOutlinePixelButton("RE-SCAN DIAGNOSTICS", Color.parseColor("#38BDF8"), Color.parseColor("#38BDF8"));
        btnRefresh.setTextSize(10f);
        btnRefresh.setOnClickListener(v -> runAudit.run());
        LinearLayout.LayoutParams prParams = new LinearLayout.LayoutParams(-1, dp(36));
        prParams.topMargin = dp(12);
        content.addView(btnRefresh, prParams);

        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.show();
        runAudit.run();
    }

    private void renderTimelineEvents() {
        refreshUnifiedLogsDisplay();
    }

    // -- Tab 1: Services Manager View ------------------------------------------

    private TextView createOledTextContent(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextSize(10f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextColor(Color.parseColor("#D4D4D8"));
        tv.setPadding(0, dp(6), 0, 0);
        return tv;
    }

    private void exportReportAsTxtFile(String reportText, String serviceName) {
        try {
            File reportsDir = new File(getCacheDir(), "reports");
            if (!reportsDir.exists()) reportsDir.mkdirs();
            String cleanName = (serviceName != null ? serviceName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_") : "system");
            String fileName = "fishbowl_report_" + cleanName + "_" + System.currentTimeMillis() + ".txt";
            File reportFile = new File(reportsDir, fileName);
            try (FileOutputStream fos = new FileOutputStream(reportFile)) {
                fos.write(reportText.getBytes(StandardCharsets.UTF_8));
            }

            Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    reportFile
            );

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Pocketfin Diagnostic Report - " + (serviceName != null ? serviceName : "System"));
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Pocketfin diagnostic report attached.");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Save or Share Diagnostic Report"));
        } catch (Throwable t) {
            Log.e(TAG, "Failed to export report as txt: " + t.getMessage(), t);
            Toast.makeText(this, "Failed to create .txt file: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    public String generateDiagnosticReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("======================================================================\n");
        sb.append("POCKETFIN - DIAGNOSTIC SYSTEM & ERROR REPORT\n");
        sb.append("Generated: ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date())).append("\n");
        sb.append("======================================================================\n\n");

        // [1] Device & OS Info
        sb.append("[1] DEVICE & SYSTEM INFORMATION\n");
        sb.append("• Manufacturer: ").append(Build.MANUFACTURER).append("\n");
        sb.append("• Model: ").append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\n");
        sb.append("• Board: ").append(Build.BOARD).append("\n");
        sb.append("• Android OS: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("• CPU ABIs: ").append(java.util.Arrays.toString(Build.SUPPORTED_ABIS)).append("\n");
        sb.append("• Build Fingerprint: ").append(Build.DISPLAY).append("\n\n");

        // [2] Memory & Storage Diagnostics
        sb.append("[2] MEMORY & STORAGE DIAGNOSTICS\n");
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double totalRamGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                double availRamGb = mi.availMem / (1024.0 * 1024.0 * 1024.0);
                sb.append(String.format(Locale.US, "• System RAM: %.2f GB total | %.2f GB available (Low Memory Flag: %s)\n", totalRamGb, availRamGb, mi.lowMemory ? "YES" : "NO"));
            }
        } catch (Throwable ignored) {}

        try {
            File filesDir = getFilesDir();
            StatFs stat = new StatFs(filesDir.getAbsolutePath());
            long freeBytes = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) ? stat.getAvailableBytes() : (long) stat.getAvailableBlocks() * stat.getBlockSize();
            long totalBytes = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) ? stat.getTotalBytes() : (long) stat.getBlockCount() * stat.getBlockSize();
            double freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0);
            double totalGb = totalBytes / (1024.0 * 1024.0 * 1024.0);
            sb.append(String.format(Locale.US, "• Internal Storage: %.2f GB free / %.2f GB total\n", freeGb, totalGb));
        } catch (Throwable ignored) {}

        try {
            StorageDriveHelper.DriveInfo extDrive = StorageDriveHelper.getPrimaryExternalDrive(this);
            if (extDrive != null && extDrive.totalBytes > 0) {
                sb.append("• External Storage: ").append(extDrive.name).append(" - ").append(StorageDriveHelper.formatCapacity(extDrive.freeBytes, extDrive.totalBytes)).append(" (Mounted)\n");
            } else if (extDrive != null) {
                sb.append("• External Storage: ").append(extDrive.name).append(" (Mounted)\n");
            } else {
                sb.append("• External Storage: None connected\n");
            }
        } catch (Throwable ignored) {}
        sb.append("\n");

        // [3] Complete Services Status Matrix
        sb.append("[3] SERVER STATUS\n");
        JellyfinController jf = JellyfinController.getInstance();
        if (jf != null) {
            JellyfinController.ServerHealth jfHealth = jf.getServerHealth();
            long sec = jfHealth != null ? jfHealth.uptimeSeconds : 0;
            long h = sec / 3600;
            long m = (sec % 3600) / 60;
            long s = sec % 60;
            String jfUptime = (h > 0) ? String.format(Locale.US, "%dh %02dm", h, m) : String.format(Locale.US, "%dm %02ds", m, s);
            sb.append("• Jellyfin:       [").append(jf.getState()).append("]  Port: 8096 | Uptime: ")
                    .append(jfUptime)
                    .append(jf.getLastError() != null ? " | Error: " + jf.getLastError() : "")
                    .append("\n");
        }
        sb.append("\n");

        // [4] Service Error & Operational Audit
        sb.append("[4] SERVER ERRORS\n");
        if (jf != null && jf.getLastError() != null && !jf.getLastError().isEmpty()) {
            sb.append("--- Jellyfin Error ---\n").append(jf.getLastError()).append("\n\n");
        } else {
            sb.append("[OK] No recorded server error.\n");
        }
        sb.append("======================================================================\n");
        return sb.toString();
    }

    public static class CompatibilityReport {
        public final boolean isCompatible;
        public final List<String> details;
        public final String failureReason;

        public CompatibilityReport(boolean isCompatible, List<String> details, String failureReason) {
            this.isCompatible = isCompatible;
            this.details = details;
            this.failureReason = failureReason;
        }
    }

    private Dialog showOledDialog(String title, String subtitle, View contentView, String posText, int posColor, Runnable onPos, String negText, Runnable onNeg) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(14)));

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(14f);
        titleTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        titleTv.setTextColor(Color.WHITE);
        root.addView(titleTv);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subTv = new TextView(this);
            subTv.setText(subtitle);
            subTv.setTextSize(10.5f);
            subTv.setTypeface(Typeface.MONOSPACE);
            subTv.setTextColor(Color.parseColor("#A1A1AA"));
            subTv.setPadding(0, dp(2), 0, 0);
            root.addView(subTv);
        }

        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#18181B"));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(-1, dp(1));
        divLp.topMargin = dp(10);
        divLp.bottomMargin = dp(10);
        root.addView(div, divLp);

        if (contentView != null) {
            root.addView(contentView);
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(-1, -2);
        btnRowLp.topMargin = dp(14);
        btnRow.setLayoutParams(btnRowLp);

        if (negText != null) {
            Button btnNeg = createOutlinePixelButton(negText, Color.parseColor("#3F3F46"), Color.parseColor("#A1A1AA"));
            btnNeg.setTextSize(10f);
            btnNeg.setOnClickListener(v -> {
                d.dismiss();
                if (onNeg != null) onNeg.run();
            });
            btnRow.addView(btnNeg, new LinearLayout.LayoutParams(-2, dp(34)));
        }

        if (posText != null) {
            if (negText != null) {
                View sp = new View(this);
                btnRow.addView(sp, new LinearLayout.LayoutParams(dp(8), 1));
            }
            Button btnPos = createOutlinePixelButton(posText, posColor, posColor);
            btnPos.setTextSize(10f);
            btnPos.setOnClickListener(v -> {
                d.dismiss();
                if (onPos != null) onPos.run();
            });
            btnRow.addView(btnPos, new LinearLayout.LayoutParams(-2, dp(34)));
        }

        root.addView(btnRow);
        d.setContentView(root);

        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.copyFrom(d.getWindow().getAttributes());
            lp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
        return d;
    }

    public static class OledProgressDialog {
        private final Dialog dialog;
        private final TextView titleTv;
        private final TextView messageTv;
        private final ProgressBar progressBar;
        private final TextView statsTv;
        private final TextView pctTv;
        private final TextView cancelBtn;
        private final java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean(false);
        private Runnable onCancelListener;

        public OledProgressDialog(Dialog dialog, TextView titleTv, TextView messageTv, ProgressBar progressBar, TextView statsTv, TextView pctTv, TextView cancelBtn) {
            this.dialog = dialog;
            this.titleTv = titleTv;
            this.messageTv = messageTv;
            this.progressBar = progressBar;
            this.statsTv = statsTv;
            this.pctTv = pctTv;
            this.cancelBtn = cancelBtn;
            if (this.cancelBtn != null) {
                this.cancelBtn.setOnClickListener(v -> cancel());
            }
        }

        public void setOnCancelListener(Runnable listener) {
            this.onCancelListener = listener;
        }

        public void cancel() {
            if (cancelled.compareAndSet(false, true)) {
                if (messageTv != null) messageTv.setText("Cancelling installation...");
                if (statsTv != null) statsTv.setText("Aborting active tasks...");
                if (cancelBtn != null) {
                    cancelBtn.setEnabled(false);
                    cancelBtn.setAlpha(0.3f);
                }
                if (onCancelListener != null) {
                    try { onCancelListener.run(); } catch (Throwable ignored) {}
                }
            }
        }

        public boolean isCancelled() {
            return cancelled.get();
        }

        public void setTitle(String title) {
            if (titleTv != null) titleTv.setText(title);
        }

        public void setMessage(String msg) {
            if (isCancelled()) return;
            if (messageTv != null) messageTv.setText(msg);
        }

        public void setProgress(int pct) {
            if (isCancelled()) return;
            if (progressBar != null) {
                progressBar.setIndeterminate(false);
                progressBar.setProgress(pct);
            }
            if (pctTv != null) pctTv.setText(pct + "%");
        }

        public void setIndeterminate(boolean indeterminate) {
            if (isCancelled()) return;
            if (progressBar != null) progressBar.setIndeterminate(indeterminate);
        }

        public void setStep(String stepDescription, String stats) {
            if (isCancelled()) return;
            if (messageTv != null && stepDescription != null) messageTv.setText(stepDescription);
            if (statsTv != null && stats != null) statsTv.setText(stats);
            if (progressBar != null) progressBar.setIndeterminate(true);
            if (pctTv != null) pctTv.setText("");
        }

        public void updateDownloadProgress(String stepDescription, long currentBytes, long totalBytes, double speedKbps) {
            if (isCancelled()) return;
            if (messageTv != null && stepDescription != null) {
                messageTv.setText(stepDescription);
            }
            if (totalBytes > 0) {
                int pct = (int) Math.min(100, Math.max(0, (currentBytes * 100) / totalBytes));
                if (progressBar != null) {
                    progressBar.setIndeterminate(false);
                    progressBar.setProgress(pct);
                }
                String stats = formatBytes(currentBytes) + " / " + formatBytes(totalBytes) + " • " + formatSpeed(speedKbps);
                if (statsTv != null) statsTv.setText(stats);

                String etaStr = "";
                if (speedKbps > 5.0) {
                    long remainingBytes = Math.max(0, totalBytes - currentBytes);
                    long remainingSec = (long) ((remainingBytes / 1024.0) / speedKbps);
                    if (remainingSec < 60) {
                        etaStr = " (" + remainingSec + "s left)";
                    } else {
                        etaStr = " (" + (remainingSec / 60) + "m " + (remainingSec % 60) + "s left)";
                    }
                }
                if (pctTv != null) pctTv.setText(pct + "%" + etaStr);
            } else {
                if (progressBar != null) {
                    progressBar.setIndeterminate(true);
                }
                String stats = formatBytes(currentBytes) + (speedKbps > 0 ? " • " + formatSpeed(speedKbps) : "");
                if (statsTv != null) statsTv.setText(stats);
                if (pctTv != null) pctTv.setText("Downloading...");
            }
        }

        public void dismiss() {
            if (dialog != null && dialog.isShowing()) {
                try { dialog.dismiss(); } catch (Exception ignored) {}
            }
        }
    }

    private OledProgressDialog showOledProgressDialog(String title, String initialMessage) {
        return showOledProgressDialog(title, initialMessage, true);
    }

    private OledProgressDialog showOledProgressDialog(String title, String initialMessage, boolean cancellable) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(14)));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(13.5f);
        titleTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        titleTv.setTextColor(Color.WHITE);
        titleRow.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView cancelBtn = null;
        if (cancellable) {
            cancelBtn = new TextView(this);
            cancelBtn.setText("✕");
            cancelBtn.setTextSize(13f);
            cancelBtn.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            cancelBtn.setTextColor(Color.parseColor("#A1A1AA"));
            cancelBtn.setGravity(Gravity.CENTER);
            cancelBtn.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(6)));
            cancelBtn.setClickable(true);
            cancelBtn.setFocusable(true);
            titleRow.addView(cancelBtn, new LinearLayout.LayoutParams(dp(28), dp(28)));
        }
        root.addView(titleRow);

        TextView msgTv = new TextView(this);
        msgTv.setText(initialMessage);
        msgTv.setTextSize(10.5f);
        msgTv.setTypeface(Typeface.MONOSPACE);
        msgTv.setTextColor(Color.parseColor("#A1A1AA"));
        msgTv.setPadding(0, dp(4), 0, dp(12));
        root.addView(msgTv);

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        pb.setIndeterminate(false);
        root.addView(pb, new LinearLayout.LayoutParams(-1, dp(6)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(0, dp(8), 0, 0);

        TextView statsTv = new TextView(this);
        statsTv.setText("");
        statsTv.setTextSize(9.5f);
        statsTv.setTypeface(Typeface.MONOSPACE);
        statsTv.setTextColor(Color.parseColor("#71717A"));
        footer.addView(statsTv, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView pctTv = new TextView(this);
        pctTv.setText("0%");
        pctTv.setTextSize(9.5f);
        pctTv.setTypeface(Typeface.MONOSPACE);
        pctTv.setTextColor(Color.parseColor("#A1A1AA"));
        pctTv.setGravity(Gravity.END);
        footer.addView(pctTv, new LinearLayout.LayoutParams(-2, -2));

        root.addView(footer);

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.copyFrom(d.getWindow().getAttributes());
            lp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
        return new OledProgressDialog(d, titleTv, msgTv, pb, statsTv, pctTv, cancelBtn);
    }

    public interface DownloadProgressCallback {
        void onProgress(long currentBytes, long totalBytes, double speedKbps);
        default boolean isCancelled() { return false; }
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public static String formatSpeed(double kbps) {
        if (kbps <= 0) return "0 KB/s";
        if (kbps < 1024) return String.format(Locale.US, "%.0f KB/s", kbps);
        return String.format(Locale.US, "%.1f MB/s", kbps / 1024.0);
    }

    private static final String[] TERMUX_MIRRORS = new String[] {
        "https://packages-cf.termux.dev/apt/termux-main/",
        "https://packages.termux.dev/apt/termux-main/",
        "https://grimler.se/termux/termux-main/"
    };

    private static final Map<String, String> TERMUX_POOL_MAP = new HashMap<>();
    static {
        TERMUX_POOL_MAP.put("transmission", "pool/main/t/transmission/transmission_4.1.4_aarch64.deb");
        TERMUX_POOL_MAP.put("libpsl", "pool/main/libp/libpsl/libpsl_0.23.3_aarch64.deb");
        TERMUX_POOL_MAP.put("libidn2", "pool/main/libi/libidn2/libidn2_2.3.8-1_aarch64.deb");
        TERMUX_POOL_MAP.put("miniupnpc", "pool/main/m/miniupnpc/miniupnpc_2.3.5_aarch64.deb");
        TERMUX_POOL_MAP.put("natpmpc", "pool/main/n/natpmpc/natpmpc_20230423-2_aarch64.deb");
        TERMUX_POOL_MAP.put("libc++", "pool/main/libc/libc++/libc++_30_aarch64.deb");
        TERMUX_POOL_MAP.put("7zip", "pool/main/7/7zip/7zip_26.06_aarch64.deb");
        TERMUX_POOL_MAP.put("nodejs-lts", "pool/main/n/nodejs-lts/nodejs-lts_24.22.3_aarch64.deb");
        TERMUX_POOL_MAP.put("zlib", "pool/main/z/zlib/zlib_1.4_aarch64.deb");
        TERMUX_POOL_MAP.put("openssl", "pool/main/o/openssl/openssl_1:3.6.5_aarch64.deb");
        TERMUX_POOL_MAP.put("libicu", "pool/main/libi/libicu/libicu_79.1_aarch64.deb");
        TERMUX_POOL_MAP.put("libcrypt", "pool/main/libc/libcrypt/libcrypt_0.2-6_aarch64.deb");
        TERMUX_POOL_MAP.put("libandroid-posix-semaphore", "pool/main/liba/libandroid-posix-semaphore/libandroid-posix-semaphore_0.1-4_aarch64.deb");
        TERMUX_POOL_MAP.put("ncurses-ui-libs", "pool/main/n/ncurses-ui-libs/ncurses-ui-libs_6.6.20260307+really6.5.20250830_aarch64.deb");
        TERMUX_POOL_MAP.put("zstd", "pool/main/z/zstd/zstd_1.6.0_aarch64.deb");
        TERMUX_POOL_MAP.put("c-ares", "pool/main/c/c-ares/c-ares_1.34.9_aarch64.deb");
        TERMUX_POOL_MAP.put("python", "pool/main/p/python/python_3.14.10_aarch64.deb");
        TERMUX_POOL_MAP.put("libbz2", "pool/main/libb/libbz2/libbz2_1.0.8-8_aarch64.deb");
        TERMUX_POOL_MAP.put("libexpat", "pool/main/libe/libexpat/libexpat_2.11.0_aarch64.deb");
        TERMUX_POOL_MAP.put("libevent", "pool/main/libe/libevent/libevent_2.1.13_aarch64.deb");
        TERMUX_POOL_MAP.put("libffi", "pool/main/libf/libffi/libffi_3.8.2_aarch64.deb");
        TERMUX_POOL_MAP.put("liblzma", "pool/main/libl/liblzma/liblzma_5.8.4_aarch64.deb");
        TERMUX_POOL_MAP.put("libsqlite", "pool/main/libs/libsqlite/libsqlite_3.54.1-1_aarch64.deb");
        TERMUX_POOL_MAP.put("libandroid-support", "pool/main/liba/libandroid-support/libandroid-support_29-1_aarch64.deb");
        TERMUX_POOL_MAP.put("ncurses", "pool/main/n/ncurses/ncurses_6.6.20260307+really6.5.20250830_aarch64.deb");
        TERMUX_POOL_MAP.put("readline", "pool/main/r/readline/readline_8.3.6_aarch64.deb");
    }

    private static final Map<String, String> sDynamicDebRelPathCache = new HashMap<>();

    private void deleteRecursive(File fileOrDir) {
        if (fileOrDir.isDirectory()) {
            File[] children = fileOrDir.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursive(child);
            }
        }
        fileOrDir.delete();
    }

    private void copyFile(File src, File dst) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(src);
             java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        } catch (Throwable ignored) {}
    }

    private static String readTextFile(File file) {
        try (java.io.FileInputStream fis = new java.io.FileInputStream(file);
             java.io.InputStreamReader isr = new java.io.InputStreamReader(fis, java.nio.charset.StandardCharsets.UTF_8);
             java.io.BufferedReader br = new java.io.BufferedReader(isr)) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void writeTextFile(File file, String content) {
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(file)) {
            fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    private void exportSanitizedDiagnostics() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Pocketfin System Diagnostics ===\n");
        sb.append("App Version: ").append("1.4.8-beta.1 (101412)\n");
        sb.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        sb.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Architecture: ").append(Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown").append("\n");
        sb.append("Jellyfin State: ").append(controller != null ? controller.getState().name() : "N/A").append("\n");
        if (controller != null) {
            JellyfinController.ServerHealth h = controller.getServerHealth();
            sb.append("Server Healthy: ").append(h.isHealthy).append("\n");
            sb.append("Uptime: ").append(h.uptimeSeconds).append("s\n");
            sb.append("Storage Free: ").append(h.storageFreeMb).append(" MB\n");
        }


        sb.append("\n--- Recent Jellyfin Logs (Sanitized) ---\n");
        String logs = controller != null ? controller.getLogs() : "";
        if (logs.length() > 3000) {
            logs = logs.substring(logs.length() - 3000);
        }
        sb.append(sanitizeText(logs));

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("fishbowl_diagnostics", sb.toString()));
            Toast.makeText(this, "Sanitized diagnostics copied to clipboard", Toast.LENGTH_LONG).show();
        }
    }

    private String sanitizeText(String text) {
        if (text == null) return "";
        return text.replaceAll("(?i)(api[_-]?key|token|auth|password|secret)[=:][^\\s&]+", "$1=***REDACTED***");
    }

    // -- Tab 3: Logs View -------------------------------------------------------

    // -- Legacy Logs Tab Stub ----------------------------------------------------

    private void appendColorizedLine(SpannableStringBuilder ssb, String rawLine) {
        if (rawLine == null || rawLine.trim().isEmpty()) return;
        String line = rawLine.trim();
        if (line.startsWith("[JELLYFIN]")) line = line.substring("[JELLYFIN]".length()).trim();

        // Determine level: ERR, WRN, INF, DBG
        String lower = line.toLowerCase(Locale.ROOT);
        int levelColor = Color.parseColor("#34D399"); // Mint/Sage for INFO default
        String levelBadge = "INF";
        if (lower.contains("[err]") || lower.contains("[error]") || lower.contains("error:")
                || lower.contains("fail") || lower.contains("exception") || lower.contains("[ftl]")
                || lower.contains("fatal")) {
            levelColor = getDangerColor(); // Bright Red
            levelBadge = "ERR";
        } else if (lower.contains("[wrn]") || lower.contains("[warn]") || lower.contains("warning:")) {
            levelColor = getWarningColor(); // Warm Safety Orange
            levelBadge = "WRN";
        } else if (lower.contains("[dbg]") || lower.contains("[debug]")) {
            levelColor = Color.parseColor("#94A3B8"); // Slate
            levelBadge = "DBG";
        }

        // If level filter is active, check match
        if ("ERROR".equals(selectedLogLevel) && !levelBadge.equals("ERR")) return;
        if ("WARNING".equals(selectedLogLevel) && !levelBadge.equals("WRN") && !levelBadge.equals("ERR")) return;
        if ("INFO".equals(selectedLogLevel) && !levelBadge.equals("INF")) return;

        // Service tag color
        int serviceColor = getServiceColor("JELLYFIN");

        int tagStart = ssb.length();
        ssb.append("[JELLYFIN] ");
        int tagEnd = ssb.length();
        ssb.setSpan(new ForegroundColorSpan(serviceColor), tagStart, tagEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new StyleSpan(Typeface.BOLD), tagStart, tagEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        // Clean up redundant Microsoft/Emby namespaces in line
        String cleanLine = line.replace("Microsoft.Hosting.Lifetime: ", "")
                .replace("Jellyfin.Server.Implementations.ApplicationHost: ", "App: ")
                .replace("Emby.Server.Implementations.HttpServer.HttpListenerHost: ", "Http: ")
                .replace("Emby.Server.Implementations.IO.LibraryMonitor: ", "Library: ")
                .replace("Emby.Server.Implementations.ScheduledTasks.TaskManager: ", "Task: ");

        // Append and color body text
        int lineStart = ssb.length();
        ssb.append(cleanLine).append("\n");
        int lineEnd = ssb.length();

        int msgColor = levelBadge.equals("ERR") ? Color.parseColor("#FCA5A5")
                : (levelBadge.equals("WRN") ? Color.parseColor("#FDE68A") : Color.parseColor("#D4D4D8"));
        ssb.setSpan(new ForegroundColorSpan(msgColor), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void refreshUnifiedLogsDisplay() {
        if (logsOutputText == null) return;

        SpannableStringBuilder ssb = new SpannableStringBuilder();
        int lineCount = 0;

        if (!JellyfinBootstrapper.isInitialized(this)) {
            logsOutputText.setText("--- Jellyfin server runtime is not installed ---");
            logsOutputText.setTextColor(Color.parseColor("#71717A"));
            if (logsStatusSubtitle != null) logsStatusSubtitle.setText("Not installed");
            return;
        }
        if (controller != null) {
            String raw = showingDiskLog ? controller.getDiskLogs() : controller.getLogs();
            if (showingDiskLog && (raw == null || raw.isEmpty())) raw = controller.getLogs();
            if (raw != null && !raw.isEmpty()) {
                String[] lines = raw.split("\n");
                for (int i = Math.max(0, lines.length - 250); i < lines.length; i++) {
                    appendColorizedLine(ssb, lines[i]);
                    lineCount++;
                }
            }
            if (lineCount == 0 && controller.getPreservedErrorCount() > 0) {
                String errs = controller.getPreservedErrorLogs();
                if (errs != null && !errs.isEmpty()) {
                    for (String l : errs.split("\n")) {
                        appendColorizedLine(ssb, l);
                        lineCount++;
                    }
                }
            }
        }

        if (ssb.length() == 0) {
            logsOutputText.setText("--- No logs recorded for [" + "JELLYFIN" + "] with filter [" + selectedLogLevel + "] ---");
            logsOutputText.setTextColor(Color.parseColor("#71717A"));
        } else {
            logsOutputText.setText(ssb);
        }

        if (logsStatusSubtitle != null) {
            logsStatusSubtitle.setText("[JELLYFIN] - " + lineCount + " lines (" + selectedLogLevel + ") - Auto-scroll: " + (autoScrollEnabled ? "ON" : "OFF"));
        }

        if (autoScrollEnabled && logsScrollView != null) {
            logsScrollView.postDelayed(() -> {
                if (logsScrollView != null) {
                    View child = logsScrollView.getChildAt(0);
                    if (child != null) {
                        int diff = child.getBottom() - (logsScrollView.getHeight() + logsScrollView.getScrollY());
                        if (diff <= dp(140)) {
                            logsScrollView.fullScroll(View.FOCUS_DOWN);
                        }
                    } else {
                        logsScrollView.fullScroll(View.FOCUS_DOWN);
                    }
                }
            }, 40);
        }
    }

    private View buildLogsTab() {
        return new View(this);
    }

    private void refreshLogsDisplay() {
        refreshUnifiedLogsDisplay();
    }

    @Override
    public void onLogAppended() {
        scheduleThrottledLogUpdate();
    }

    private void scheduleThrottledLogUpdate() {
        if (logUpdatePending) return;
        logUpdatePending = true;
        logUpdateHandler.postDelayed(() -> {
            logUpdatePending = false;
            if (isFinishing() || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && isDestroyed())) return;
            if (setupOverlayView != null && setupOverlayView.getVisibility() == View.VISIBLE) {
                updateSetupLogSummary();
            }
            if ((activeTab == 2 || activeTab == 4) && logsOutputText != null) {
                boolean atBottom = isScrollAtBottom(logsScrollView);
                refreshUnifiedLogsDisplay();
                if (autoScrollEnabled && atBottom && logsScrollView != null) {
                    logsScrollView.post(() -> logsScrollView.fullScroll(View.FOCUS_DOWN));
                }
            }
        }, 150);
    }

    private void updateSetupLogSummary() {
        if (setupLogSummaryText == null || controller == null) return;
        String logs = controller.getLogs();
        if (logs != null && !logs.isEmpty()) {
            String[] lines = logs.split("\n");
            int start = Math.max(0, lines.length - 4);
            StringBuilder lastFew = new StringBuilder();
            for (int i = start; i < lines.length; i++) {
                if (lines[i].trim().isEmpty()) continue;
                if (lastFew.length() > 0) lastFew.append("\n");
                lastFew.append(lines[i].trim());
            }
            setupLogSummaryText.setText(lastFew.toString());
        }
    }

    private boolean isScrollAtBottom(ScrollView scroll) {
        if (scroll == null) return true;
        View child = scroll.getChildAt(0);
        if (child == null) return true;
        int diff = (child.getBottom() - (scroll.getHeight() + scroll.getScrollY()));
        return diff <= dp(60);
    }

    // -- Tab 3: Settings View (Integrated Settings & Media Storage) ------------

    // -- Tab 3: Settings View (Professional Grouped Architecture & Storage Bar) ------------

    private View buildSettingsTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setSmoothScrollingEnabled(true);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(getBgColor());

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(14), dp(20), dp(110));

        // -- Settings Page Header ---------------------------------
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(0, dp(4), 0, dp(14));

        TextView title = new TextView(this);
        title.setText("SETTINGS");
        title.setTextSize(18);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#F4F4F5"));
        header.addView(title);

        TextView sub = new TextView(this);
        sub.setText("System configuration, storage breakdown, and preferences.");
        sub.setTextSize(11);
        sub.setTextColor(Color.parseColor("#71717A"));
        sub.setPadding(0, dp(2), 0, 0);
        header.addView(sub);

        layout.addView(header);

        // Section 1: GENERAL & STARTUP (At top as requested)
        layout.addView(buildGeneralSection());

        // Section 2: FISHBOWL STORAGE (Hardware runtime & app footprint)
        layout.addView(buildStorageSection());

        // Section 3: PERMISSIONS & SYSTEM HEALTH (Drawer)
        layout.addView(buildPermissionsSection());

        // Section: SECURITY & SERVICE IDENTITY (Drawer)
        layout.addView(buildSecuritySection());

        // Section: DIAGNOSTICS CENTRE
        layout.addView(buildDiagnosticsSection());

        // Section 4: PLAYBACK & STREAMING CODECS (Drawer)
        layout.addView(buildStreamingSection());

        // Section 5: SOFTWARE UPDATES (Drawer)
        layout.addView(buildUpdatesSection());

        // Section 6: BACKUP & RESTORE (Drawer)
        layout.addView(buildBackupRestoreSection());

        // Section 7: MOVIE IMPORTER (Drawer - Downloads & Folder Organizer)
        layout.addView(buildMovieImporterSection());

        // Section 8: ABOUT FISHBOWL (Drawer - Specs, Architecture & Licenses)
        layout.addView(buildAboutSection());

        // Community & GitHub Issue Actions (Directly outside any card/box)
        LinearLayout communityRow = new LinearLayout(this);
        communityRow.setOrientation(LinearLayout.HORIZONTAL);
        communityRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams cParams = new LinearLayout.LayoutParams(-1, -2);
        cParams.topMargin = dp(4);
        cParams.bottomMargin = dp(14);
        communityRow.setLayoutParams(cParams);

        Button btnGithub = createPixelButton("GITHUB", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnGithub.setTextSize(10f);
        btnGithub.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/waadarsh/Pocketfin")));
            } catch (Throwable t) {
                Toast.makeText(this, "Could not open browser: https://github.com/waadarsh/Pocketfin", Toast.LENGTH_LONG).show();
            }
        });
        communityRow.addView(btnGithub, new LinearLayout.LayoutParams(0, dp(38), 1.0f));

        View comSp = new View(this);
        communityRow.addView(comSp, new LinearLayout.LayoutParams(dp(10), 1));

        Button btnReport = createPixelButton("REPORT A BUG", getSurfaceElevatedColor(), getAccentColor());
        btnReport.setTextSize(10f);
        btnReport.setOnClickListener(v -> com.fishbowl.app.diagnostics.BugReportHelper.openBugReportFlow(this, null, null));
        communityRow.addView(btnReport, new LinearLayout.LayoutParams(0, dp(38), 1.0f));

        layout.addView(communityRow);

        scroll.addView(layout);
        refreshStorageBar();
        return scroll;
    }

    private LinearLayout createSettingsSectionCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(Color.parseColor("#0C0D10"), dp(12)));
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView createSettingsSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextColor(Color.parseColor("#71717A"));
        tv.setLetterSpacing(0.08f);
        tv.setPadding(dp(4), dp(6), 0, dp(6));
        return tv;
    }

    private View createSettingsDivider() {
        View v = new View(this);
        v.setBackgroundColor(Color.argb(12, 255, 255, 255));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(10);
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout createSettingsNavRow(String title, String subtitle, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        row.setClickable(true);
        row.setFocusable(true);
        if (onClick != null) row.setOnClickListener(onClick);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tView = new TextView(this);
        tView.setText(title);
        tView.setTextSize(13.5f);
        tView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tView.setTextColor(Color.parseColor("#F4F4F5"));
        textCol.addView(tView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sView = new TextView(this);
            sView.setText(subtitle);
            sView.setTextSize(11f);
            sView.setTextColor(Color.parseColor("#71717A"));
            sView.setPadding(0, dp(2), 0, 0);
            textCol.addView(sView);
        }

        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextSize(18f);
        chevron.setTypeface(Typeface.DEFAULT_BOLD);
        chevron.setTextColor(Color.parseColor("#71717A"));
        chevron.setPadding(dp(8), 0, dp(4), 0);
        row.addView(chevron);

        return row;
    }

    // -- Section 1: Fishbowl Storage with Segmented Color Bar -------------------

    private View buildStorageSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);

        section.addView(createSettingsSectionHeader("POCKETFIN STORAGE"));

        LinearLayout card = createSettingsSectionCard();

        storageHeaderTitle = new TextView(this);
        storageHeaderTitle.setText("Pocketfin Storage");
        storageHeaderTitle.setTextSize(20f);
        storageHeaderTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        storageHeaderTitle.setTextColor(Color.parseColor("#F4F4F5"));
        card.addView(storageHeaderTitle);

        storageHeaderSubtitle = new TextView(this);
        storageHeaderSubtitle.setText("Calculating storage breakdown...");
        storageHeaderSubtitle.setTextSize(11f);
        storageHeaderSubtitle.setTextColor(Color.parseColor("#71717A"));
        storageHeaderSubtitle.setPadding(0, dp(2), 0, dp(10));
        card.addView(storageHeaderSubtitle);

        // Segmented Storage Bar (100% of Fishbowl used)
        storageBarContainer = new LinearLayout(this);
        storageBarContainer.setOrientation(LinearLayout.HORIZONTAL);
        storageBarContainer.setBackground(createRoundedDrawable(Color.parseColor("#18181B"), dp(5)));
        storageBarContainer.setPadding(dp(2), dp(2), dp(2), dp(2));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, dp(10));
        barLp.bottomMargin = dp(12);
        storageBarContainer.setLayoutParams(barLp);
        card.addView(storageBarContainer);

        // Detailed Breakdown List (What took place inside Fishbowl)
        storageLegendContainer = new LinearLayout(this);
        storageLegendContainer.setOrientation(LinearLayout.VERTICAL);
        storageLegendContainer.setPadding(0, 0, 0, dp(4));
        card.addView(storageLegendContainer);

        card.addView(createSettingsDivider());

        // Manage Storage & Clear Cache Actions Row
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(6), 0, dp(2));

        Button btnManage = createPixelButton("MANAGE STORAGE", Color.parseColor("#18191E"), Color.parseColor("#F4F4F5"));
        btnManage.setTextSize(10f);
        btnManage.setOnClickListener(v -> startActivity(new Intent(this, JellyfinStorageActivity.class)));
        actionRow.addView(btnManage, new LinearLayout.LayoutParams(0, dp(36), 1.0f));

        View aSpacer = new View(this);
        actionRow.addView(aSpacer, new LinearLayout.LayoutParams(dp(8), 1));

        Button btnClear = createPixelButton("CLEAR CACHE", Color.parseColor("#1C1014"), Color.parseColor("#FDA4AF"));
        btnClear.setTextSize(10f);
        btnClear.setOnClickListener(v -> showClearCacheConfirmation());
        actionRow.addView(btnClear, new LinearLayout.LayoutParams(0, dp(36), 1.0f));

        card.addView(actionRow);

        section.addView(card);

        externalStorageSection = new LinearLayout(this);
        externalStorageSection.setOrientation(LinearLayout.VERTICAL);
        externalStorageSection.setVisibility(View.GONE);
        section.addView(externalStorageSection);

        return section;
    }

    private void refreshStorageBar() {
        if (storageBarContainer == null) return;
        new Thread(() -> {
            try {
                // Query connected external storage safely on background thread
                List<StorageDriveHelper.DriveInfo> extDrives = MediaStorageManager.getConnectedExternalDrives(this);

                File prefix = com.termux.shared.termux.TermuxConstants.TERMUX_PREFIX_DIR;
                File home = com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR;
                File servicesDir = new File(home, "services");
                File dataDir = new File(home, ".local/share/jellyfin");
                File configDir = new File(home, ".config");
                File cacheDir = new File(home, ".cache");

                File dataAppDir = new File(getApplicationInfo().dataDir);
                long fullDataDirBytes = calculateDirSize(dataAppDir);

                long apkBytes = 0;
                try {
                    String pkgCodePath = getPackageCodePath();
                    if (pkgCodePath != null) {
                        File apkFile = new File(pkgCodePath);
                        if (apkFile.exists()) {
                            apkBytes = apkFile.length();
                        }
                    }
                } catch (Throwable ignored) {}

                long totalAppFootprint = fullDataDirBytes + apkBytes;

                // Query StorageStatsManager for system-accurate storage if available
                long systemQueryTotal = 0;
                long systemQueryCache = 0;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    try {
                        android.app.usage.StorageStatsManager statsManager = (android.app.usage.StorageStatsManager) getSystemService(Context.STORAGE_STATS_SERVICE);
                        android.os.storage.StorageManager storageManager = (android.os.storage.StorageManager) getSystemService(Context.STORAGE_SERVICE);
                        if (statsManager != null && storageManager != null) {
                            java.util.UUID uuid = storageManager.getUuidForPath(dataAppDir);
                            android.app.usage.StorageStats stats = statsManager.queryStatsForUid(uuid, android.os.Process.myUid());
                            systemQueryCache = stats.getCacheBytes();
                            systemQueryTotal = stats.getAppBytes() + stats.getDataBytes() + systemQueryCache;
                        }
                    } catch (Throwable ignored) {}
                }

                // 1. Companion Runtimes & Binaries: /usr (base runtimes) + /home/services (Servarr binaries)
                long usrBytes = calculateDirSize(prefix);
                long servicesBytes = calculateDirSize(servicesDir);
                long runtimeBytes = usrBytes + servicesBytes;

                // 2. Jellyfin Server & Databases: Jellyfin data (.local), configs (.config), and base app code
                long jellyfinDataBytes = calculateDirSize(dataDir);
                long totalConfigBytes = calculateDirSize(configDir);
                long dataBytes = jellyfinDataBytes + totalConfigBytes + apkBytes;

                // 3. Cache, Transcodes & Logs: cache directory + internal cache + logs
                long systemCache = calculateDirSize(getCacheDir()) + calculateDirSize(cacheDir);
                long rawCache = Math.max(systemCache, Math.max(systemQueryCache, totalAppFootprint - runtimeBytes - dataBytes));
                final long cacheBytes = Math.max(systemCache, rawCache);

                final long totalHardwareUsed = Math.max(systemQueryTotal, Math.max(totalAppFootprint, runtimeBytes + dataBytes + cacheBytes));

                runOnUiThread(() -> {
                    updateStorageBarUI(totalHardwareUsed, dataBytes, runtimeBytes, cacheBytes);
                    updateExternalStorageUI(extDrives);
                });
            } catch (Throwable t) {
                Log.w(TAG, "Storage breakdown failed: " + t.getMessage());
            }
        }, "StorageBreakdownThread").start();
    }

    private void updateExternalStorageUI(List<StorageDriveHelper.DriveInfo> extDrives) {
        if (externalStorageSection == null) return;
        if (extDrives == null || extDrives.isEmpty()) {
            externalStorageSection.setVisibility(View.GONE);
            externalStorageSection.removeAllViews();
            return;
        }

        externalStorageSection.setVisibility(View.VISIBLE);
        externalStorageSection.removeAllViews();
        externalStorageSection.addView(createSettingsSectionHeader("DETECTED EXTERNAL STORAGE"));

        for (StorageDriveHelper.DriveInfo drive : extDrives) {
            if (drive == null) continue;
            LinearLayout card = createSettingsSectionCard();

            // Row 1: Drive Icon, Name, and Status Badge
            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            ImageView driveIcon = new ImageView(this);
            driveIcon.setImageResource(R.drawable.ic_storage);
            driveIcon.setColorFilter(Color.parseColor("#10B981"));
            headerRow.addView(driveIcon, new LinearLayout.LayoutParams(dp(26), dp(26)));

            View hSpacer = new View(this);
            headerRow.addView(hSpacer, new LinearLayout.LayoutParams(dp(10), 1));

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            TextView dName = new TextView(this);
            dName.setText(drive.name != null ? drive.name : "External Drive");
            dName.setTextSize(14.5f);
            dName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            dName.setTextColor(Color.parseColor("#F4F4F5"));
            titleCol.addView(dName);

            TextView dPath = new TextView(this);
            dPath.setText(drive.rootPath != null ? drive.rootPath : "/storage");
            dPath.setTextSize(11f);
            dPath.setTextColor(Color.parseColor("#71717A"));
            titleCol.addView(dPath);
            headerRow.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

            TextView statusBadge = new TextView(this);
            boolean isReadOnly = Environment.MEDIA_MOUNTED_READ_ONLY.equalsIgnoreCase(drive.state);
            statusBadge.setText(isReadOnly ? "READ-ONLY" : "MOUNTED (RW)");
            statusBadge.setTextSize(9.5f);
            statusBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            statusBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
            statusBadge.setBackground(createRoundedDrawable(
                    isReadOnly ? Color.parseColor("#332200") : Color.parseColor("#06331C"), dp(4)));
            statusBadge.setTextColor(isReadOnly ? Color.parseColor("#F59E0B") : Color.parseColor("#10B981"));
            headerRow.addView(statusBadge);

            card.addView(headerRow);

            // Row 2: Capacity Stats
            long total = drive.totalBytes;
            long free = drive.freeBytes;
            long used = Math.max(0, total - free);

            TextView statsTv = new TextView(this);
            if (total > 0) {
                statsTv.setText(MediaStorageManager.formatBytes(used) + " used of " +
                        MediaStorageManager.formatBytes(total) + " (" + MediaStorageManager.formatBytes(free) + " free)");
            } else {
                statsTv.setText("Storage capacity: Ready • Direct mount");
            }
            statsTv.setTextSize(11.5f);
            statsTv.setTextColor(Color.parseColor("#A1A1AA"));
            statsTv.setPadding(0, dp(10), 0, dp(6));
            card.addView(statsTv);

            // Row 3: Progress Bar
            if (total > 0) {
                LinearLayout barCont = new LinearLayout(this);
                barCont.setOrientation(LinearLayout.HORIZONTAL);
                barCont.setBackground(createRoundedDrawable(Color.parseColor("#18181B"), dp(5)));
                barCont.setPadding(dp(2), dp(2), dp(2), dp(2));
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-1, dp(8));
                bLp.bottomMargin = dp(10);
                barCont.setLayoutParams(bLp);

                addBarSegment(barCont, used, total, Color.parseColor("#10B981"));
                card.addView(barCont);
            }

            // Row 4: Anti-Corruption Guard Shield Banner
            LinearLayout shieldBox = new LinearLayout(this);
            shieldBox.setOrientation(LinearLayout.VERTICAL);
            shieldBox.setBackground(createBorderedRoundedDrawable(Color.parseColor("#071912"), Color.parseColor("#0F3D2A"), dp(1), dp(8)));
            shieldBox.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
            sLp.bottomMargin = dp(10);
            shieldBox.setLayoutParams(sLp);

            TextView shieldTitle = new TextView(this);
            shieldTitle.setText("ANTI-CORRUPTION GUARD ACTIVE");
            shieldTitle.setTextSize(10f);
            shieldTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            shieldTitle.setTextColor(Color.parseColor("#34D399"));
            shieldBox.addView(shieldTitle);

            TextView shieldSub = new TextView(this);
            shieldSub.setText("Buffered atomic writes protect FAT/exFAT tables. Safe Sync commits all buffers to disk.");
            shieldSub.setTextSize(10.5f);
            shieldSub.setTextColor(Color.parseColor("#94A3B8"));
            shieldSub.setPadding(0, dp(2), 0, 0);
            shieldBox.addView(shieldSub);

            card.addView(shieldBox);

            // Row 5: Action Buttons (Safe Flush & Storage Manager)
            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);

            Button btnSync = createPixelButton("SAFE FLUSH & SYNC", Color.parseColor("#132F23"), Color.parseColor("#34D399"));
            btnSync.setTextSize(10f);
            btnSync.setOnClickListener(v -> {
                btnSync.setEnabled(false);
                btnSync.setText("SYNCING...");
                new Thread(() -> {
                    boolean ok = MediaStorageManager.flushAndSyncStorage();
                    runOnUiThread(() -> {
                        btnSync.setEnabled(true);
                        btnSync.setText("SAFE FLUSH & SYNC");
                        Toast.makeText(this, ok ? "Storage buffers synced safely! Safe to unmount when idle." : "Storage sync completed.", Toast.LENGTH_SHORT).show();
                    });
                }).start();
            });
            actRow.addView(btnSync, new LinearLayout.LayoutParams(0, dp(36), 1.0f));

            View aSp = new View(this);
            actRow.addView(aSp, new LinearLayout.LayoutParams(dp(8), 1));

            Button btnOpenMgr = createPixelButton("MANAGE DRIVE", Color.parseColor("#18191E"), Color.parseColor("#F4F4F5"));
            btnOpenMgr.setTextSize(10f);
            btnOpenMgr.setOnClickListener(v -> startActivity(new Intent(this, JellyfinStorageActivity.class)));
            actRow.addView(btnOpenMgr, new LinearLayout.LayoutParams(0, dp(36), 1.0f));

            card.addView(actRow);
            externalStorageSection.addView(card);
        }
    }

    private void updateStorageBarUI(long totalHardwareUsed, long dataBytes, long runtimeBytes, long cacheBytes) {
        if (storageHeaderTitle != null) {
            storageHeaderTitle.setText(MediaStorageManager.formatBytes(totalHardwareUsed) + " App Footprint");
        }
        if (storageHeaderSubtitle != null) {
            storageHeaderSubtitle.setText("Hardware storage • Server runtime, databases & cache");
        }

        if (storageBarContainer != null) {
            storageBarContainer.removeAllViews();

            long displayTotal = totalHardwareUsed;
            if (displayTotal <= 0) displayTotal = 1;

            // App Hardware Breakdown:
            // 1. Companion Runtimes (Amber)
            // 2. Jellyfin Server & DB (Violet)
            // 3. Cache & Logs (Rose)
            addBarSegment(storageBarContainer, runtimeBytes, displayTotal, Color.parseColor("#F59E0B")); // Amber
            addBarSegment(storageBarContainer, dataBytes, displayTotal, Color.parseColor("#8B5CF6"));    // Violet
            addBarSegment(storageBarContainer, cacheBytes, displayTotal, Color.parseColor("#F43F5E"));   // Rose
        }

        if (storageLegendContainer != null) {
            storageLegendContainer.removeAllViews();

            View compItem = createStorageBreakdownItem(
                    Color.parseColor("#F59E0B"), "Server Runtime",
                    "Jellyfin, .NET, FFmpeg and tools", runtimeBytes, totalHardwareUsed);
            compItem.setBackground(createBorderedRoundedDrawable(Color.TRANSPARENT, Color.argb(18, 255, 255, 255), dp(1), dp(6)));
            compItem.setPadding(dp(6), dp(4), dp(6), dp(4));
            storageLegendContainer.addView(compItem);
            storageLegendContainer.addView(createSettingsDivider());

            View jfItem = createStorageBreakdownItem(
                    Color.parseColor("#8B5CF6"), "Jellyfin Server & Databases",
                    "SQLite metadata, posters, and user watch history • Tap for details", dataBytes, totalHardwareUsed);
            jfItem.setClickable(true);
            jfItem.setFocusable(true);
            jfItem.setBackground(createBorderedRoundedDrawable(Color.TRANSPARENT, Color.argb(18, 255, 255, 255), dp(1), dp(6)));
            jfItem.setPadding(dp(6), dp(4), dp(6), dp(4));
            jfItem.setOnClickListener(v -> showJellyfinDatabaseBreakdownDialog());
            storageLegendContainer.addView(jfItem);
            storageLegendContainer.addView(createSettingsDivider());

            View cacheItem = createStorageBreakdownItem(
                    Color.parseColor("#F43F5E"), "Cache, Transcodes & Logs",
                    "FFmpeg transcoding buffer, HTTP cache, and logs • Tap for details", cacheBytes, totalHardwareUsed);
            cacheItem.setClickable(true);
            cacheItem.setFocusable(true);
            cacheItem.setBackground(createBorderedRoundedDrawable(Color.TRANSPARENT, Color.argb(18, 255, 255, 255), dp(1), dp(6)));
            cacheItem.setPadding(dp(6), dp(4), dp(6), dp(4));
            cacheItem.setOnClickListener(v -> showCacheStorageBreakdownDialog());
            storageLegendContainer.addView(cacheItem);
        }
    }

    private void showJellyfinDatabaseBreakdownDialog() {
        OledProgressDialog progress = showOledProgressDialog("ANALYZING DATABASES", "Calculating itemized Jellyfin server breakdown...");
        new Thread(() -> {
            try {
                File home = com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR;
                File jfShare = new File(home, ".local/share/jellyfin");
                File jfData = new File(jfShare, "data");
                File jfMetadata = new File(jfShare, "metadata");
                File jfPlugins = new File(jfShare, "plugins");
                File jfRoot = new File(jfShare, "root");
                File jfConfig = new File(home, ".config/jellyfin");

                long dataDbBytes = calculateDirSize(jfData);
                long metadataBytes = calculateDirSize(jfMetadata);
                long pluginsBytes = calculateDirSize(jfPlugins);
                long rootBytes = calculateDirSize(jfRoot);
                long configBytes = calculateDirSize(jfConfig);

                long apkBytes = 0;
                try {
                    String pkgCodePath = getPackageCodePath();
                    if (pkgCodePath != null) {
                        File apkFile = new File(pkgCodePath);
                        if (apkFile.exists()) apkBytes = apkFile.length();
                    }
                } catch (Throwable ignored) {}

                long totalBytes = dataDbBytes + metadataBytes + pluginsBytes + rootBytes + configBytes + apkBytes;
                final long finalApkBytes = apkBytes;

                runOnUiThread(() -> {
                    progress.dismiss();

                    LinearLayout content = new LinearLayout(this);
                    content.setOrientation(LinearLayout.VERTICAL);
                    content.setPadding(0, dp(4), 0, dp(8));

                    TextView sub = new TextView(this);
                    sub.setText("Total Jellyfin Server & Database Footprint: " + MediaStorageManager.formatBytes(totalBytes));
                    sub.setTextSize(11f);
                    sub.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    sub.setTextColor(Color.parseColor("#8B5CF6"));
                    sub.setPadding(0, dp(2), 0, dp(12));
                    content.addView(sub);

                    if (dataDbBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#8B5CF6"), "SQLite Databases & User State", "jellyfin.db, library.db, users.db, watch states & playback progress", dataDbBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (metadataBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#A78BFA"), "Metadata & Poster Artwork", "Movie covers, TV backdrops, actor portraits & chapter images", metadataBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (pluginsBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#C4B5FD"), "Installed Plugins & Assemblies", "Community plugin DLLs, manifests, and package configurations", pluginsBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (configBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#6366F1"), "Server XML Configurations", "system.xml, encoding.xml, network.xml, transcoding rules", configBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (rootBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#818CF8"), "Virtual Library Links", "Folder mapping links connecting your media libraries", rootBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (finalApkBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#71717A"), "App Package & Native Engines", "Base Android APK and bundled native architecture libraries", finalApkBytes, totalBytes));
                    }

                    showOledDialog("Jellyfin Server & Databases", "Itemized breakdown of Jellyfin server core data and databases", content, null, 0, null, "CLOSE", null);
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Toast.makeText(this, "Failed to analyze databases: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void showCacheStorageBreakdownDialog() {
        OledProgressDialog progress = showOledProgressDialog("ANALYZING CACHE", "Calculating cache and transcoding buffer...");
        new Thread(() -> {
            try {
                File home = com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR;
                File jfShare = new File(home, ".local/share/jellyfin");
                File jfLog = new File(jfShare, "log");
                File jfCache = new File(home, ".cache/jellyfin");
                File jfTranscodes = new File(jfCache, "transcodes");

                long transcodeBytes = calculateDirSize(jfTranscodes);
                long fullCacheBytes = calculateDirSize(jfCache);
                long webCacheBytes = Math.max(0, fullCacheBytes - transcodeBytes);
                long logBytes = calculateDirSize(jfLog);
                long appCacheBytes = calculateDirSize(getCacheDir());

                long totalBytes = transcodeBytes + webCacheBytes + logBytes + appCacheBytes;

                runOnUiThread(() -> {
                    progress.dismiss();

                    LinearLayout content = new LinearLayout(this);
                    content.setOrientation(LinearLayout.VERTICAL);
                    content.setPadding(0, dp(4), 0, dp(8));

                    TextView sub = new TextView(this);
                    sub.setText("Total Temporary & Cache Footprint: " + MediaStorageManager.formatBytes(totalBytes));
                    sub.setTextSize(11f);
                    sub.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    sub.setTextColor(Color.parseColor("#F43F5E"));
                    sub.setPadding(0, dp(2), 0, dp(12));
                    content.addView(sub);

                    if (transcodeBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#F43F5E"), "Active Transcoding Buffer", "Temporary HLS video fragments, transcoded audio & video chunks", transcodeBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (webCacheBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#FB7185"), "Web & Metadata API Cache", "Cached TheMovieDB / Fanart.tv requests & Web UI assets", webCacheBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (logBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#E11D48"), "Server Execution Logs", "Jellyfin runtime logs tracking playback sessions and system events", logBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }
                    if (appCacheBytes > 0) {
                        content.addView(createStorageBreakdownItem(Color.parseColor("#9F1239"), "Internal App WebView Cache", "Android WebView cache, temporary thumbnail rendering cache", appCacheBytes, totalBytes));
                        content.addView(createSettingsDivider());
                    }

                    Button btnClear = createOutlinePixelButton("PURGE TEMPORARY CACHE (" + MediaStorageManager.formatBytes(totalBytes) + ")", Color.parseColor("#F43F5E"), Color.parseColor("#F43F5E"));
                    btnClear.setTextSize(10.5f);
                    btnClear.setOnClickListener(v -> showClearCacheConfirmation());
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(38));
                    clp.topMargin = dp(8);
                    content.addView(btnClear, clp);

                    showOledDialog("Cache, Transcodes & Logs", "Itemized breakdown of temporary cache and transcodes", content, null, 0, null, "CLOSE", null);
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    progress.dismiss();
                    Toast.makeText(this, "Failed to analyze cache: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void addBarSegment(LinearLayout parent, long bytes, long total, int color) {
        if (bytes <= 0) return;
        float weight = (float) bytes / total;
        weight = Math.max(0.02f, weight);

        View segment = new View(this);
        segment.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, weight);
        lp.rightMargin = dp(1);
        segment.setLayoutParams(lp);
        parent.addView(segment);
    }

    private View createStorageBreakdownItem(int color, String title, String subtitle, long bytes, long totalBytes) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(0, dp(4), 0, dp(4));

        View dot = new View(this);
        dot.setBackground(createRoundedDrawable(color, dp(4)));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.rightMargin = dp(10);
        item.addView(dot, dotLp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(13f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleTv.setTextColor(Color.parseColor("#F4F4F5"));
        textCol.addView(titleTv);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subTv = new TextView(this);
            subTv.setText(subtitle);
            subTv.setTextSize(10.5f);
            subTv.setTextColor(Color.parseColor("#71717A"));
            subTv.setPadding(0, dp(1), 0, 0);
            textCol.addView(subTv);
        }
        item.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        LinearLayout valCol = new LinearLayout(this);
        valCol.setOrientation(LinearLayout.VERTICAL);
        valCol.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

        TextView valTv = new TextView(this);
        valTv.setText(MediaStorageManager.formatBytes(bytes));
        valTv.setTextSize(12.5f);
        valTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        valTv.setTextColor(Color.parseColor("#E4E4E7"));
        valCol.addView(valTv);

        int pct = totalBytes > 0 ? (int) Math.round((double) bytes * 100.0 / totalBytes) : 0;
        TextView pctTv = new TextView(this);
        pctTv.setText(pct + "%");
        pctTv.setTextSize(10f);
        pctTv.setTextColor(Color.parseColor("#71717A"));
        valCol.addView(pctTv);

        item.addView(valCol);
        return item;
    }

    // -- Section 1: General & Startup -----------------------------------------

    private View buildGeneralSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.addView(createSettingsSectionHeader("GENERAL & STARTUP"));

        LinearLayout card = createSettingsSectionCard();

        // Row 1A: Auto-Start on App Launch (Jellyfin Only)
        LinearLayout autoStartAppRow = new LinearLayout(this);
        autoStartAppRow.setOrientation(LinearLayout.HORIZONTAL);
        autoStartAppRow.setGravity(Gravity.CENTER_VERTICAL);
        autoStartAppRow.setPadding(0, dp(2), 0, dp(4));

        LinearLayout asAppTextCol = new LinearLayout(this);
        asAppTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView asAppTitle = new TextView(this);
        asAppTitle.setText("Start on App Launch");
        asAppTitle.setTextSize(13.5f);
        asAppTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        asAppTitle.setTextColor(Color.parseColor("#F4F4F5"));
        asAppTextCol.addView(asAppTitle);

        TextView asAppSub = new TextView(this);
        asAppSub.setText("Automatically start Jellyfin server when opening Pocketfin (Jellyfin only)");
        asAppSub.setTextSize(11f);
        asAppSub.setTextColor(Color.parseColor("#71717A"));
        asAppSub.setPadding(0, dp(2), 0, 0);
        asAppTextCol.addView(asAppSub);
        autoStartAppRow.addView(asAppTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Switch autoStartAppSwitch = new Switch(this);
        SharedPreferences prefs = getFishbowlPrefs();
        boolean appLaunchDefault = prefs.getBoolean("auto_start_app", prefs.getBoolean("auto_start", false));
        autoStartAppSwitch.setChecked(appLaunchDefault);
        autoStartAppSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("auto_start_app", checked).putBoolean("auto_start", checked).apply();
            if (checked) {
                triggerAutoStartOnAppLaunchIfEnabled();
            }
        });
        autoStartAppRow.addView(autoStartAppSwitch);
        card.addView(autoStartAppRow);
        card.addView(createSettingsDivider());

        // Row 2: Quick Settings Tile
        LinearLayout qsRow = new LinearLayout(this);
        qsRow.setOrientation(LinearLayout.HORIZONTAL);
        qsRow.setGravity(Gravity.CENTER_VERTICAL);
        qsRow.setPadding(0, dp(2), 0, dp(4));

        LinearLayout qsTextCol = new LinearLayout(this);
        qsTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView qsTitle = new TextView(this);
        qsTitle.setText("Quick Settings Tile");
        qsTitle.setTextSize(13.5f);
        qsTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        qsTitle.setTextColor(Color.parseColor("#F4F4F5"));
        qsTextCol.addView(qsTitle);

        TextView qsSub = new TextView(this);
        qsSub.setText("Toggle Jellyfin server and check live status from notification shade");
        qsSub.setTextSize(11f);
        qsSub.setTextColor(Color.parseColor("#71717A"));
        qsSub.setPadding(0, dp(2), 0, 0);
        qsTextCol.addView(qsSub);
        qsRow.addView(qsTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Button btnAddTile = createPixelButton("ADD TILE", Color.argb(25, 56, 189, 248), Color.parseColor("#38BDF8"));
        btnAddTile.setTextSize(10f);
        btnAddTile.setPadding(dp(10), 0, dp(10), 0);
        btnAddTile.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                FishbowlQuickSettingsTileService.requestAddTile(this,
                    () -> Toast.makeText(this, "Pocketfin Quick Settings tile added!", Toast.LENGTH_SHORT).show(),
                    () -> Toast.makeText(this, "Quick Settings tile request cancelled or already present.", Toast.LENGTH_SHORT).show()
                );
            } else {
                Toast.makeText(this, "To add the Pocketfin tile: swipe down twice from the top of your screen, tap Edit (pencil icon), and drag the Pocketfin tile into active tiles.", Toast.LENGTH_LONG).show();
            }
        });
        qsRow.addView(btnAddTile, new LinearLayout.LayoutParams(-2, dp(32)));
        card.addView(qsRow);

        section.addView(card);
        return section;
    }

    // -- Section 3: Permissions & Background Survival (Drawer) -----------------

    
    private View buildDiagnosticsSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.addView(createSettingsSectionHeader("DIAGNOSTICS CENTRE"));

        LinearLayout card = createSettingsSectionCard();
        TextView diagTitle = new TextView(this);
        diagTitle.setText("System & Port Diagnostics");
        diagTitle.setTextSize(15f);
        diagTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        diagTitle.setTextColor(Color.WHITE);
        card.addView(diagTitle);

        TextView diagSub = new TextView(this);
        diagSub.setText("Check the server port, device ABI compatibility, and disk headroom.");
        diagSub.setTextSize(11f);
        diagSub.setTextColor(Color.parseColor("#71717A"));
        diagSub.setPadding(0, dp(2), 0, dp(12));
        card.addView(diagSub);

        Button btnRunDiag = createPixelButton("RUN DIAGNOSTICS", Color.parseColor("#18191E"), Color.parseColor("#38BDF8"));
        btnRunDiag.setTextSize(10.5f);
        btnRunDiag.setOnClickListener(v -> showDiagnosticsModal());
        card.addView(btnRunDiag, new LinearLayout.LayoutParams(-1, dp(40)));

        section.addView(card);
        return section;
    }

    private View buildPermissionsSection() {
        return buildCollapsibleCard(
                "Permissions & Background Survival",
                "Storage access • Battery optimization • Autostart",
                buildPermissionsCard(),
                false
        );
    }

    private View buildSecuritySection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // Minimal Jellyfin User Accounts & Credentials Manager
        content.addView(buildSecurityJellyfinUsersCard());

        return buildCollapsibleCard(
                "Security & Identity",
                "Jellyfin user credentials & password management",
                content,
                false
        );
    }

    private View buildSecurityJellyfinUsersCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, dp(2), 0, dp(6));

        TextView title = new TextView(this);
        title.setText("JELLYFIN ACCOUNTS");
        title.setTextSize(11f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.WHITE);
        hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView btnRefresh = new TextView(this);
        btnRefresh.setText("REFRESH");
        btnRefresh.setTextSize(10f);
        btnRefresh.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnRefresh.setTextColor(getAccentColor());
        btnRefresh.setPadding(dp(6), dp(2), dp(6), dp(2));
        btnRefresh.setOnClickListener(v -> refreshSecurityUsersUI());
        hdr.addView(btnRefresh);

        card.addView(hdr);

        securityUsersContainer = new LinearLayout(this);
        securityUsersContainer.setOrientation(LinearLayout.VERTICAL);
        card.addView(securityUsersContainer);

        refreshSecurityUsersUI();
        return card;
    }

    private void refreshSecurityUsersUI() {
        if (securityUsersContainer == null) return;
        bgExecutor.execute(() -> {
            List<com.fishbowl.app.security.FishbowlSecurityManager.JellyfinUserRecord> users =
                    com.fishbowl.app.security.FishbowlSecurityManager.getRegisteredUsers(this);

            runOnUiThread(() -> {
                if (securityUsersContainer == null) return;
                securityUsersContainer.removeAllViews();

                if (users.isEmpty()) {
                    TextView emptyTv = new TextView(this);
                    emptyTv.setText("No Jellyfin users configured in jellyfin.db yet. Complete onboarding in Jellyfin Web client.");
                    emptyTv.setTextSize(11f);
                    emptyTv.setTextColor(Color.parseColor("#71717A"));
                    emptyTv.setPadding(0, dp(4), 0, dp(4));
                    securityUsersContainer.addView(emptyTv);
                    return;
                }

                for (com.fishbowl.app.security.FishbowlSecurityManager.JellyfinUserRecord u : users) {
                    LinearLayout uRow = new LinearLayout(this);
                    uRow.setOrientation(LinearLayout.VERTICAL);
                    uRow.setPadding(dp(12), dp(10), dp(12), dp(10));
                    uRow.setBackground(createBorderedRoundedDrawable(
                            Color.parseColor("#0E1015"), Color.parseColor("#27272A"), dp(1), dp(8)));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = dp(8);
                    uRow.setLayoutParams(lp);

                    // Top Row: Username + Admin Badge + Password Status
                    LinearLayout topRow = new LinearLayout(this);
                    topRow.setOrientation(LinearLayout.HORIZONTAL);
                    topRow.setGravity(Gravity.CENTER_VERTICAL);

                    TextView nameTv = new TextView(this);
                    nameTv.setText(u.getUsername());
                    nameTv.setTextSize(13f);
                    nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    nameTv.setTextColor(Color.WHITE);
                    topRow.addView(nameTv, new LinearLayout.LayoutParams(0, -2, 1.0f));

                    if (u.isAdmin()) {
                        TextView bAdmin = new TextView(this);
                        bAdmin.setText("ADMIN");
                        bAdmin.setTextSize(8.5f);
                        bAdmin.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                        bAdmin.setTextColor(Color.parseColor("#A78BFA"));
                        bAdmin.setPadding(dp(5), dp(2), dp(5), dp(2));
                        bAdmin.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#7C3AED"), dp(1), dp(4)));
                        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
                        bLp.rightMargin = dp(6);
                        topRow.addView(bAdmin, bLp);
                    }

                    boolean hasPass = u.getHasPassword();
                    TextView bPass = new TextView(this);
                    bPass.setText(hasPass ? "PASSWORD SET" : "NO PASSWORD");
                    bPass.setTextSize(8.5f);
                    bPass.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    bPass.setTextColor(hasPass ? Color.parseColor("#34D399") : Color.parseColor("#F59E0B"));
                    bPass.setPadding(dp(5), dp(2), dp(5), dp(2));
                    bPass.setBackground(createBorderedRoundedDrawable(
                            Color.parseColor("#18181B"),
                            hasPass ? Color.parseColor("#059669") : Color.parseColor("#D97706"),
                            dp(1), dp(4)));
                    topRow.addView(bPass);

                    uRow.addView(topRow);

                    // Minimal Actions: Clean compact button bar
                    LinearLayout btnRow = new LinearLayout(this);
                    btnRow.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(-1, dp(30));
                    btnLp.topMargin = dp(8);
                    btnRow.setLayoutParams(btnLp);

                    Button btnSetPass = createPixelButton("SET PASSWORD", Color.parseColor("#1C1E24"), Color.WHITE);
                    btnSetPass.setTextSize(9f);
                    btnSetPass.setOnClickListener(v -> showSetPasswordDialog(u.getUsername()));
                    btnRow.addView(btnSetPass, new LinearLayout.LayoutParams(0, -1, 1.0f));

                    View gap = new View(this);
                    btnRow.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));

                    Button btnReset = createPixelButton("RESET TO BLANK", Color.parseColor("#18181B"), Color.parseColor("#EF4444"));
                    btnReset.setTextSize(9f);
                    btnReset.setOnClickListener(v -> showResetPasswordConfirmation(u.getUsername()));
                    btnRow.addView(btnReset, new LinearLayout.LayoutParams(0, -1, 1.0f));

                    uRow.addView(btnRow);

                    securityUsersContainer.addView(uRow);
                }
            });
        });
    }

    private void showSetPasswordDialog(String username) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView desc = new TextView(this);
        desc.setText("Enter the new password for '" + username + "'. It will be securely hashed with PBKDF2-SHA512 directly into jellyfin.db.");
        desc.setTextSize(11.5f);
        desc.setTextColor(Color.parseColor("#A1A1AA"));
        desc.setPadding(0, 0, 0, dp(12));
        content.addView(desc);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Enter new password");
        input.setHintTextColor(Color.parseColor("#71717A"));
        input.setTextColor(Color.WHITE);
        input.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(8)));
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setTextSize(13f);
        input.setTypeface(Typeface.MONOSPACE);
        content.addView(input);

        showOledDialog(
                "Set Password",
                "User: " + username,
                content,
                "SAVE PASSWORD",
                getAccentColor(),
                () -> {
                    String newPass = input.getText() != null ? input.getText().toString().trim() : "";
                    if (newPass.isEmpty()) {
                        Toast.makeText(this, "Password cannot be empty. Use 'RESET TO BLANK' if you want no password.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    boolean ok = com.fishbowl.app.security.FishbowlSecurityManager.setPassword(this, username, newPass);
                    if (ok) {
                        Toast.makeText(this, "Password for '" + username + "' saved successfully.", Toast.LENGTH_LONG).show();
                        refreshSecurityUsersUI();
                        refreshHomeAccountsUI();
                    } else {
                        Toast.makeText(this, "Failed to save password. Is database locked?", Toast.LENGTH_LONG).show();
                    }
                },
                "CANCEL",
                null
        );
    }

    private void showResetPasswordConfirmation(String username) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView desc = new TextView(this);
        desc.setText("Are you sure you want to clear the password for '" + username + "'?\n\nThis writes directly into jellyfin.db. You will immediately be able to log in by leaving the password field blank.");
        desc.setTextSize(11.5f);
        desc.setTextColor(Color.parseColor("#A1A1AA"));
        desc.setLineSpacing(dp(2), 1.15f);
        content.addView(desc);

        showOledDialog(
                "Reset Password to Blank?",
                "User: " + username,
                content,
                "RESET TO BLANK",
                getDangerColor(),
                () -> {
                    boolean ok = com.fishbowl.app.security.FishbowlSecurityManager.resetPasswordToBlank(this, username);
                    if (ok) {
                        Toast.makeText(this, "Password for '" + username + "' reset to blank.", Toast.LENGTH_LONG).show();
                        refreshSecurityUsersUI();
                        refreshHomeAccountsUI();
                    } else {
                        Toast.makeText(this, "Could not reset password. Is database locked?", Toast.LENGTH_LONG).show();
                    }
                },
                "CANCEL",
                null
        );
    }

    private View buildSecurityZombieQuarantineCard() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView title = new TextView(this);
        title.setText("ZOMBIE PROCESS SAFEGUARD");
        title.setTextSize(10.5f);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#34D399"));
        row.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Auto-kill active: Service ports (8096, 7878, 8989, 9696, 9117, 9091, 5055, 6767, 8686) are automatically reclaimed to prevent conflicts and CPU drain.");
        sub.setTextSize(9.5f);
        sub.setTypeface(Typeface.MONOSPACE);
        sub.setTextColor(Color.parseColor("#71717A"));
        sub.setPadding(0, dp(2), 0, 0);
        row.addView(sub);

        return row;
    }

    // -- Section 4: Playback & Streaming Codecs (Drawer) ----------------------

    private View buildStreamingSection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        content.addView(buildSpecRow("Transcoding Engine", "Inbuilt Auto (Direct Play / HW Fallback)"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Supported Video Codecs", "H.264, HEVC, AV1, VP9"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Supported Audio Codecs", "AAC, Opus, FLAC, MP3, AC3"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Subtitle Renderer", "Embedded Subtitles (libass)"));
        content.addView(createSettingsDivider());
        content.addView(buildVideoChipRow());
        content.addView(createSettingsDivider());

        // Diagnostic benchmarks action
        LinearLayout diagRow = new LinearLayout(this);
        diagRow.setOrientation(LinearLayout.HORIZONTAL);
        diagRow.setGravity(Gravity.CENTER_VERTICAL);
        diagRow.setPadding(0, dp(4), 0, dp(2));

        LinearLayout dTextCol = new LinearLayout(this);
        dTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView dTitle = new TextView(this);
        dTitle.setText("Engine Diagnostics");
        dTitle.setTextSize(13f);
        dTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        dTitle.setTextColor(Color.parseColor("#F4F4F5"));
        dTextCol.addView(dTitle);

        TextView dSub = new TextView(this);
        dSub.setText("Benchmark hardware codecs and audio transcoding");
        dSub.setTextSize(10.5f);
        dSub.setTextColor(Color.parseColor("#71717A"));
        dSub.setPadding(0, dp(1), 0, 0);
        dTextCol.addView(dSub);
        diagRow.addView(dTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Button btnRunDiag = createPixelButton("BENCHMARKS", getSurfaceElevatedColor(), getAccentColor());
        btnRunDiag.setTextSize(10f);
        btnRunDiag.setOnClickListener(v -> showTranscodingBenchmarksDialog());
        diagRow.addView(btnRunDiag, new LinearLayout.LayoutParams(dp(100), dp(32)));

        content.addView(diagRow);

        return buildCollapsibleCard(
                "Playback & Codecs",
                "Inbuilt automatic engine • H.264, HEVC, AV1, VP9",
                content,
                false
        );
    }

    private View buildVideoChipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(4));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Use phone's video chip");
        title.setTextSize(13f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#F4F4F5"));
        textCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Transcode with less processor use and heat. Falls back to software if the chip cannot handle a video.");
        sub.setTextSize(10.5f);
        sub.setTextColor(Color.parseColor("#71717A"));
        sub.setPadding(0, dp(1), 0, 0);
        textCol.addView(sub);
        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Switch chipSwitch = new Switch(this);
        chipSwitch.setChecked(VideoChip.isSwitchedOn());
        chipSwitch.setOnCheckedChangeListener((v, checked) -> {
            if (!VideoChip.setSwitchedOn(checked)) {
                Toast.makeText(this, "Could not save this setting", Toast.LENGTH_SHORT).show();
            }
        });
        row.addView(chipSwitch);
        return row;
    }

    // -- Section 6: Software Updates (Drawer) ----------------------------------

    private View buildUpdatesSection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // Row 1: Update Channel
        LinearLayout channelRow = new LinearLayout(this);
        channelRow.setOrientation(LinearLayout.HORIZONTAL);
        channelRow.setGravity(Gravity.CENTER_VERTICAL);
        channelRow.setPadding(0, dp(2), 0, dp(6));

        LinearLayout chTextCol = new LinearLayout(this);
        chTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView chTitle = new TextView(this);
        chTitle.setText("Update Channel");
        chTitle.setTextSize(13.5f);
        chTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        chTitle.setTextColor(Color.parseColor("#F4F4F5"));
        chTextCol.addView(chTitle);

        updateChannelBadge = new TextView(this);
        updateChannelBadge.setTextSize(11f);
        updateChannelBadge.setTextColor(Color.parseColor("#71717A"));
        updateChannelBadge.setPadding(0, dp(2), 0, 0);
        chTextCol.addView(updateChannelBadge);
        channelRow.addView(chTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        // Modern Segmented Pill Container
        LinearLayout pillContainer = new LinearLayout(this);
        pillContainer.setOrientation(LinearLayout.HORIZONTAL);
        pillContainer.setGravity(Gravity.CENTER_VERTICAL);
        pillContainer.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#27272A"), dp(1), dp(8)));
        pillContainer.setPadding(dp(2), dp(2), dp(2), dp(2));

        btnChannelStable = new Button(this);
        btnChannelStable.setText("STABLE");
        btnChannelStable.setTextSize(10f);
        btnChannelStable.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnChannelStable.setPadding(dp(12), 0, dp(12), 0);
        btnChannelStable.setGravity(Gravity.CENTER);
        btnChannelStable.setMinHeight(0);
        btnChannelStable.setMinimumHeight(0);
        btnChannelStable.setOnClickListener(v -> {
            UpdateManager.getInstance(this).setUpdateChannel(UpdateManager.CHANNEL_STABLE);
            updateChannelSelectionUI();
            UpdateManager.getInstance(this).checkForUpdates(this, true);
        });
        pillContainer.addView(btnChannelStable, new LinearLayout.LayoutParams(-2, dp(28)));

        btnChannelBeta = new Button(this);
        btnChannelBeta.setText("BETA");
        btnChannelBeta.setTextSize(10f);
        btnChannelBeta.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnChannelBeta.setPadding(dp(12), 0, dp(12), 0);
        btnChannelBeta.setGravity(Gravity.CENTER);
        btnChannelBeta.setMinHeight(0);
        btnChannelBeta.setMinimumHeight(0);
        btnChannelBeta.setOnClickListener(v -> {
            UpdateManager.getInstance(this).setUpdateChannel(UpdateManager.CHANNEL_BETA);
            updateChannelSelectionUI();
            UpdateManager.getInstance(this).checkForUpdates(this, true);
        });
        pillContainer.addView(btnChannelBeta, new LinearLayout.LayoutParams(-2, dp(28)));

        channelRow.addView(pillContainer, new LinearLayout.LayoutParams(-2, dp(32)));

        content.addView(channelRow);
        updateChannelSelectionUI();

        content.addView(createSettingsDivider());

        // Row 2: Software Updates Check
        LinearLayout updateRow = new LinearLayout(this);
        updateRow.setOrientation(LinearLayout.HORIZONTAL);
        updateRow.setGravity(Gravity.CENTER_VERTICAL);
        updateRow.setPadding(0, dp(2), 0, dp(4));

        LinearLayout uTextCol = new LinearLayout(this);
        uTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView uTitle = new TextView(this);
        uTitle.setText("Software Version");
        uTitle.setTextSize(13.5f);
        uTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        uTitle.setTextColor(Color.parseColor("#F4F4F5"));
        uTextCol.addView(uTitle);

        updateStatusText = new TextView(this);
        updateStatusText.setText("v" + com.termux.BuildConfig.VERSION_NAME + " (Installed)");
        updateStatusText.setTextSize(11f);
        updateStatusText.setTextColor(Color.parseColor("#71717A"));
        updateStatusText.setPadding(0, dp(2), 0, 0);
        uTextCol.addView(updateStatusText);
        updateRow.addView(uTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        updateActionBtn = createPixelButton("CHECK FOR UPDATES", getAccentColor(), Color.WHITE);
        updateActionBtn.setTextSize(10f);
        updateRow.addView(updateActionBtn, new LinearLayout.LayoutParams(-2, dp(34)));

        content.addView(updateRow);

        updateForceDownloadBtn = createPixelButton("Force Re-download / Test OTA", getSurfaceElevatedColor(), Color.parseColor("#81C784"));
        updateForceDownloadBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams pF = new LinearLayout.LayoutParams(-1, dp(36));
        pF.topMargin = dp(6);
        content.addView(updateForceDownloadBtn, pF);

        content.addView(createSettingsDivider());

        // Integrated Services Matrix Header
        TextView servicesHeading = new TextView(this);
        servicesHeading.setText("COMPANION SERVICES & ENGINES");
        servicesHeading.setTextSize(10.5f);
        servicesHeading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        servicesHeading.setTextColor(getAccentColor());
        servicesHeading.setLetterSpacing(0.06f);
        servicesHeading.setPadding(0, dp(10), 0, dp(4));
        content.addView(servicesHeading);

        for (UpdateManager.ServiceVersionInfo svc : UpdateManager.getInstance(this).getUniversalServiceVersionMatrix()) {
            content.addView(buildServiceUpdateRow(svc));
            content.addView(createSettingsDivider());
        }

        boolean isBeta = UpdateManager.CHANNEL_BETA.equals(UpdateManager.getInstance(this).getUpdateChannel());
        return buildCollapsibleCard(
                "Software Updates",
                "Channel: " + (isBeta ? "Beta" : "Stable") + " • OTA updates",
                content,
                false
        );
    }

    private View buildServiceUpdateRow(UpdateManager.ServiceVersionInfo svc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(svc.displayName);
        tvName.setTextSize(13f);
        tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvName.setTextColor(Color.parseColor("#F4F4F5"));
        textCol.addView(tvName);

        TextView tvDesc = new TextView(this);
        tvDesc.setText("v" + svc.installedVersion + " • " + svc.notes);
        tvDesc.setTextSize(11f);
        tvDesc.setTextColor(Color.parseColor("#71717A"));
        tvDesc.setPadding(0, dp(2), 0, 0);
        textCol.addView(tvDesc);

        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView badge = new TextView(this);
        if ("jellyfin".equalsIgnoreCase(svc.serviceId)) {
            badge.setText("[v12.3 COMPATIBLE]");
            badge.setTextColor(Color.parseColor("#38BDF8"));
            badge.setBackground(createBorderedRoundedDrawable(Color.parseColor("#0C2333"), Color.parseColor("#0369A1"), dp(1), dp(6)));
        } else if (svc.updateAvailable) {
            badge.setText("[UPDATE]");
            badge.setTextColor(Color.parseColor("#F59E0B"));
            badge.setBackground(createBorderedRoundedDrawable(Color.parseColor("#271C0C"), Color.parseColor("#78350F"), dp(1), dp(6)));
        } else {
            badge.setText("[UP TO DATE]");
            badge.setTextColor(Color.parseColor("#81C784"));
            badge.setBackground(createBorderedRoundedDrawable(Color.parseColor("#14291E"), Color.parseColor("#1B4D2E"), dp(1), dp(6)));
        }
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        row.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        if ("jellyfin".equalsIgnoreCase(svc.serviceId)) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                UpdateManager.JellyfinCompatibilityReport report = UpdateManager.getInstance(this).checkJellyfinCompatibility(this);
                TextView tv = new TextView(this);
                tv.setText(report.summary);
                tv.setTextSize(11.5f);
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextColor(Color.parseColor("#E4E4E7"));
                tv.setLineSpacing(dp(3), 1.2f);
                tv.setPadding(0, dp(4), 0, dp(8));
                showOledDialog("JELLYFIN v12.3 COMPATIBILITY",
                        "System Requirements & Architecture Verification",
                        tv,
                        "OK", getAccentColor(), null, null, null);
            });
        }

        return row;
    }

    // -- Section 6: Backup & Restore (1-Tap Export/Import & Migration) ----------

    private View buildBackupRestoreSection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView descTv = new TextView(this);
        descTv.setText("Create a portable compressed backup of your Pocketfin settings, credentials, and service configurations, or restore from an existing backup archive.");
        descTv.setTextSize(12f);
        descTv.setTextColor(Color.parseColor("#A1A1AA"));
        descTv.setLineSpacing(dp(3), 1.15f);
        descTv.setPadding(0, dp(2), 0, dp(10));
        content.addView(descTv);

        // Status Snapshot Card
        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setBackground(createBorderedRoundedDrawable(Color.parseColor("#14151A"), Color.parseColor("#27272A"), dp(1), dp(8)));
        statusCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView statusTitle = new TextView(this);
        statusTitle.setText("BACKUP SNAPSHOT");
        statusTitle.setTextSize(10.5f);
        statusTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        statusTitle.setTextColor(Color.parseColor("#71717A"));
        statusCard.addView(statusTitle);

        backupStatusTv = new TextView(this);
        backupStatusTv.setTextSize(12.5f);
        backupStatusTv.setTextColor(Color.parseColor("#F4F4F5"));
        backupStatusTv.setPadding(0, dp(4), 0, dp(2));
        statusCard.addView(backupStatusTv);

        TextView locTv = new TextView(this);
        locTv.setText("Directory: /Download/" + BackupRestoreManager.BACKUP_DIR_NAME);
        locTv.setTextSize(11f);
        locTv.setTextColor(Color.parseColor("#A1A1AA"));
        statusCard.addView(locTv);

        content.addView(statusCard);
        updateBackupStatusUI();

        // Action Buttons Row
        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams aParams = new LinearLayout.LayoutParams(-1, -2);
        aParams.topMargin = dp(10);
        actionsRow.setLayoutParams(aParams);

        Button btnExport = new Button(this);
        btnExport.setText("EXPORT BACKUP");
        btnExport.setTextSize(11f);
        btnExport.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnExport.setTextColor(Color.parseColor("#090A0F"));
        btnExport.setBackground(createBorderedRoundedDrawable(Color.parseColor("#55A9A0"), Color.parseColor("#55A9A0"), 0, dp(8)));
        btnExport.setOnClickListener(v -> triggerExportBackup());
        LinearLayout.LayoutParams b1P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b1P.rightMargin = dp(6);
        actionsRow.addView(btnExport, b1P);

        Button btnRestore = new Button(this);
        btnRestore.setText("RESTORE...");
        btnRestore.setTextSize(11f);
        btnRestore.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnRestore.setTextColor(Color.parseColor("#F4F4F5"));
        btnRestore.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(8)));
        btnRestore.setOnClickListener(v -> showRestoreOptionsDialog());
        LinearLayout.LayoutParams b2P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b2P.leftMargin = dp(6);
        actionsRow.addView(btnRestore, b2P);

        content.addView(actionsRow);

        return buildCollapsibleCard(
                "Backup & Restore",
                "Export / import configurations & migration",
                content,
                false
        );
    }

    private void updateBackupStatusUI() {
        if (backupStatusTv == null) return;
        SharedPreferences sp = getSharedPreferences("fishbowl_settings", MODE_PRIVATE);
        long lastTime = sp.getLong(BackupRestoreManager.PREF_LAST_BACKUP_TIME, 0);
        long lastSize = sp.getLong(BackupRestoreManager.PREF_LAST_BACKUP_SIZE, 0);
        if (lastTime > 0) {
            String dateStr = new SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(new Date(lastTime));
            backupStatusTv.setText("Last Exported: " + dateStr + (lastSize > 0 ? " (" + MediaStorageManager.formatBytes(lastSize) + ")" : ""));
        } else {
            List<File> existing = BackupRestoreManager.listExistingBackups(this);
            if (!existing.isEmpty()) {
                File latest = existing.get(0);
                String dateStr = new SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(new Date(latest.lastModified()));
                backupStatusTv.setText("Latest Found: " + dateStr + " (" + MediaStorageManager.formatBytes(latest.length()) + ")");
            } else {
                backupStatusTv.setText("No backups created yet");
            }
        }
    }

    private Dialog createBackupProgressDialog(String titleText, String initialMsg, TextView[] msgHolder) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(12)));
        box.setPadding(dp(20), dp(18), dp(20), dp(18));
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView t = new TextView(this);
        t.setText(titleText);
        t.setTextSize(14f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(t);

        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminate(true);
        LinearLayout.LayoutParams pbP = new LinearLayout.LayoutParams(dp(36), dp(36));
        pbP.topMargin = dp(14);
        pbP.bottomMargin = dp(10);
        box.addView(pb, pbP);

        TextView msgTv = new TextView(this);
        msgTv.setText(initialMsg);
        msgTv.setTextSize(11.5f);
        msgTv.setTextColor(Color.parseColor("#A1A1AA"));
        msgTv.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(msgTv);
        if (msgHolder != null && msgHolder.length > 0) {
            msgHolder[0] = msgTv;
        }

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams wlp = new WindowManager.LayoutParams();
            wlp.copyFrom(d.getWindow().getAttributes());
            wlp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88);
            wlp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(wlp);
        }
        return d;
    }

    private void triggerExportBackup() {
        TextView[] msgHolder = new TextView[1];
        Dialog progressDialog = createBackupProgressDialog("EXPORTING BACKUP", "Staging preferences and service configs...", msgHolder);
        progressDialog.show();

        BackupRestoreManager.exportBackup(this, new BackupRestoreManager.BackupCallback() {
            @Override
            public void onProgress(String message) {
                if (msgHolder[0] != null) {
                    msgHolder[0].setText(message);
                }
            }

            @Override
            public void onSuccess(File backupFile, long fileSizeBytes, int itemsCount) {
                progressDialog.dismiss();
                updateBackupStatusUI();
                showBackupExportedModal(backupFile, fileSizeBytes, itemsCount);
            }

            @Override
            public void onError(String error) {
                progressDialog.dismiss();
                Toast.makeText(FishbowlActivity.this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showBackupExportedModal(File backupFile, long sizeBytes, int itemsCount) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(12)));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText("BACKUP EXPORTED");
        title.setTextSize(14f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#55A9A0"));
        box.addView(title);

        TextView info = new TextView(this);
        info.setText("Pocketfin configuration archive created successfully:\n\n"
                + "File: " + backupFile.getName() + "\n"
                + "Size: " + MediaStorageManager.formatBytes(sizeBytes) + "\n"
                + "Items: " + itemsCount + " files\n"
                + "Path: " + backupFile.getAbsolutePath());
        info.setTextSize(11.5f);
        info.setTextColor(Color.parseColor("#D4D4D8"));
        info.setLineSpacing(dp(2), 1.15f);
        info.setPadding(0, dp(10), 0, dp(14));
        box.addView(info);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        Button btnShare = new Button(this);
        btnShare.setText("SHARE / SEND");
        btnShare.setTextSize(11f);
        btnShare.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnShare.setTextColor(Color.parseColor("#090A0F"));
        btnShare.setBackground(createBorderedRoundedDrawable(Color.parseColor("#55A9A0"), Color.parseColor("#55A9A0"), 0, dp(8)));
        btnShare.setOnClickListener(v -> {
            BackupRestoreManager.shareBackupFile(this, backupFile);
        });
        LinearLayout.LayoutParams b1P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b1P.rightMargin = dp(6);
        btnRow.addView(btnShare, b1P);

        Button btnDone = new Button(this);
        btnDone.setText("DONE");
        btnDone.setTextSize(11f);
        btnDone.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnDone.setTextColor(Color.parseColor("#F4F4F5"));
        btnDone.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(8)));
        btnDone.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams b2P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b2P.leftMargin = dp(6);
        btnRow.addView(btnDone, b2P);

        box.addView(btnRow);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams wlp = new WindowManager.LayoutParams();
            wlp.copyFrom(d.getWindow().getAttributes());
            wlp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            wlp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(wlp);
        }
        d.show();
    }

    private void showRestoreOptionsDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(12)));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        scroll.addView(box);

        TextView title = new TextView(this);
        title.setText("RESTORE CONFIGURATION");
        title.setTextSize(14f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.WHITE);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Select a backup to restore preferences and service configs:");
        sub.setTextSize(11.5f);
        sub.setTextColor(Color.parseColor("#71717A"));
        sub.setPadding(0, dp(4), 0, dp(12));
        box.addView(sub);

        List<File> backups = BackupRestoreManager.listExistingBackups(this);
        if (backups.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText("No backups found in /Download/" + BackupRestoreManager.BACKUP_DIR_NAME);
            emptyTv.setTextSize(11f);
            emptyTv.setTextColor(Color.parseColor("#A1A1AA"));
            emptyTv.setPadding(0, dp(6), 0, dp(12));
            box.addView(emptyTv);
        } else {
            for (File bf : backups) {
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setBackground(createBorderedRoundedDrawable(Color.parseColor("#14151A"), Color.parseColor("#27272A"), dp(1), dp(8)));
                item.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams iP = new LinearLayout.LayoutParams(-1, -2);
                iP.bottomMargin = dp(8);
                item.setLayoutParams(iP);

                TextView nameTv = new TextView(this);
                nameTv.setText(bf.getName());
                nameTv.setTextSize(12f);
                nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                nameTv.setTextColor(Color.parseColor("#F4F4F5"));
                item.addView(nameTv);

                String dateStr = new SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(new Date(bf.lastModified()));
                TextView metaTv = new TextView(this);
                metaTv.setText(dateStr + " • " + MediaStorageManager.formatBytes(bf.length()));
                metaTv.setTextSize(10.5f);
                metaTv.setTextColor(Color.parseColor("#71717A"));
                metaTv.setPadding(0, dp(2), 0, 0);
                item.addView(metaTv);

                item.setOnClickListener(v -> {
                    d.dismiss();
                    confirmAndRestoreFromFile(bf);
                });

                box.addView(item);
            }
        }

        // File picker button (SAF)
        Button btnPickFile = new Button(this);
        btnPickFile.setText("CHOOSE FROM FILES... (SAF)");
        btnPickFile.setTextSize(11f);
        btnPickFile.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnPickFile.setTextColor(Color.parseColor("#55A9A0"));
        btnPickFile.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#55A9A0"), dp(1), dp(8)));
        btnPickFile.setOnClickListener(v -> {
            d.dismiss();
            launchFilePickerForRestore();
        });
        LinearLayout.LayoutParams pickP = new LinearLayout.LayoutParams(-1, dp(38));
        pickP.topMargin = dp(4);
        pickP.bottomMargin = dp(8);
        box.addView(btnPickFile, pickP);

        // Cancel
        Button btnCancel = new Button(this);
        btnCancel.setText("CANCEL");
        btnCancel.setTextSize(11f);
        btnCancel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btnCancel.setTextColor(Color.parseColor("#A1A1AA"));
        btnCancel.setBackground(createBorderedRoundedDrawable(Color.TRANSPARENT, Color.parseColor("#27272A"), dp(1), dp(8)));
        btnCancel.setOnClickListener(v -> d.dismiss());
        box.addView(btnCancel, new LinearLayout.LayoutParams(-1, dp(36)));

        d.setContentView(scroll);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams wlp = new WindowManager.LayoutParams();
            wlp.copyFrom(d.getWindow().getAttributes());
            wlp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            wlp.height = (int) (getResources().getDisplayMetrics().heightPixels * 0.65);
            d.getWindow().setAttributes(wlp);
        }
        d.show();
    }

    private void launchFilePickerForRestore() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            restoreFilePickerLauncher.launch(Intent.createChooser(intent, "Select Pocketfin Backup (.zip)"));
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot open file picker: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmAndRestoreFromFile(File file) {
        showConfirmRestoreDialog(file.getName(), () -> {
            TextView[] msgHolder = new TextView[1];
            Dialog progressDialog = createBackupProgressDialog("RESTORING CONFIGURATION", "Extracting and applying configuration files...", msgHolder);
            progressDialog.show();

            BackupRestoreManager.restoreBackup(this, file, new BackupRestoreManager.RestoreCallback() {
                @Override
                public void onProgress(String message) {
                    if (msgHolder[0] != null) {
                        msgHolder[0].setText(message);
                    }
                }

                @Override
                public void onSuccess(int restoredPrefsCount, int restoredConfigsCount) {
                    progressDialog.dismiss();
                    showRestoreSuccessModal(restoredPrefsCount, restoredConfigsCount);
                }

                @Override
                public void onError(String error) {
                    progressDialog.dismiss();
                    Toast.makeText(FishbowlActivity.this, error, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void confirmAndRestoreFromUri(Uri uri) {
        showConfirmRestoreDialog("Selected File Archive", () -> {
            TextView[] msgHolder = new TextView[1];
            Dialog progressDialog = createBackupProgressDialog("RESTORING CONFIGURATION", "Extracting and applying configuration files...", msgHolder);
            progressDialog.show();

            BackupRestoreManager.restoreBackup(this, uri, new BackupRestoreManager.RestoreCallback() {
                @Override
                public void onProgress(String message) {
                    if (msgHolder[0] != null) {
                        msgHolder[0].setText(message);
                    }
                }

                @Override
                public void onSuccess(int restoredPrefsCount, int restoredConfigsCount) {
                    progressDialog.dismiss();
                    showRestoreSuccessModal(restoredPrefsCount, restoredConfigsCount);
                }

                @Override
                public void onError(String error) {
                    progressDialog.dismiss();
                    Toast.makeText(FishbowlActivity.this, error, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void showConfirmRestoreDialog(String sourceName, Runnable onConfirmed) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(12)));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText("CONFIRM RESTORE");
        title.setTextSize(14f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#FFD51E"));
        box.addView(title);

        TextView msg = new TextView(this);
        msg.setText("Restoring from:\n" + sourceName + "\n\n"
                + "This will overwrite your current Pocketfin preferences, API keys, and media service configurations with the backup archive.\n\n"
                + "Are you sure you want to proceed?");
        msg.setTextSize(11.5f);
        msg.setTextColor(Color.parseColor("#D4D4D8"));
        msg.setLineSpacing(dp(2), 1.15f);
        msg.setPadding(0, dp(10), 0, dp(14));
        box.addView(msg);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        Button btnProceed = new Button(this);
        btnProceed.setText("RESTORE NOW");
        btnProceed.setTextSize(11f);
        btnProceed.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnProceed.setTextColor(Color.BLACK);
        btnProceed.setBackground(createBorderedRoundedDrawable(Color.parseColor("#FFD51E"), Color.parseColor("#FFD51E"), 0, dp(8)));
        btnProceed.setOnClickListener(v -> {
            d.dismiss();
            if (onConfirmed != null) onConfirmed.run();
        });
        LinearLayout.LayoutParams b1P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b1P.rightMargin = dp(6);
        btnRow.addView(btnProceed, b1P);

        Button btnCancel = new Button(this);
        btnCancel.setText("CANCEL");
        btnCancel.setTextSize(11f);
        btnCancel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnCancel.setTextColor(Color.parseColor("#F4F4F5"));
        btnCancel.setBackground(createBorderedRoundedDrawable(Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(8)));
        btnCancel.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams b2P = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b2P.leftMargin = dp(6);
        btnRow.addView(btnCancel, b2P);

        box.addView(btnRow);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams wlp = new WindowManager.LayoutParams();
            wlp.copyFrom(d.getWindow().getAttributes());
            wlp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            wlp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(wlp);
        }
        d.show();
    }

    private void showRestoreSuccessModal(int prefsCount, int configsCount) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createBorderedRoundedDrawable(Color.BLACK, Color.parseColor("#27272A"), dp(1), dp(12)));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText("CONFIGURATION RESTORED");
        title.setTextSize(14f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#55A9A0"));
        box.addView(title);

        TextView info = new TextView(this);
        info.setText("Successfully restored configuration files:\n\n"
                + "• Preferences: " + prefsCount + " files\n"
                + "• Service Configs: " + configsCount + " files\n\n"
                + "To ensure all running daemons reload their restored configuration and credentials, please restart services.");
        info.setTextSize(11.5f);
        info.setTextColor(Color.parseColor("#D4D4D8"));
        info.setLineSpacing(dp(2), 1.15f);
        info.setPadding(0, dp(10), 0, dp(14));
        box.addView(info);

        Button btnRestart = new Button(this);
        btnRestart.setText("RESTART SERVICES NOW");
        btnRestart.setTextSize(11f);
        btnRestart.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnRestart.setTextColor(Color.parseColor("#090A0F"));
        btnRestart.setBackground(createBorderedRoundedDrawable(Color.parseColor("#55A9A0"), Color.parseColor("#55A9A0"), 0, dp(8)));
        btnRestart.setOnClickListener(v -> {
            d.dismiss();
            triggerServerAction(JellyfinServerService.ACTION_STOP_ALL);
            mainHandler.postDelayed(() -> triggerServerAction(JellyfinServerService.ACTION_START_ALL), 1000);
            Toast.makeText(this, "Restarting all services...", Toast.LENGTH_SHORT).show();
            mainHandler.postDelayed(() -> {
                updateBackupStatusUI();
            }, 1200);
        });
        box.addView(btnRestart, new LinearLayout.LayoutParams(-1, dp(40)));

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setDimAmount(0.85f);
            WindowManager.LayoutParams wlp = new WindowManager.LayoutParams();
            wlp.copyFrom(d.getWindow().getAttributes());
            wlp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            wlp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(wlp);
        }
        d.show();
    }

    // -- Tools Quick-Access Actions (Home Tab) ---------------------------------

    private View buildHomeToolsSection() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        row.setLayoutParams(lp);

        Button btnImporter = createPixelButton("MOVIE IMPORTER", getSurfaceElevatedColor(), Color.WHITE);
        btnImporter.setTextSize(10f);
        btnImporter.setOnClickListener(v -> startActivity(new Intent(this, com.fishbowl.app.importer.MovieImportActivity.class)));
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(36), 1.0f);
        p1.rightMargin = dp(5);
        row.addView(btnImporter, p1);

        Button btnStorage = createPixelButton("MEDIA STORAGE", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnStorage.setTextSize(10f);
        btnStorage.setOnClickListener(v -> startActivity(new Intent(this, JellyfinStorageActivity.class)));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(36), 1.0f);
        p2.leftMargin = dp(5);
        row.addView(btnStorage, p2);

        return row;
    }

    // -- Section 7: Movie Importer (Drawer - Downloads & Folder Organizer) ------

    private View buildMovieImporterSection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView descTv = new TextView(this);
        descTv.setText("Organize browser-downloaded video files into standard Jellyfin movie folder structures (e.g. Movie Title (Year)/Movie Title (Year).ext) with automatic metadata matching.");
        descTv.setTextSize(12f);
        descTv.setTextColor(Color.parseColor("#A1A1AA"));
        descTv.setLineSpacing(dp(3), 1.15f);
        descTv.setPadding(0, dp(2), 0, dp(10));
        content.addView(descTv);

        // Open Movie Importer Button (High-visibility action)
        Button btnOpenImporter = createPixelButton("OPEN MOVIE IMPORTER", Color.WHITE, Color.BLACK);
        btnOpenImporter.setOnClickListener(v -> startActivity(new Intent(this, com.fishbowl.app.importer.MovieImportActivity.class)));
        LinearLayout.LayoutParams pBtn = new LinearLayout.LayoutParams(-1, dp(42));
        pBtn.bottomMargin = dp(12);
        content.addView(btnOpenImporter, pBtn);

        // 1. Detect New Downloads Toggle (Mode C)
        com.fishbowl.app.importer.DownloadDetectionManager dm = com.fishbowl.app.importer.DownloadDetectionManager.getInstance(this);
        LinearLayout autoDetectRow = new LinearLayout(this);
        autoDetectRow.setOrientation(LinearLayout.HORIZONTAL);
        autoDetectRow.setGravity(Gravity.CENTER_VERTICAL);
        autoDetectRow.setPadding(0, dp(4), 0, dp(4));

        LinearLayout adTextCol = new LinearLayout(this);
        adTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView adTitle = new TextView(this);
        adTitle.setText("Detect New Downloads");
        adTitle.setTextSize(13.5f);
        adTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        adTitle.setTextColor(Color.parseColor("#F4F4F5"));
        adTextCol.addView(adTitle);

        TextView adSub = new TextView(this);
        adSub.setText("Alerts when browser downloads complete. Never auto-moves files.");
        adSub.setTextSize(11f);
        adSub.setTextColor(Color.parseColor("#71717A"));
        adSub.setPadding(0, dp(2), 0, 0);
        adTextCol.addView(adSub);

        autoDetectRow.addView(adTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Switch detectSwitch = new Switch(this);
        detectSwitch.setChecked(dm.isDetectionEnabled());
        detectSwitch.setOnCheckedChangeListener((b, isChecked) -> {
            dm.setDetectionEnabled(isChecked);
            Toast.makeText(this, isChecked ? "Download detection enabled" : "Download detection disabled", Toast.LENGTH_SHORT).show();
        });
        autoDetectRow.addView(detectSwitch);
        content.addView(autoDetectRow);

        content.addView(createSettingsDivider());

        // Keep Screen Awake While Importing Toggle
        LinearLayout keepScreenRow = new LinearLayout(this);
        keepScreenRow.setOrientation(LinearLayout.HORIZONTAL);
        keepScreenRow.setGravity(Gravity.CENTER_VERTICAL);
        keepScreenRow.setPadding(0, dp(4), 0, dp(4));

        LinearLayout ksTextCol = new LinearLayout(this);
        ksTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView ksTitle = new TextView(this);
        ksTitle.setText("Keep Screen Awake While Importing");
        ksTitle.setTextSize(13.5f);
        ksTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ksTitle.setTextColor(Color.parseColor("#F4F4F5"));
        ksTextCol.addView(ksTitle);

        TextView ksSub = new TextView(this);
        ksSub.setText("Prevents screen timeout and OS sleep while moving or copying media.");
        ksSub.setTextSize(11f);
        ksSub.setTextColor(Color.parseColor("#71717A"));
        ksSub.setPadding(0, dp(2), 0, 0);
        ksTextCol.addView(ksSub);

        keepScreenRow.addView(ksTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Switch keepScreenSwitch = new Switch(this);
        keepScreenSwitch.setChecked(dm.isKeepScreenOnEnabled());
        keepScreenSwitch.setOnCheckedChangeListener((b, isChecked) -> {
            dm.setKeepScreenOnEnabled(isChecked);
            Toast.makeText(this, isChecked ? "Screen will stay awake during imports" : "Screen wake lock disabled", Toast.LENGTH_SHORT).show();
        });
        keepScreenRow.addView(keepScreenSwitch);
        content.addView(keepScreenRow);

        content.addView(createSettingsDivider());

        // 2. Configure TMDB API Key Row
        LinearLayout tmdbRow = new LinearLayout(this);
        tmdbRow.setOrientation(LinearLayout.HORIZONTAL);
        tmdbRow.setGravity(Gravity.CENTER_VERTICAL);
        tmdbRow.setPadding(0, dp(4), 0, dp(4));

        LinearLayout tmdbTextCol = new LinearLayout(this);
        tmdbTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView tmdbTitle = new TextView(this);
        tmdbTitle.setText("Metadata Provider (TMDB)");
        tmdbTitle.setTextSize(13.5f);
        tmdbTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tmdbTitle.setTextColor(Color.parseColor("#F4F4F5"));
        tmdbTextCol.addView(tmdbTitle);

        TextView tmdbSub = new TextView(this);
        tmdbSub.setText("Optional TMDB API key for automatic posters and overviews.");
        tmdbSub.setTextSize(11f);
        tmdbSub.setTextColor(Color.parseColor("#71717A"));
        tmdbSub.setPadding(0, dp(2), 0, 0);
        tmdbTextCol.addView(tmdbSub);

        tmdbRow.addView(tmdbTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Button btnTmdbKey = createPixelButton("KEY", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnTmdbKey.setTextSize(10f);
        btnTmdbKey.setOnClickListener(v -> showTmdbKeyConfigDialog());
        tmdbRow.addView(btnTmdbKey, new LinearLayout.LayoutParams(-2, dp(34)));
        content.addView(tmdbRow);

        content.addView(createSettingsDivider());

        // 3. Default Naming Convention Card
        TextView namingFormatTv = new TextView(this);
        namingFormatTv.setText("Default Naming: Movie Title (Year)/Movie Title (Year).ext\nConflict Policy: Keep Both (safe versioning) • Retain Original: Enabled");
        namingFormatTv.setTextSize(11f);
        namingFormatTv.setTextColor(Color.parseColor("#71717A"));
        namingFormatTv.setPadding(0, dp(4), 0, dp(4));
        content.addView(namingFormatTv);

        return buildCollapsibleCard(
                "Movie Importer",
                "Downloads organizer, metadata matcher & detection",
                content,
                false
        );
    }

    private void showTmdbKeyConfigDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView desc = new TextView(this);
        desc.setText("Enter your personal TMDB API key to fetch movie posters and overviews during import.\n\nLeave blank to use filename heuristics.");
        desc.setTextSize(11.5f);
        desc.setTextColor(Color.parseColor("#A1A1AA"));
        desc.setPadding(0, 0, 0, dp(12));
        content.addView(desc);

        final EditText input = new EditText(this);
        String currentKey = com.fishbowl.app.importer.TmdbMetadataProvider.getApiKey(this);
        if (currentKey != null) input.setText(currentKey);
        input.setSingleLine(true);
        input.setHint("Enter TMDB v3 API Key (optional)");
        input.setHintTextColor(Color.parseColor("#71717A"));
        input.setTextColor(Color.WHITE);
        input.setBackground(createBorderedRoundedDrawable(
                Color.parseColor("#18181B"), Color.parseColor("#3F3F46"), dp(1), dp(8)));
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setTextSize(13f);
        input.setTypeface(Typeface.MONOSPACE);
        content.addView(input);

        showOledDialog(
                "TMDB API Configuration",
                "Movie Importer Metadata",
                content,
                "SAVE",
                getAccentColor(),
                () -> {
                    String key = input.getText().toString().trim();
                    com.fishbowl.app.importer.TmdbMetadataProvider.setApiKey(this, key);
                    Toast.makeText(this, key.isEmpty() ? "TMDB API key cleared" : "TMDB API key saved", Toast.LENGTH_SHORT).show();
                },
                "CANCEL",
                null
        );
    }

    // -- Section 8: About Fishbowl (Drawer - Specs, Architecture & Licenses) ----

    private View buildAboutSection() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView descTv = new TextView(this);
        descTv.setText("Pocketfin is an all-in-one local media streaming server for Android, bundling Jellyfin Server, .NET runtime, and native hardware transcoding with zero trackers.");
        descTv.setTextSize(12f);
        descTv.setTextColor(Color.parseColor("#A1A1AA"));
        descTv.setLineSpacing(dp(3), 1.15f);
        descTv.setPadding(0, dp(2), 0, dp(10));
        content.addView(descTv);

        content.addView(buildRuntimeStatusItem());

        // Subheading: System Architecture & Specifications
        TextView archHeading = new TextView(this);
        archHeading.setText("SYSTEM ARCHITECTURE & SPECS");
        archHeading.setTextSize(10.5f);
        archHeading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        archHeading.setTextColor(getAccentColor());
        archHeading.setLetterSpacing(0.06f);
        archHeading.setPadding(0, dp(6), 0, dp(6));
        content.addView(archHeading);

        content.addView(buildSpecRow("Jellyfin Server Core", "v12.3.0 (.NET 10 ARM64)"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Microsoft .NET Runtime", "v10.0.12 Linux Bionic"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Hardware Transcoder", "FFmpeg 7.1.4-Jellyfin ARM64"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("CPU Architecture", "ARM64 (aarch64)"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Database Engine", "SQLite3 (Embedded Local)"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Security & TLS Stack", "OpenSSL 3.x System Native"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Process Isolation", "Android Sandboxed UID (100% Local)"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Package Scope", getPackageName()));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Privacy & Telemetry", "100% Local • Zero Trackers"));
        content.addView(createSettingsDivider());

        // Subheading: Media Stack & Service Versions
        TextView stackHeading = new TextView(this);
        stackHeading.setText("SERVER VERSION");
        stackHeading.setTextSize(10.5f);
        stackHeading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        stackHeading.setTextColor(getAccentColor());
        stackHeading.setLetterSpacing(0.06f);
        stackHeading.setPadding(0, dp(8), 0, dp(6));
        content.addView(stackHeading);

        for (UpdateManager.ServiceVersionInfo svc : UpdateManager.getInstance(this).getUniversalServiceVersionMatrix()) {
            content.addView(buildSpecRow(svc.displayName, "v" + svc.installedVersion));
            content.addView(createSettingsDivider());
        }

        // Subheading: Open Source Licensing
        TextView licHeading = new TextView(this);
        licHeading.setText("OPEN SOURCE LICENSING");
        licHeading.setTextSize(10.5f);
        licHeading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        licHeading.setTextColor(Color.parseColor("#8B5CF6"));
        licHeading.setLetterSpacing(0.06f);
        licHeading.setPadding(0, dp(8), 0, dp(6));
        content.addView(licHeading);

        content.addView(buildSpecRow("Fishbowl", "GNU GPL v3.0"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Jellyfin Server Core", "GNU GPL v2.0"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("FFmpeg Transcoder", "LGPL v2.1+ / GPL v2.0+"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Microsoft .NET Runtime", "MIT License"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Termux Android Environment", "Apache License 2.0"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("Jellyseerr Media Requests", "MIT License"));
        content.addView(createSettingsDivider());
        content.addView(buildSpecRow("FlareSolverr Cloudflare Proxy", "MIT License"));
        content.addView(createSettingsDivider());

        // Licensing Details Dialog Action
        LinearLayout licActionRow = new LinearLayout(this);
        licActionRow.setOrientation(LinearLayout.HORIZONTAL);
        licActionRow.setGravity(Gravity.CENTER_VERTICAL);
        licActionRow.setPadding(0, dp(4), 0, dp(4));

        LinearLayout licTextCol = new LinearLayout(this);
        licTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView licTitle = new TextView(this);
        licTitle.setText("License Text & Notices");
        licTitle.setTextSize(13f);
        licTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        licTitle.setTextColor(Color.parseColor("#F4F4F5"));
        licTextCol.addView(licTitle);

        TextView licSub = new TextView(this);
        licSub.setText("View third-party notices and legal disclaimers");
        licSub.setTextSize(10.5f);
        licSub.setTextColor(Color.parseColor("#71717A"));
        licSub.setPadding(0, dp(1), 0, 0);
        licTextCol.addView(licSub);
        licActionRow.addView(licTextCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        Button btnViewLicenses = createPixelButton("VIEW NOTICES", getSurfaceElevatedColor(), Color.parseColor("#8B5CF6"));
        btnViewLicenses.setTextSize(10f);
        btnViewLicenses.setOnClickListener(v -> showLicensesDialog());
        licActionRow.addView(btnViewLicenses, new LinearLayout.LayoutParams(dp(110), dp(32)));
        content.addView(licActionRow);

        return buildCollapsibleCard(
                "About Pocketfin",
                "v" + com.termux.BuildConfig.VERSION_NAME + " • Architecture, Specs & Licenses",
                content,
                false
        );
    }

    private void showLicensesDialog() {
        TextView tv = new TextView(this);
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextColor(Color.parseColor("#D4D4D8"));
        tv.setLineSpacing(dp(2), 1.15f);
        String licText = "POCKETFIN OPEN SOURCE LICENSES & NOTICES\n\n"
                + "1. Fishbowl (GPL-3.0)\n"
                + "Copyright (c) 2026 Fishbowl Contributors\n"
                + "Licensed under the GNU General Public License v3.0.\n\n"
                + "2. Jellyfin Server (GPL-2.0)\n"
                + "Copyright (c) Jellyfin Contributors\n"
                + "Licensed under the GNU General Public License v2.0.\n\n"
                + "3. FFmpeg (LGPL-2.1+ / GPL-2.0+)\n"
                + "Copyright (c) FFmpeg Developers\n\n"
                + "4. Microsoft .NET Runtime (MIT)\n"
                + "Copyright (c) .NET Foundation and Contributors\n\n"
                + "5. Termux Android Environment (Apache-2.0)\n"
                + "Copyright (c) Termux Open Source Project\n\n"
                + "6. Legal & Anti-Piracy Policy\n"
                + "Pocketfin is a personal homelab management utility and does not host, index, or distribute copyrighted media. End users are solely responsible for ensuring compliance with all applicable copyright and intellectual property laws.\n\n"
                + "7. AI-Assisted Development Disclosure\n"
                + "Pocketfin is developed and maintained with the assistance of artificial intelligence systems (Google DeepMind Antigravity and Gemini CLI) and empirically verified on physical hardware.\n";
        tv.setText(licText);

        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setPadding(0, dp(4), 0, 0);
        sc.addView(tv);

        showOledDialog("Open Source Licenses", "Third-party software components and legal notices", sc, "CLOSE", getAccentColor(), null, null, null);
    }

    private void showDialogWithView(String title, View content) {
        if (content.getParent() instanceof ViewGroup) {
            ((ViewGroup) content.getParent()).removeView(content);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(0, dp(4), 0, 0);
        scroll.addView(content);

        showOledDialog(title, null, scroll, "CLOSE", getAccentColor(), null, null, null);
    }

    private void showTranscodingBenchmarksDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView tvDiag = new TextView(this);
        tvDiag.setTextSize(12);
        tvDiag.setTextColor(Color.parseColor("#81C784"));
        tvDiag.setPadding(0, dp(4), 0, dp(10));
        tvDiag.setText("Tap any benchmark to test hardware and software transcoding capabilities.");

        Button btnTestTranscode = createPixelButton("BENCHMARK SOFTWARE NEON", getAccentColor(), Color.WHITE);
        btnTestTranscode.setOnClickListener(v -> {
            btnTestTranscode.setEnabled(false);
            btnTestTranscode.setText("BENCHMARKING...");
            new Thread(() -> {
                TranscodingDiagnostics.TranscodeTestResult tr = TranscodingDiagnostics.runTestTranscode(this, false);
                runOnUiThread(() -> {
                    btnTestTranscode.setEnabled(true);
                    btnTestTranscode.setText("BENCHMARK SOFTWARE NEON");
                    String res = "Software Benchmark: " + (tr.success ? "SUCCESS" : "FAILED") +
                            " | " + tr.speed + " (" + tr.fps + " fps) | " + tr.inputCodec + " -> " + tr.outputCodec +
                            " (" + tr.durationMs + " ms)" + (tr.success ? "" : "\n" + tr.error);
                    tvDiag.setText(res);
                    tvDiag.setTextColor(tr.success ? Color.parseColor("#81C784") : Color.parseColor("#E57373"));
                });
            }).start();
        });
        content.addView(btnTestTranscode);

        View s1 = new View(this);
        content.addView(s1, new LinearLayout.LayoutParams(-1, dp(8)));

        Button btnProbeHw = createPixelButton("PROBE HARDWARE MEDIACODEC", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnProbeHw.setOnClickListener(v -> {
            btnProbeHw.setEnabled(false);
            btnProbeHw.setText("PROBING...");
            new Thread(() -> {
                TranscodingDiagnostics.TranscodeTestResult tr = TranscodingDiagnostics.runTestTranscode(this, true);
                runOnUiThread(() -> {
                    btnProbeHw.setEnabled(true);
                    btnProbeHw.setText("PROBE HARDWARE MEDIACODEC");
                    String res = "Hardware Probe: " + (tr.success ? "SUCCESS" : "FAILED") +
                            "\n" + (tr.details != null && !tr.details.isEmpty() ? tr.details : tr.error);
                    tvDiag.setText(res);
                    tvDiag.setTextColor(tr.success ? Color.parseColor("#81C784") : Color.parseColor("#FFB74D"));
                });
            }).start();
        });
        content.addView(btnProbeHw);

        View s2 = new View(this);
        content.addView(s2, new LinearLayout.LayoutParams(-1, dp(8)));

        Button btnBenchAudio = createPixelButton("BENCHMARK AUDIO (AC3 -> AAC)", getSurfaceElevatedColor(), getAccentColor());
        btnBenchAudio.setOnClickListener(v -> {
            btnBenchAudio.setEnabled(false);
            btnBenchAudio.setText("BENCHMARKING...");
            new Thread(() -> {
                TranscodingDiagnostics.TranscodeTestResult tr = TranscodingDiagnostics.runAudioBenchmark(this);
                runOnUiThread(() -> {
                    btnBenchAudio.setEnabled(true);
                    btnBenchAudio.setText("BENCHMARK AUDIO (AC3 -> AAC)");
                    String res = "Audio Benchmark: " + (tr.success ? "SUCCESS" : "FAILED") +
                            " | " + tr.speed + " | AC3 5.1 -> AAC 2.0 (" + tr.durationMs + " ms)"
                            + (tr.success ? "" : "\n" + tr.error);
                    tvDiag.setText(res);
                    tvDiag.setTextColor(tr.success ? Color.parseColor("#81C784") : Color.parseColor("#E57373"));
                });
            }).start();
        });
        content.addView(btnBenchAudio);

        View s3 = new View(this);
        content.addView(s3, new LinearLayout.LayoutParams(-1, dp(8)));

        Button btnCheckSubtitles = createPixelButton("CHECK SUBTITLES ENGINE", getSurfaceElevatedColor(), getSuccessColor());
        btnCheckSubtitles.setOnClickListener(v -> {
            btnCheckSubtitles.setEnabled(false);
            btnCheckSubtitles.setText("CHECKING...");
            new Thread(() -> {
                TranscodingDiagnostics.TranscodeTestResult tr = TranscodingDiagnostics.runSubtitleCheck(this);
                runOnUiThread(() -> {
                    btnCheckSubtitles.setEnabled(true);
                    btnCheckSubtitles.setText("CHECK SUBTITLES ENGINE");
                    tvDiag.setText(tr.details);
                    tvDiag.setTextColor(tr.success ? Color.parseColor("#81C784") : Color.parseColor("#FFB74D"));
                });
            }).start();
        });
        content.addView(btnCheckSubtitles);

        View s4 = new View(this);
        content.addView(s4, new LinearLayout.LayoutParams(-1, dp(8)));

        Button btnAuditCodecs = createPixelButton("AUDIT ALL CODECS & SUBTITLES", getSurfaceElevatedColor(), getAccentColor());
        btnAuditCodecs.setOnClickListener(v -> showCodecAuditDialog());
        content.addView(btnAuditCodecs);

        View s5 = new View(this);
        content.addView(s5, new LinearLayout.LayoutParams(-1, dp(12)));

        content.addView(tvDiag);

        showDialogWithView("Transcoding & Codec Diagnostics", content);
    }

    private View buildArchitectureDetailsView() {
        LinearLayout aboutContent = new LinearLayout(this);
        aboutContent.setOrientation(LinearLayout.VERTICAL);

        View runtimeStatusItem = buildRuntimeStatusItem();
        aboutContent.addView(runtimeStatusItem);

        LinearLayout specSummary = new LinearLayout(this);
        specSummary.setOrientation(LinearLayout.VERTICAL);
        specSummary.setPadding(0, dp(6), 0, dp(8));
        specSummary.addView(buildSpecRow("Jellyfin Server Core", "v12.3.0 (.NET 10 ARM64)"));
        specSummary.addView(buildSpecRow("Microsoft .NET Runtime", "v10.0.12 Linux Bionic"));
        specSummary.addView(buildSpecRow("FFmpeg Transcoder", "v7.1.4-Jellyfin ARM64"));
        specSummary.addView(buildSpecRow("Database Driver", "SQLite3 (Local)"));
        specSummary.addView(buildSpecRow("Security & TLS Stack", "OpenSSL 3.x System Native"));
        specSummary.addView(buildSpecRow("Process Isolation", "Android Sandboxed UID"));
        specSummary.addView(buildSpecRow("Privacy & Telemetry", "0 Trackers | 100% Local"));
        aboutContent.addView(specSummary);

        aboutContent.addView(buildTransparencyItem("Jellyfin Media Server Core", "Official Jellyfin Server ARM64 binaries (jellyfin.dll). Self-contained web media server engine. Powered by Jellyfin."));
        aboutContent.addView(buildTransparencyItem("Microsoft .NET Runtime Engine", "Bundled in lib/dotnet/. Modern high-performance cross-platform managed runtime hosting Jellyfin server."));
        aboutContent.addView(buildTransparencyItem("FFmpeg Hardware Transcoder", "Bundled in opt/jellyfin/bin/ffmpeg. Used for media remuxing, subtitle burn-in, video thumbnails, and audio transcoding."));
        aboutContent.addView(buildTransparencyItem("Foreground Service & Reliability", "mediaPlayback (ID 1001) Android declared foreground service protecting playback streaming and server reliability."));
        aboutContent.addView(buildTransparencyItem("Safe Cache Management System", "Strict allowlist cache purging for transcodes, audiodb, and fanart without touching databases, users, or configs."));
        aboutContent.addView(buildTransparencyItem("OpenSSL Security & TLS Stack", "OpenSSL 3.x cryptographic SSL/TLS engine managing local HTTPS encryption and secure outbound metadata sockets."));
        aboutContent.addView(buildTransparencyItem("Fontconfig & FreeType Engines", "libfontconfig.so / libfreetype.so native C libraries used by FFmpeg for video subtitle burn-in and text rendering."));
        aboutContent.addView(buildTransparencyItem("SQLite3 Database Driver", "libe_sqlite3.so embedded lightweight relational database engine storing user library indexes and watch progress locally."));
        aboutContent.addView(buildTransparencyItem("Application Package & Scope", getPackageName() + " (Pocketfin v" + com.termux.BuildConfig.VERSION_NAME + ") isolated Android package namespace."));
        aboutContent.addView(buildTransparencyItem("Privacy & Telemetry Verification", "No background metrics are collected or transmitted to external servers. All media data stays strictly on your device."));
        return aboutContent;
    }

    private LinearLayout buildCollapsibleCard(String titleText, String subtitleText, View contentContainer, boolean initiallyExpanded) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(Color.parseColor("#0C0D10"), dp(12)));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(14);
        card.setLayoutParams(params);

        // Header layout (clickable)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClickable(true);
        header.setFocusable(true);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(getPrimaryTextColor());
        titleCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText(subtitleText);
        sub.setTextSize(10.5f);
        sub.setTextColor(getSecondaryTextColor());
        sub.setPadding(0, dp(2), 0, 0);
        titleCol.addView(sub);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

        FrameLayout arrowSlot = new FrameLayout(this);
        arrowSlot.setBackground(createRoundedDrawable(Color.parseColor("#15161A"), dp(6)));
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_chevron_down);
        arrow.setColorFilter(getSecondaryTextColor());
        arrow.setRotation(initiallyExpanded ? 180f : 0f);
        FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(dp(18), dp(18));
        ivLp.gravity = Gravity.CENTER;
        arrowSlot.addView(arrow, ivLp);
        header.addView(arrowSlot, new LinearLayout.LayoutParams(dp(28), dp(28)));

        card.addView(header);

        // Subtle divider separating header and content
        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(12, 255, 255, 255));
        LinearLayout.LayoutParams pDiv = new LinearLayout.LayoutParams(-1, dp(1));
        pDiv.topMargin = dp(12);
        pDiv.bottomMargin = dp(12);
        divider.setLayoutParams(pDiv);
        divider.setVisibility(initiallyExpanded ? View.VISIBLE : View.GONE);
        card.addView(divider);

        // Content
        contentContainer.setVisibility(initiallyExpanded ? View.VISIBLE : View.GONE);
        card.addView(contentContainer);

        header.setOnClickListener(v -> {
            boolean isExpanded = (contentContainer.getVisibility() == View.VISIBLE);
            if (isExpanded) {
                contentContainer.setVisibility(View.GONE);
                divider.setVisibility(View.GONE);
                arrow.animate().rotation(0f).setDuration(220).start();
            } else {
                contentContainer.setVisibility(View.VISIBLE);
                divider.setVisibility(View.VISIBLE);
                arrow.animate().rotation(180f).setDuration(220).start();
                if ("Permissions & Background Survival".equals(titleText)) {
                    refreshPermissionsUI();
                } else if ("Security & Identity".equals(titleText)) {
                    refreshSecurityUsersUI();
                } else if ("Backup & Restore".equals(titleText)) {
                    updateBackupStatusUI();
                }
            }
        });

        return card;
    }

    private View buildSpecRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(13);
        tvLabel.setTextColor(getSecondaryTextColor());
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTextSize(13);
        tvVal.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvVal.setTextColor(getPrimaryTextColor());
        row.addView(tvVal);

        return row;
    }

    private View buildTransparencyItem(String title, String detail) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(12), dp(10), dp(12), dp(10));
        item.setBackground(createBorderedRoundedDrawable(getSurfaceElevatedColor(), getBorderColor(), dp(1), dp(8)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(5);
        params.bottomMargin = dp(5);
        item.setLayoutParams(params);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(13);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleTv.setTextColor(getPrimaryTextColor());
        item.addView(titleTv);

        TextView detailTv = new TextView(this);
        detailTv.setText(detail);
        detailTv.setTextSize(12);
        detailTv.setTextColor(getSecondaryTextColor());
        detailTv.setPadding(0, dp(4), 0, 0);
        item.addView(detailTv);

        return item;
    }

    // -- System Permissions Card & Detection -----------------------------------

    private View buildPermissionsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);

        TextView subtitle = new TextView(this);
        subtitle.setText("Verify critical Android permissions for uninterrupted streaming and multitasking survival.");
        subtitle.setTextSize(12);
        subtitle.setTextColor(getSecondaryTextColor());
        subtitle.setPadding(0, 0, 0, dp(10));
        card.addView(subtitle);

        // One-Click Grant All Permissions Button
        btnGrantAllPermissions = createPixelButton("GRANT ALL PERMISSIONS", getAccentColor(), Color.WHITE);
        btnGrantAllPermissions.setTextSize(10.5f);
        btnGrantAllPermissions.setOnClickListener(v -> com.fishbowl.app.permissions.AppPermissionManager.grantNextUngrantedPermission(this));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(-1, dp(36));
        btnLp.bottomMargin = dp(12);
        card.addView(btnGrantAllPermissions, btnLp);

        // 1. Storage Permission Row
        LinearLayout rowStorage = buildPermissionItem(
                "All Files & Media Storage",
                "Grants Jellyfin read access to movies, music, and shows on internal and external drives.",
                v -> {
                    if (com.fishbowl.app.permissions.AppPermissionManager.isStorageGranted(this)) {
                        Toast.makeText(this, "Storage access is already granted.", Toast.LENGTH_SHORT).show();
                    } else {
                        com.fishbowl.app.permissions.AppPermissionManager.requestStorage(this);
                    }
                }
        );
        permStorageBadge = rowStorage.findViewWithTag("badge");
        permStorageAction = rowStorage.findViewWithTag("action_text");
        card.addView(rowStorage);

        // Media SAF & Storage Drives Config inside Storage section (card child, NOT inside horizontal row)
        Button btnSaf = createOutlinePixelButton("CONFIGURE MEDIA DRIVES & STORAGE", getAccentColor(), getAccentColor());
        btnSaf.setTextSize(9.5f);
        btnSaf.setOnClickListener(v -> startActivity(new Intent(this, JellyfinStorageActivity.class)));
        LinearLayout.LayoutParams safLp = new LinearLayout.LayoutParams(-1, dp(32));
        safLp.topMargin = dp(6);
        safLp.bottomMargin = dp(4);
        card.addView(btnSaf, safLp);

        // Subtle Hairline Divider
        View d1 = new View(this);
        d1.setBackgroundColor(getBorderColor());
        LinearLayout.LayoutParams pD1 = new LinearLayout.LayoutParams(-1, dp(1));
        pD1.topMargin = dp(8);
        pD1.bottomMargin = dp(8);
        card.addView(d1, pD1);

        // 2. Battery Optimization Row
        LinearLayout rowBattery = buildPermissionItem(
                "Battery Optimization Exemption",
                "Prevents Android OS from pausing or terminating background playback services.",
                v -> {
                    if (com.fishbowl.app.permissions.AppPermissionManager.isBatteryOptimizationExempted(this)) {
                        Toast.makeText(this, "Battery optimization exemption is already active.", Toast.LENGTH_SHORT).show();
                    } else {
                        requestIgnoreBatteryOptimizationsIfNeeded();
                    }
                }
        );
        permBatteryBadge = rowBattery.findViewWithTag("badge");
        permBatteryAction = rowBattery.findViewWithTag("action_text");
        card.addView(rowBattery);

        // Subtle Hairline Divider
        View d2 = new View(this);
        d2.setBackgroundColor(getBorderColor());
        LinearLayout.LayoutParams pD2 = new LinearLayout.LayoutParams(-1, dp(1));
        pD2.topMargin = dp(8);
        pD2.bottomMargin = dp(8);
        card.addView(d2, pD2);

        // 3. Notifications Row
        LinearLayout rowNotif = buildPermissionItem(
                "Foreground Service Notifications",
                "Maintains persistent media server notification to protect background execution.",
                v -> {
                    if (com.fishbowl.app.permissions.AppPermissionManager.isNotificationGranted(this)) {
                        Toast.makeText(this, "Notification permission is already granted.", Toast.LENGTH_SHORT).show();
                    } else {
                        com.fishbowl.app.permissions.AppPermissionManager.requestNotification(this);
                    }
                }
        );
        permNotifBadge = rowNotif.findViewWithTag("badge");
        permNotifAction = rowNotif.findViewWithTag("action_text");
        card.addView(rowNotif);

        // Subtle Hairline Divider
        View d3 = new View(this);
        d3.setBackgroundColor(getBorderColor());
        LinearLayout.LayoutParams pD3 = new LinearLayout.LayoutParams(-1, dp(1));
        pD3.topMargin = dp(8);
        pD3.bottomMargin = dp(8);
        card.addView(d3, pD3);

        // 4. Universal Background Survival Row
        String oemTitle = "Background Survival & Auto-Start";
        String oemDesc = "Configure system battery management, autostart, and background execution to ensure 24/7 media streaming.";

        LinearLayout rowOem = buildPermissionItem(
                oemTitle,
                oemDesc,
                v -> openOemBatteryOptimization()
        );
        TextView badgeOem = rowOem.findViewWithTag("badge");
        if (badgeOem != null) {
            badgeOem.setText("CONFIGURE");
            badgeOem.setTextColor(Color.parseColor("#FFB74D"));
            badgeOem.setBackground(createRoundedDrawable(Color.parseColor("#3A2E1A"), dp(8)));
        }
        TextView actionOem = rowOem.findViewWithTag("action_text");
        if (actionOem != null) {
            actionOem.setText("Tap to open system power & autostart manager");
            actionOem.setTextColor(Color.parseColor("#FFB74D"));
        }
        card.addView(rowOem);

        refreshPermissionsUI();
        return card;
    }

    private View buildKillTrackerCard() {
        return new View(this);
    }

    private void refreshKillTrackerUI() {
        // LMK Kill Tracker removed per user request
    }

    private void openOemBatteryOptimization() {
        Intent[] oemIntents = new Intent[] {
            // Vivo / iQOO / OriginOS: High background power consumption & Auto-start
            new Intent().setComponent(new android.content.ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity")).putExtra("packagename", getPackageName()),
            // Xiaomi MIUI / HyperOS: Autostart & Power Management
            new Intent().setComponent(new android.content.ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")),
            // Samsung Device Care & Battery
            new Intent().setComponent(new android.content.ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity")),
            // Oppo / Realme / OnePlus ColorOS / OxygenOS
            new Intent().setComponent(new android.content.ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")),
            // Huawei / Honor EMUI / MagicOS
            new Intent().setComponent(new android.content.ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            new Intent().setComponent(new android.content.ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")),
            // Transsion / Infinix / Tecno
            new Intent().setComponent(new android.content.ComponentName("com.transsion.phonemaster", "com.transsion.phonemaster.AutoStartActivity")),
            // Android 6+ standard ignore battery optimization
            new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:" + getPackageName())),
            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:" + getPackageName()))
        };

        for (Intent intent : oemIntents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private LinearLayout buildPermissionItem(String name, String desc, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(name);
        tvName.setTextSize(13);
        tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvName.setTextColor(getPrimaryTextColor());
        col.addView(tvName);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextSize(11);
        tvDesc.setTextColor(getSecondaryTextColor());
        tvDesc.setPadding(0, dp(2), 0, dp(2));
        col.addView(tvDesc);

        TextView tvAction = new TextView(this);
        tvAction.setTextSize(11);
        tvAction.setTag("action_text");
        col.addView(tvAction);

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        colLp.rightMargin = dp(12);
        row.addView(col, colLp);

        TextView badge = new TextView(this);
        badge.setTextSize(11);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setTag("badge");
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        row.addView(badge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);
        return row;
    }

    private void refreshPermissionsUI() {
        // 1. Storage
        boolean storageGranted = com.fishbowl.app.permissions.AppPermissionManager.isStorageGranted(this);
        if (permStorageBadge != null) {
            if (storageGranted) {
                permStorageBadge.setText("GRANTED");
                permStorageBadge.setTextColor(getSuccessColor());
                permStorageBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getSuccessColor(), 45), colorWithAlpha(getSuccessColor(), 120), dp(1), dp(8)));
                if (permStorageAction != null) {
                    permStorageAction.setText("Storage access granted");
                    permStorageAction.setTextColor(getSuccessColor());
                }
            } else {
                permStorageBadge.setText("REQUIRED");
                permStorageBadge.setTextColor(getDangerColor());
                permStorageBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getDangerColor(), 45), colorWithAlpha(getDangerColor(), 120), dp(1), dp(8)));
                if (permStorageAction != null) {
                    permStorageAction.setText("Tap to grant storage access");
                    permStorageAction.setTextColor(getDangerColor());
                }
            }
        }
        if (setupPermStorageBadge != null) {
            setupPermStorageBadge.setText(storageGranted ? "GRANTED" : "REQUIRED");
            setupPermStorageBadge.setTextColor(storageGranted ? getSuccessColor() : getDangerColor());
            setupPermStorageBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(storageGranted ? getSuccessColor() : getDangerColor(), 45), colorWithAlpha(storageGranted ? getSuccessColor() : getDangerColor(), 120), dp(1), dp(6)));
        }

        // 2. Battery Optimization
        boolean batteryUnrestricted = com.fishbowl.app.permissions.AppPermissionManager.isBatteryOptimizationExempted(this);
        if (permBatteryBadge != null) {
            if (batteryUnrestricted) {
                permBatteryBadge.setText("EXEMPT");
                permBatteryBadge.setTextColor(getSuccessColor());
                permBatteryBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getSuccessColor(), 45), colorWithAlpha(getSuccessColor(), 120), dp(1), dp(8)));
                if (permBatteryAction != null) {
                    permBatteryAction.setText("Unrestricted background execution");
                    permBatteryAction.setTextColor(getSuccessColor());
                }
            } else {
                permBatteryBadge.setText("REQUIRED");
                permBatteryBadge.setTextColor(getWarningColor());
                permBatteryBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getWarningColor(), 45), colorWithAlpha(getWarningColor(), 120), dp(1), dp(8)));
                if (permBatteryAction != null) {
                    permBatteryAction.setText("Tap to disable battery restrictions");
                    permBatteryAction.setTextColor(getWarningColor());
                }
            }
        }
        if (setupPermBatteryBadge != null) {
            setupPermBatteryBadge.setText(batteryUnrestricted ? "EXEMPT" : "REQUIRED");
            setupPermBatteryBadge.setTextColor(batteryUnrestricted ? getSuccessColor() : getWarningColor());
            setupPermBatteryBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(batteryUnrestricted ? getSuccessColor() : getWarningColor(), 45), colorWithAlpha(batteryUnrestricted ? getSuccessColor() : getWarningColor(), 120), dp(1), dp(6)));
        }

        // 3. Notifications
        boolean notifEnabled = com.fishbowl.app.permissions.AppPermissionManager.isNotificationGranted(this);
        if (permNotifBadge != null) {
            if (notifEnabled) {
                permNotifBadge.setText("GRANTED");
                permNotifBadge.setTextColor(getSuccessColor());
                permNotifBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getSuccessColor(), 45), colorWithAlpha(getSuccessColor(), 120), dp(1), dp(8)));
                if (permNotifAction != null) {
                    permNotifAction.setText("Foreground notifications active");
                    permNotifAction.setTextColor(getSuccessColor());
                }
            } else {
                permNotifBadge.setText("REQUIRED");
                permNotifBadge.setTextColor(getDangerColor());
                permNotifBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(getDangerColor(), 45), colorWithAlpha(getDangerColor(), 120), dp(1), dp(8)));
                if (permNotifAction != null) {
                    permNotifAction.setText("Tap to enable notifications");
                    permNotifAction.setTextColor(getDangerColor());
                }
            }
        }
        if (setupPermNotifBadge != null) {
            setupPermNotifBadge.setText(notifEnabled ? "GRANTED" : "REQUIRED");
            setupPermNotifBadge.setTextColor(notifEnabled ? getSuccessColor() : getDangerColor());
            setupPermNotifBadge.setBackground(createBorderedRoundedDrawable(colorWithAlpha(notifEnabled ? getSuccessColor() : getDangerColor(), 45), colorWithAlpha(notifEnabled ? getSuccessColor() : getDangerColor(), 120), dp(1), dp(6)));
        }

        // 4. Update Grant All Buttons
        com.fishbowl.app.permissions.AppPermissionManager.PermissionStatus permStatus = com.fishbowl.app.permissions.AppPermissionManager.getStatus(this);
        boolean allEssentialGranted = permStatus.getAllEssentialGranted();

        String nextMissingLabel = !storageGranted ? "GRANT STORAGE ACCESS" : (!notifEnabled ? "GRANT FOREGROUND NOTIFICATIONS" : "DISABLE BATTERY RESTRICTIONS");

        if (btnGrantAllPermissions != null) {
            if (allEssentialGranted) {
                btnGrantAllPermissions.setVisibility(View.VISIBLE);
                btnGrantAllPermissions.setEnabled(false);
                btnGrantAllPermissions.setText("ALL PERMISSIONS GRANTED ✓");
                btnGrantAllPermissions.setBackground(createBorderedRoundedDrawable(Color.parseColor("#142A1E"), Color.parseColor("#10B981"), dp(1), dp(10)));
                btnGrantAllPermissions.setTextColor(Color.parseColor("#10B981"));
            } else {
                btnGrantAllPermissions.setVisibility(View.VISIBLE);
                btnGrantAllPermissions.setEnabled(true);
                btnGrantAllPermissions.setText(nextMissingLabel);
                btnGrantAllPermissions.setBackground(createBorderedRoundedDrawable(getAccentColor(), colorWithAlpha(Color.WHITE, 45), dp(1), dp(10)));
                btnGrantAllPermissions.setTextColor(Color.WHITE);
            }
        }

        if (setupBtnGrantAll != null) {
            if (allEssentialGranted) {
                setupBtnGrantAll.setVisibility(View.VISIBLE);
                setupBtnGrantAll.setEnabled(false);
                setupBtnGrantAll.setText("ALL PERMISSIONS GRANTED ✓");
                setupBtnGrantAll.setBackground(createBorderedRoundedDrawable(Color.parseColor("#142A1E"), Color.parseColor("#10B981"), dp(1), dp(10)));
                setupBtnGrantAll.setTextColor(Color.parseColor("#10B981"));
            } else {
                setupBtnGrantAll.setVisibility(View.VISIBLE);
                setupBtnGrantAll.setEnabled(true);
                setupBtnGrantAll.setText(nextMissingLabel);
                setupBtnGrantAll.setBackground(createBorderedRoundedDrawable(getAccentColor(), colorWithAlpha(Color.WHITE, 45), dp(1), dp(10)));
                setupBtnGrantAll.setTextColor(Color.WHITE);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        refreshPermissionsUI();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshPermissionsUI();
    }

    // -- Server Error Diagnoser Card -------------------------------------------

    private View buildErrorDiagnosticCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(createBorderedRoundedDrawable(Color.parseColor("#1B1214"), Color.parseColor("#3C1B1F"), dp(1), dp(14)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        card.setLayoutParams(params);

        // Header Row: Title, Category Badge, Dismiss
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("ERROR DIAGNOSIS");
        title.setTextSize(11);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#EF5350"));
        headerRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));

        errorCardCategoryText = new TextView(this);
        errorCardCategoryText.setText("DETECTED");
        errorCardCategoryText.setTextSize(10);
        errorCardCategoryText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        errorCardCategoryText.setTextColor(Color.parseColor("#EF5350"));
        errorCardCategoryText.setBackground(createRoundedDrawable(Color.parseColor("#3C1B1F"), dp(6)));
        errorCardCategoryText.setPadding(dp(8), dp(3), dp(8), dp(3));
        LinearLayout.LayoutParams catParams = new LinearLayout.LayoutParams(-2, -2);
        catParams.rightMargin = dp(8);
        headerRow.addView(errorCardCategoryText, catParams);

        Button btnDismiss = createPillCopyButton();
        btnDismiss.setText("DISMISS");
        btnDismiss.setOnClickListener(v -> {
            errorCardDismissed = true;
            if (errorDiagnosticCard != null) errorDiagnosticCard.setVisibility(View.GONE);
        });
        headerRow.addView(btnDismiss);

        card.addView(headerRow);

        // Section 1: What Happened
        TextView lblWhat = new TextView(this);
        lblWhat.setText("WHAT HAPPENED");
        lblWhat.setTextSize(10);
        lblWhat.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblWhat.setTextColor(getSecondaryTextColor());
        lblWhat.setPadding(0, dp(10), 0, dp(2));
        card.addView(lblWhat);

        errorCardWhatText = new TextView(this);
        errorCardWhatText.setText("Server process exited unexpectedly.");
        errorCardWhatText.setTextSize(13);
        errorCardWhatText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        errorCardWhatText.setTextColor(getPrimaryTextColor());
        card.addView(errorCardWhatText);

        // Section 2: Root Cause & Analysis
        TextView lblWhy = new TextView(this);
        lblWhy.setText("ROOT CAUSE & ANALYSIS");
        lblWhy.setTextSize(10);
        lblWhy.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblWhy.setTextColor(getSecondaryTextColor());
        lblWhy.setPadding(0, dp(8), 0, dp(2));
        card.addView(lblWhy);

        errorCardWhyText = new TextView(this);
        errorCardWhyText.setText("An unhandled exception occurred during runtime launch.");
        errorCardWhyText.setTextSize(12);
        errorCardWhyText.setTextColor(Color.parseColor("#FFCDD2"));
        card.addView(errorCardWhyText);

        // Section 3: Recommended Action
        TextView lblFix = new TextView(this);
        lblFix.setText("RECOMMENDED ACTION");
        lblFix.setTextSize(10);
        lblFix.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lblFix.setTextColor(getSecondaryTextColor());
        lblFix.setPadding(0, dp(8), 0, dp(2));
        card.addView(lblFix);

        errorCardFixText = new TextView(this);
        errorCardFixText.setText("1. Tap RESTART SERVER to relaunch the process.\n2. Review terminal logs for stack trace details.");
        errorCardFixText.setTextSize(12);
        errorCardFixText.setTextColor(Color.parseColor("#C8E6C9"));
        card.addView(errorCardFixText);

        // Section 4: Raw Diagnostics Box
        errorCardRawContainer = new LinearLayout(this);
        ((LinearLayout) errorCardRawContainer).setOrientation(LinearLayout.VERTICAL);
        errorCardRawContainer.setPadding(dp(10), dp(8), dp(10), dp(8));
        errorCardRawContainer.setBackground(createRoundedDrawable(Color.parseColor("#140D0F"), dp(8)));
        LinearLayout.LayoutParams rawParams = new LinearLayout.LayoutParams(-1, -2);
        rawParams.topMargin = dp(8);
        errorCardRawContainer.setLayoutParams(rawParams);

        errorCardRawText = new TextView(this);
        errorCardRawText.setTextSize(11);
        errorCardRawText.setTypeface(Typeface.MONOSPACE);
        errorCardRawText.setTextColor(Color.parseColor("#EF9A9A"));
        errorCardRawText.setMaxLines(6);
        errorCardRawText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ((LinearLayout) errorCardRawContainer).addView(errorCardRawText);

        card.addView(errorCardRawContainer);

        // Storage Full Recovery Action Buttons Row
        LinearLayout storageBtnRow = new LinearLayout(this);
        storageBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sRowParams = new LinearLayout.LayoutParams(-1, -2);
        sRowParams.topMargin = dp(8);
        storageBtnRow.setLayoutParams(sRowParams);

        btnErrorClearCache = createPixelButton("CLEAR CACHE & FREE SPACE", Color.parseColor("#D32F2F"), Color.WHITE);
        btnErrorClearCache.setOnClickListener(v -> showClearCacheConfirmation());
        storageBtnRow.addView(btnErrorClearCache, new LinearLayout.LayoutParams(0, dp(38), 1.0f));

        View sSpacer = new View(this);
        storageBtnRow.addView(sSpacer, new LinearLayout.LayoutParams(dp(8), 1));

        btnErrorOpenStorage = createPixelButton("OPEN STORAGE SETTINGS", getSurfaceElevatedColor(), Color.parseColor("#FFB74D"));
        btnErrorOpenStorage.setOnClickListener(v -> openStorageSettings());
        storageBtnRow.addView(btnErrorOpenStorage, new LinearLayout.LayoutParams(0, dp(38), 1.0f));

        btnErrorClearCache.setVisibility(View.GONE);
        btnErrorOpenStorage.setVisibility(View.GONE);
        card.addView(storageBtnRow);

        // Action Buttons Row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams btnRowParams = new LinearLayout.LayoutParams(-1, -2);
        btnRowParams.topMargin = dp(10);
        btnRow.setLayoutParams(btnRowParams);

        Button btnCopyDiag = createPixelButton("COPY DIAGNOSTICS", Color.parseColor("#3C1B1F"), Color.parseColor("#EF5350"));
        btnCopyDiag.setOnClickListener(v -> copyDiagnosticsToClipboard());
        LinearLayout.LayoutParams pCopy = new LinearLayout.LayoutParams(0, -2, 1.0f);
        pCopy.rightMargin = dp(6);
        btnRow.addView(btnCopyDiag, pCopy);

        Button btnLogs = createPixelButton("VIEW LOGS", getSurfaceElevatedColor(), getPrimaryTextColor());
        btnLogs.setOnClickListener(v -> {
            activeTab = 2; // Switch to Activity / Console tab
            updateBottomNavSelection();
            renderActiveTab();
        });
        LinearLayout.LayoutParams pLogs = new LinearLayout.LayoutParams(0, -2, 1.0f);
        btnRow.addView(btnLogs, pLogs);

        card.addView(btnRow);

        card.setVisibility(View.GONE);
        return card;
    }

    private void updateErrorDiagnosticCard(JellyfinController.State state) {
        if (errorDiagnosticCard == null || controller == null) return;

        boolean isError = (state == JellyfinController.State.CRASHED
                || state == JellyfinController.State.CRASH_LOOP
                || state == JellyfinController.State.FAILED);
        String lastErr = controller.getLastError();
        boolean hasErrorMsg = (lastErr != null && !lastErr.trim().isEmpty()
                && state != JellyfinController.State.RUNNING
                && state != JellyfinController.State.STOPPED);

        if (state == JellyfinController.State.RUNNING) {
            errorCardDismissed = false;
            errorDiagnosticCard.setVisibility(View.GONE);
            return;
        }

        if ((!isError && !hasErrorMsg) || errorCardDismissed) {
            errorDiagnosticCard.setVisibility(View.GONE);
            return;
        }

        errorDiagnosticCard.setVisibility(View.VISIBLE);

        String errStr = (lastErr != null) ? lastErr : "";
        long freeMb = (controller != null) ? controller.getAvailableInternalStorageMb() : 500;
        boolean isStorageFull = (freeMb < 50)
                || errStr.toLowerCase(Locale.ROOT).contains("storage is full")
                || errStr.toLowerCase(Locale.ROOT).contains("disk is full")
                || errStr.toLowerCase(Locale.ROOT).contains("sqlite_full")
                || errStr.toLowerCase(Locale.ROOT).contains("enospc");

        String cat;
        String what;
        String why;
        String fix;

        if (isStorageFull) {
            cat = "CRITICAL: STORAGE FULL";
            what = "Device internal storage is completely exhausted (< 50 MB free).";
            why = "Jellyfin SQLite databases and server logs require disk space. Server launch and auto-restarts have been halted to prevent a continuous crash loop.";
            fix = "1. Tap CLEAR CACHE & FREE SPACE below to remove temporary transcode caches.\n2. Tap OPEN STORAGE SETTINGS to delete unused applications or media files.\n3. Relaunch server once at least 100 MB free space is available.";
            if (btnErrorClearCache != null) btnErrorClearCache.setVisibility(View.VISIBLE);
            if (btnErrorOpenStorage != null) btnErrorOpenStorage.setVisibility(View.VISIBLE);
        } else {
            if (btnErrorClearCache != null) btnErrorClearCache.setVisibility(View.GONE);
            if (btnErrorOpenStorage != null) btnErrorOpenStorage.setVisibility(View.GONE);

            if (errStr.contains("8096") || errStr.toLowerCase(Locale.ROOT).contains("port")) {
                cat = "PORT CONFLICT";
                what = "HTTP Port 8096 is already bound or in use.";
                why = "Another instance of Jellyfin or another network server on your phone is occupying TCP port 8096.";
                fix = "1. Tap RESTART SERVER to terminate stale process sockets.\n2. Verify no secondary background media servers are running.";
            } else if (state == JellyfinController.State.CRASH_LOOP || errStr.toLowerCase(Locale.ROOT).contains("crash loop")) {
                cat = "CRASH LOOP";
                what = "Server failed repeatedly during launch sequence.";
                why = "Consecutive crashes exceeded the safety threshold (3 retries). This typically points to corrupted configuration, damaged database, or native library mismatch.";
                fix = "1. Tap RESET CRASH LOOP to unlatch the server.\n2. Inspect terminal traces in the Logs tab.\n3. If database is corrupt, perform CLEAN REINSTALL in Settings.";
            } else if (errStr.toLowerCase(Locale.ROOT).contains("bootstrap") || errStr.toLowerCase(Locale.ROOT).contains("extract") || errStr.toLowerCase(Locale.ROOT).contains("runtime")) {
                cat = "RUNTIME INIT ERROR";
                what = "Jellyfin binary package initialization failed.";
                why = "Asset decompression or binary permission setup was interrupted. Device storage may be exhausted or file access restricted.";
                fix = "1. Ensure at least 1 GB free internal storage.\n2. Confirm Storage permission is ON in Settings.\n3. Tap REINSTALL RUNTIME to unpack clean binaries.";
            } else if (errStr.contains("139") || errStr.contains("137") || errStr.toLowerCase(Locale.ROOT).contains("sigkill") || errStr.toLowerCase(Locale.ROOT).contains("sigsegv")) {
                cat = "PROCESS KILLED";
                what = "Jellyfin engine process was killed by the operating system.";
                why = "Android Low Memory Killer (LMK) stopped the background process to reclaim memory, or a native library segmentation fault occurred.";
                fix = "1. Tap START SERVER to relaunch.\n2. Set Battery Optimization to UNRESTRICTED in Settings.\n3. Close heavy background apps before scanning large media libraries.";
            } else {
                cat = "STARTUP FAILURE";
                what = "Server process exited unexpectedly (" + state.name() + ").";
                why = (errStr.isEmpty()) ? "The Jellyfin daemon stopped without completing readiness handshake." : errStr;
                fix = "1. Tap START SERVER or RESTART SERVER to retry.\n2. Review the terminal output in the Logs tab.\n3. Verify Storage and Battery permissions in Settings.";
            }
        }

        if (errorCardCategoryText != null) errorCardCategoryText.setText(cat);
        if (errorCardWhatText != null) errorCardWhatText.setText(what);
        if (errorCardWhyText != null) errorCardWhyText.setText(why);
        if (errorCardFixText != null) errorCardFixText.setText(fix);

        if (errorCardRawText != null) {
            String logs = controller.getLogs();
            String logSnippet = "";
            if (logs != null && !logs.isEmpty()) {
                String[] lines = logs.split("\n");
                int start = Math.max(0, lines.length - 4);
                StringBuilder sb = new StringBuilder();
                for (int i = start; i < lines.length; i++) {
                    if (lines[i].trim().isEmpty()) continue;
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(lines[i].trim());
                }
                logSnippet = sb.toString();
            }
            String raw = "State: " + state.name() + (errStr.isEmpty() ? "" : "\nError: " + errStr) +
                    (logSnippet.isEmpty() ? "" : "\nLogs:\n" + logSnippet);
            errorCardRawText.setText(raw);
        }
    }

    private void copyDiagnosticsToClipboard() {
        StringBuilder diag = new StringBuilder();
        diag.append("Pocketfin Jellyfin Diagnostic Report\n");
        diag.append("App Version: ").append(com.termux.BuildConfig.VERSION_NAME).append(" (Build ").append(com.termux.BuildConfig.VERSION_CODE).append(")\n");
        diag.append("Jellyfin Core: 12.3.0 ARM64\n");
        diag.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        diag.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        if (controller != null) {
            diag.append("Server State: ").append(controller.getState().name()).append("\n");
            diag.append("Last Error: ").append(controller.getLastError()).append("\n");
            diag.append("\n--- Log Tail ---\n");
            String logs = controller.getLogs();
            if (logs != null && !logs.isEmpty()) {
                String[] lines = logs.split("\n");
                int start = Math.max(0, lines.length - 20);
                for (int i = start; i < lines.length; i++) {
                    diag.append(lines[i]).append("\n");
                }
            }
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Pocketfin Error Diagnostics", diag.toString()));
            Toast.makeText(this, "Diagnostic report copied to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private void checkAndShowErrorPopup(JellyfinController.State state, String lastError) {
        if (state == JellyfinController.State.RUNNING || state == JellyfinController.State.STOPPED || state == JellyfinController.State.UNINITIALIZED) {
            hasShownErrorPopupForIncident = false;
            lastPoppedIncident = "";
            return;
        }

        boolean isCritical = (state == JellyfinController.State.CRASHED || state == JellyfinController.State.CRASH_LOOP || state == JellyfinController.State.FAILED);
        long freeMb = (controller != null) ? controller.getAvailableInternalStorageMb() : 500;
        boolean isStorageFull = (freeMb < 50) || (lastError != null && (lastError.toLowerCase(Locale.ROOT).contains("storage is full") || lastError.toLowerCase(Locale.ROOT).contains("disk is full") || lastError.toLowerCase(Locale.ROOT).contains("sqlite_full")));

        if (!isCritical && !isStorageFull) return;

        String incidentKey = state.name() + ":" + (lastError != null ? lastError : "") + ":" + (isStorageFull ? "storage" : "normal");
        if (hasShownErrorPopupForIncident && incidentKey.equals(lastPoppedIncident)) {
            return;
        }

        hasShownErrorPopupForIncident = true;
        lastPoppedIncident = incidentKey;

        showErrorPopupDialog(state, lastError, isStorageFull);
    }

    private void showErrorPopupDialog(JellyfinController.State state, String lastError, boolean isStorageFull) {
        if (isFinishing() || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && isDestroyed())) return;

        TextView tv = new TextView(this);
        tv.setTextSize(11.5f);
        tv.setTextColor(Color.parseColor("#A1A1AA"));
        tv.setLineSpacing(dp(2), 1.15f);

        if (isStorageFull) {
            tv.setText("Device internal storage has less than 50 MB remaining. The server cannot safely write to SQLite or log files and auto-restart has been halted to prevent a crash loop.\n\nPlease free up internal storage space.");
            showOledDialog("Critical: Storage Full", "Device storage space exhausted", tv,
                    "CLEAR CACHE", Color.parseColor("#EF4444"), this::showClearCacheConfirmation, "DISMISS", null);
        } else {
            String msg = (lastError != null && !lastError.isEmpty()) ? lastError : "The server process exited unexpectedly.";
            tv.setText(msg + "\n\nA diagnostic report can be copied or submitted to GitHub.");
            showOledDialog("Server Crash Detected", "State: " + state.name(), tv,
                    "COPY REPORT", getAccentColor(), this::copyDiagnosticsToClipboard, "DISMISS", null);
        }
    }

    private void openStorageSettings() {
        Intent[] storageIntents = new Intent[] {
                new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))
        };
        for (Intent intent : storageIntents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private void updateStorageInfoText() {
        refreshStorageBar();
    }

    private void showCodecAuditDialog() {
        TextView reportTv = new TextView(this);
        reportTv.setText(TranscodingDiagnostics.generateDetailedAuditReport());
        reportTv.setTypeface(Typeface.MONOSPACE);
        reportTv.setTextSize(10.5f);
        reportTv.setTextColor(Color.parseColor("#D4D4D8"));
        reportTv.setPadding(0, dp(4), 0, dp(4));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(reportTv);

        showOledDialog("Codec Audit Report", "Hardware MediaCodec & Software Capabilities", scroll,
                "COPY REPORT", getAccentColor(), () -> {
                    ClipboardManager cb = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cb != null) {
                        cb.setPrimaryClip(ClipData.newPlainText("Codec Report", reportTv.getText()));
                        Toast.makeText(this, "Copied SoC codec report to clipboard", Toast.LENGTH_SHORT).show();
                    }
                }, "CLOSE", null);
    }

    private void showClearCacheConfirmation() {
        TextView tv = new TextView(this);
        tv.setText("This removes temporary cache and FFmpeg transcode files only.\n\nYour Jellyfin server, libraries, accounts, media, and configurations will not be deleted.");
        tv.setTextSize(11.5f);
        tv.setTextColor(Color.parseColor("#A1A1AA"));
        tv.setLineSpacing(dp(2), 1.15f);

        showOledDialog("Clear Temporary Cache?", "Safely reclaim storage space", tv,
                "CLEAR CACHE", Color.parseColor("#EF4444"), this::executeSafeClearCache, "CANCEL", null);
    }

    private void executeSafeClearCache() {
        new Thread(() -> {
            boolean allSuccess = true;
            File home = com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR;
            File jellyfinCache = new File(home, ".cache/jellyfin");
            File appCache = getCacheDir();

            // Strict allowlist: Only these subdirectories and disposable items may be cleared
            String[] allowedJellyfinSubdirs = {
                    "transcodes", "audiodb-album", "audiodb-artist",
                    "extracted-audio-images", "fanart-movies", "images",
                    "imagesbyname", "omdb"
            };

            try {
                String canonicalCache = jellyfinCache.getCanonicalPath();

                // Clear allowlisted Jellyfin cache subdirectories
                if (jellyfinCache.exists() && jellyfinCache.isDirectory()) {
                    for (String sub : allowedJellyfinSubdirs) {
                        File targetSub = new File(jellyfinCache, sub);
                        if (targetSub.exists()) {
                            String canonicalTarget = targetSub.getCanonicalPath();
                            // Strict boundary & path traversal check
                            if (canonicalTarget.startsWith(canonicalCache) && !canonicalTarget.equals(canonicalCache)) {
                                if (!deleteDirectoryRecursively(targetSub)) {
                                    allSuccess = false;
                                }
                            }
                        }
                    }
                }

                // Clear app-level cache
                if (appCache != null && appCache.exists()) {
                    File[] appFiles = appCache.listFiles();
                    if (appFiles != null) {
                        for (File f : appFiles) {
                            if (!deleteDirectoryRecursively(f)) {
                                allSuccess = false;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error executing safe cache clear: " + e.getMessage(), e);
                allSuccess = false;
            }

            final boolean finalSuccess = allSuccess;
            runOnUiThread(() -> {
                updateStorageInfoText();
                refreshStorageBar();
                if (finalSuccess) {
                    Toast.makeText(FishbowlActivity.this, "Cache cleared successfully.", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(FishbowlActivity.this, "Cache partially cleared. Some temporary files could not be removed.", Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private boolean deleteDirectoryRecursively(File fileOrDir) {
        if (fileOrDir == null || !fileOrDir.exists()) return true;
        boolean success = true;
        if (fileOrDir.isDirectory()) {
            File[] children = fileOrDir.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!deleteDirectoryRecursively(child)) {
                        success = false;
                    }
                }
            }
        }
        return fileOrDir.delete() && success;
    }

    private long getFolderSizeMB(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long bytes = calculateDirSize(dir);
        return bytes / (1024 * 1024);
    }

    private long calculateDirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && java.nio.file.Files.isSymbolicLink(dir.toPath())) {
                return 0;
            }
        } catch (Throwable ignored) {}
        if (dir.isFile()) return dir.length();
        String absPath = dir.getAbsolutePath();
        if (absPath.startsWith("/storage") || absPath.startsWith("/mnt") || absPath.contains("/PocketfinMedia")) {
            return 0;
        }
        File[] files = dir.listFiles();
        if (files == null) return 0;
        long size = 0;
        for (File f : files) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && java.nio.file.Files.isSymbolicLink(f.toPath())) {
                    continue;
                }
            } catch (Throwable ignored) {}
            String path = f.getAbsolutePath();
            if (path.startsWith("/storage") || path.startsWith("/mnt") || path.contains("/PocketfinMedia") || f.getName().equals("storage") || f.getName().equals("PocketfinMedia")) {
                continue;
            }
            if (f.isFile()) {
                size += f.length();
            } else if (f.isDirectory()) {
                size += calculateDirSize(f);
            }
        }
        return size;
    }

    private View buildRuntimeStatusItem() {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(14), dp(12), dp(14), dp(12));
        item.setBackground(createBorderedRoundedDrawable(getSurfaceElevatedColor(), getBorderColor(), dp(1), dp(8)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(6);
        params.bottomMargin = dp(8);
        item.setLayoutParams(params);

        TextView titleTv = new TextView(this);
        titleTv.setText("Runtime Components Status");
        titleTv.setTextSize(13);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleTv.setTextColor(getPrimaryTextColor());
        item.addView(titleTv);

        runtimeStatusText = new TextView(this);
        runtimeStatusText.setTextSize(12);
        runtimeStatusText.setTextColor(getSecondaryTextColor());
        runtimeStatusText.setPadding(0, dp(4), 0, dp(8));
        item.addView(runtimeStatusText);

        btnSettingsRetry = createPixelButton("RETRY SETUP", getAccentColor(), Color.WHITE);
        btnSettingsRetry.setOnClickListener(v -> {
            Toast.makeText(this, "Retrying Pocketfin setup...", Toast.LENGTH_SHORT).show();
            controller.reinstallRuntime(this);
        });
        btnSettingsRetry.setVisibility(View.GONE);
        item.addView(btnSettingsRetry);

        Button btnViewSetup = createPixelButton("VIEW SETUP OVERVIEW & LOGS", Color.parseColor("#18191E"), Color.parseColor("#F4F4F5"));
        btnViewSetup.setTextSize(10f);
        btnViewSetup.setOnClickListener(v -> showSetupOverlay(true));
        LinearLayout.LayoutParams pViewSetup = new LinearLayout.LayoutParams(-1, dp(36));
        pViewSetup.bottomMargin = dp(6);
        item.addView(btnViewSetup, pViewSetup);

        btnSettingsReinstall = createPixelButton("REINSTALL RUNTIME", Color.parseColor("#455A64"), Color.WHITE);
        btnSettingsReinstall.setOnClickListener(v -> showReinstallConfirmation());
        item.addView(btnSettingsReinstall);

        Button btnAddQsTile = createPixelButton("ADD QUICK SETTINGS TILE", Color.parseColor("#18191E"), Color.parseColor("#F4F4F5"));
        btnAddQsTile.setTextSize(10f);
        btnAddQsTile.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                FishbowlQuickSettingsTileService.requestAddTile(this,
                    () -> Toast.makeText(this, "Pocketfin Quick Settings tile added!", Toast.LENGTH_SHORT).show(),
                    () -> Toast.makeText(this, "Quick Settings tile request cancelled or already present.", Toast.LENGTH_SHORT).show()
                );
            } else {
                Toast.makeText(this, "To add the Pocketfin tile: swipe down twice from the top of your screen, tap Edit (pencil icon), and drag the Pocketfin tile into active tiles.", Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams pAddTile = new LinearLayout.LayoutParams(-1, dp(36));
        pAddTile.topMargin = dp(6);
        item.addView(btnAddQsTile, pAddTile);

        refreshRuntimeStatusUI();
        return item;
    }

    private void refreshRuntimeStatusUI() {
        if (runtimeStatusText == null) return;
        boolean initialized = JellyfinBootstrapper.isInitialized(this);
        String lastErr = JellyfinBootstrapper.getLastError();
        JellyfinController.State state = controller != null ? controller.getState() : JellyfinController.State.UNINITIALIZED;

        StringBuilder sb = new StringBuilder();
        if (state == JellyfinController.State.INITIALIZING) {
            sb.append("STATUS: EXTRACTING & CONFIGURING...\n");
            String bMsg = controller.getBootstrapProgressMessage();
            int bPct = controller.getBootstrapProgressPercent();
            if (bMsg != null && !bMsg.isEmpty()) {
                sb.append(bMsg).append(" (").append(bPct).append("%)\n");
            }
            sb.append("Please keep the application open until installation finishes.");
            runtimeStatusText.setTextColor(Color.parseColor("#FFD54F"));
        } else if (initialized) {
            sb.append("STATUS: INSTALLED & VERIFIED\n");
            sb.append("- Pocketfin & Jellyfin Core 12.3.0\n");
            sb.append("- Microsoft .NET 10.0.12 Runtime Engine\n");
            sb.append("- FFmpeg 7.1.4-Jellyfin Transcoder\n");
            sb.append("- OpenSSL & SQLite3 System Libraries\n");
            sb.append("Runtime binaries are fully verified in application storage.");
            runtimeStatusText.setTextColor(Color.parseColor("#81C784"));
        } else {
            sb.append("STATUS: INSTALLATION FAILED / INCOMPLETE\n");
            if (lastErr != null && !lastErr.isEmpty()) {
                sb.append("Error detail: ").append(lastErr).append("\n");
            } else {
                sb.append("One or more runtime components are missing from storage.\n");
            }
            sb.append("Tap RETRY SETUP or REINSTALL RUNTIME to unpack fresh runtime binaries.");
            runtimeStatusText.setTextColor(Color.parseColor("#E57373"));
        }

        runtimeStatusText.setText(sb.toString());

        boolean failed = (!initialized && state != JellyfinController.State.INITIALIZING && state != JellyfinController.State.STARTING);
        boolean busy = (state == JellyfinController.State.INITIALIZING || state == JellyfinController.State.STARTING || state == JellyfinController.State.STOPPING);

        if (btnSettingsRetry != null) {
            btnSettingsRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
            btnSettingsRetry.setEnabled(!busy);
        }
        if (btnSettingsReinstall != null) {
            btnSettingsReinstall.setEnabled(!busy);
        }
    }

    private void showReinstallConfirmation() {
        TextView tv = new TextView(this);
        tv.setText("This will extract a fresh copy of Pocketfin and FFmpeg runtime files.\n\nYour existing media libraries, user accounts, database, and configurations will NOT be deleted.");
        tv.setTextSize(11.5f);
        tv.setTextColor(Color.parseColor("#A1A1AA"));
        tv.setLineSpacing(dp(2), 1.15f);

        showOledDialog("Reinstall Pocketfin Runtime?", "Clean runtime re-extraction", tv,
                "REINSTALL", getAccentColor(), () -> {
                    Toast.makeText(this, "Beginning clean runtime extraction...", Toast.LENGTH_SHORT).show();
                    controller.reinstallRuntime(this);
                }, "CANCEL", null);
    }

    // -- State Rendering Logic (NO EMOJIS) --------------------------------------

    @Override
    public void onServerChanged(final JellyfinController.State state) {
        runOnUiThread(() -> renderCurrentState());
    }

    @Override
    public void onBootstrapProgress(final String message, final int percent) {
        runOnUiThread(() -> updateSetupProgressUI(message, percent));
    }

    private void updateSetupProgressUI(final String message, final int percent) {
        if (setupOverlayView == null) return;
        if (setupOverlayView.getVisibility() != View.VISIBLE && !JellyfinBootstrapper.isInitialized(this)) {
            setupOverlayView.setVisibility(View.VISIBLE);
            setChromeVisibilityForSetup(true);
            setupOverlayView.bringToFront();
        }

        if (setupProgressBar != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setupProgressBar.setProgress(percent, true);
            } else {
                setupProgressBar.setProgress(percent);
            }
        }
        if (setupProgressText != null) {
            setupProgressText.setText(percent + "%");
            setupProgressText.setTextColor(getAccentColor());
        }
        if (setupDetailText != null) {
            setupDetailText.setText(message);
            setupDetailText.setTextColor(getSecondaryTextColor());
        }
        if (setupLogSummaryText != null) {
            setupLogSummaryText.setText(message);
        }

        updateSetupStageItem("setup_step_1", "1. Recombining split package archives (asset chunks)", percent >= 35, percent > 0 && percent < 35);
        updateSetupStageItem("setup_step_2", "2. Extracting Pocketfin & Jellyfin Core 12.3.0 ARM64 runtime", percent >= 65, percent >= 35 && percent < 65);
        updateSetupStageItem("setup_step_3", "3. Unpacking Microsoft .NET 10 & FFmpeg 7.1.4 transcoder", percent >= 88, percent >= 65 && percent < 88);
        updateSetupStageItem("setup_step_4", "4. Configuring POSIX permissions & system libraries", percent >= 95, percent >= 88 && percent < 95);
        updateSetupStageItem("setup_step_5", "5. Verifying server binaries & service readiness", percent >= 100, percent >= 95 && percent < 100);

        if (percent >= 100) {
            setupOverlayView.postDelayed(() -> {
                if (setupOverlayView != null && JellyfinBootstrapper.isInitialized(this)) {
                    isSetupOverlayManuallyOpened = false;
                    if (setupDismissBtn != null) {
                        setupDismissBtn.setVisibility(View.GONE);
                    }
                    setupOverlayView.setVisibility(View.GONE);
                    setChromeVisibilityForSetup(false);
                    renderActiveTab();
                }
                renderCurrentState();
            }, 600);
        }
    }

    private void renderCurrentState() {
        if (controller == null) return;
        renderSetupOverlayState();
        JellyfinController.State state = controller.getState();
        JellyfinController.StartupStage stage = controller.getStartupStage();

        if (statusBadge != null) {
            int color;
            String statusText;
            switch (state) {
                case RUNNING:
                    color = getSuccessColor();
                    statusText = "SERVER RUNNING";
                    break;
                case STARTING:
                    color = getWarningColor();
                    statusText = "STARTING SERVER";
                    break;
                case INITIALIZING:
                    color = getWarningColor();
                    statusText = "INITIALIZING RUNTIME";
                    break;
                case STOPPING:
                    color = Color.parseColor("#F97316");
                    statusText = "STOPPING SERVER";
                    break;
                case UNINITIALIZED:
                case STOPPED:
                    color = Color.parseColor("#A1A1AA");
                    statusText = "SERVER STOPPED";
                    break;
                case CRASHED:
                case FAILED:
                    color = getDangerColor();
                    statusText = "SERVER FAILED";
                    break;
                case CRASH_LOOP:
                    color = getDangerColor();
                    statusText = "CRASH LOOP DETECTED";
                    break;
                default:
                    color = getWarningColor();
                    statusText = state.name();
                    break;
            }
            statusBadge.setText("● " + statusText);
            statusBadge.setTextColor(color);
            statusBadge.setBackground(null);
            statusBadge.setPadding(0, 0, 0, 0);
        }

        // Render Slim Header Progress Bar & Notification Banner (Small progress bar not full screen)
        if (headerProgressBar != null) {
            boolean isSetupActive = (setupOverlayView != null && setupOverlayView.getVisibility() == View.VISIBLE);
            if (isSetupActive) {
                setChromeVisibilityForSetup(true);
            }
            boolean showLoading = !isSetupActive && (state == JellyfinController.State.INITIALIZING || state == JellyfinController.State.STARTING);
            if (showLoading) {
                headerProgressBar.setVisibility(View.VISIBLE);
                if (headerStatusBanner != null) headerStatusBanner.setVisibility(View.VISIBLE);

                int progressVal;
                String stageText;

                String bMsg = controller.getBootstrapProgressMessage();
                int bPct = controller.getBootstrapProgressPercent();

                if (state == JellyfinController.State.INITIALIZING && bMsg != null && !bMsg.isEmpty()) {
                    progressVal = Math.max(5, bPct);
                    stageText = "1/4 " + bMsg + " (" + progressVal + "%)";
                } else {
                    switch (stage) {
                        case STARTING_RUNTIME:
                            progressVal = (bPct > 0) ? bPct : 25;
                            stageText = (bMsg != null && !bMsg.isEmpty()) ? "1/4 " + bMsg : "1/4 Starting runtime environment...";
                            break;
                        case LAUNCHING_SERVER:
                            progressVal = 50;
                            stageText = "2/4 Launching Jellyfin server process...";
                            break;
                        case WAITING_FOR_SERVER:
                            progressVal = 70;
                            stageText = "3/4 Binding HTTP ports...";
                            break;
                        case CHECKING_READINESS:
                            progressVal = 90;
                            stageText = "4/4 Polling readiness & migrating database...";
                            break;
                        case READY:
                            progressVal = 100;
                            stageText = "Server Ready";
                            break;
                        default:
                            progressVal = 15;
                            stageText = "Initializing Jellyfin server...";
                            break;
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    headerProgressBar.setProgress(progressVal, true);
                } else {
                    headerProgressBar.setProgress(progressVal);
                }

                if (headerStatusBanner != null) {
                    headerStatusBanner.setText(stageText);
                }
            } else {
                headerProgressBar.setVisibility(View.GONE);
                if (headerStatusBanner != null) headerStatusBanner.setVisibility(View.GONE);
            }
        }

        // Render Real Stage Progress Card (NO EMOJIS)
        if (startupProgressCard != null) {
            boolean initialized = JellyfinBootstrapper.isInitialized(this);
            boolean isStarting = (state == JellyfinController.State.INITIALIZING || state == JellyfinController.State.STARTING);
            long readyGraceMs = 1500;
            if (state != JellyfinController.State.RUNNING) {
                if (!isStarting) startupCompletedTimeMs = 0;
            } else if (stage == JellyfinController.StartupStage.READY && startupCompletedTimeMs == 0) {
                startupCompletedTimeMs = System.currentTimeMillis();
            }

            boolean isJustReady = (state == JellyfinController.State.RUNNING && stage == JellyfinController.StartupStage.READY
                    && startupCompletedTimeMs > 0 && (System.currentTimeMillis() - startupCompletedTimeMs < readyGraceMs));
            boolean showStartupProgress = isStarting || isJustReady;

            startupProgressCard.setVisibility(showStartupProgress ? View.VISIBLE : View.GONE);

            if (showStartupProgress && txtStage1 != null) {
                if (startupProgressHeader != null) {
                    startupProgressHeader.setText(isJustReady ? "Pocketfin Server Ready" : "Starting Pocketfin Server...");
                }
                if (startupProgressBar != null) {
                    if (isJustReady) {
                        startupProgressBar.setIndeterminate(false);
                        startupProgressBar.setProgress(100);
                    } else {
                        startupProgressBar.setIndeterminate(true);
                    }
                }

                String bMsg = controller.getBootstrapProgressMessage();
                int bPct = controller.getBootstrapProgressPercent();

                boolean isRuntimeDone = initialized || (bPct == 100) || stage.ordinal() > JellyfinController.StartupStage.STARTING_RUNTIME.ordinal() || state == JellyfinController.State.RUNNING;
                String stage1Label = (bMsg != null && !bMsg.isEmpty()) ? "1. " + bMsg + " (" + bPct + "%)" : (initialized ? "1. Runtime environment ready" : "1. Starting runtime environment");
                updateStageRow(txtStage1, stage1Label, isRuntimeDone, !isRuntimeDone && (stage == JellyfinController.StartupStage.STARTING_RUNTIME || state == JellyfinController.State.INITIALIZING));

                boolean isLaunchDone = stage.ordinal() > JellyfinController.StartupStage.LAUNCHING_SERVER.ordinal() || state == JellyfinController.State.RUNNING;
                boolean isLaunchActive = stage == JellyfinController.StartupStage.LAUNCHING_SERVER && state != JellyfinController.State.RUNNING;
                updateStageRow(txtStage2, "2. Launching Pocketfin core server process", isLaunchDone, isLaunchActive);

                boolean isWaitDone = stage.ordinal() > JellyfinController.StartupStage.WAITING_FOR_SERVER.ordinal() || state == JellyfinController.State.RUNNING;
                boolean isWaitActive = stage == JellyfinController.StartupStage.WAITING_FOR_SERVER && state != JellyfinController.State.RUNNING;
                updateStageRow(txtStage3, "3. Waiting for server (binding port 8096)", isWaitDone, isWaitActive);

                boolean isReadinessDone = stage.ordinal() > JellyfinController.StartupStage.CHECKING_READINESS.ordinal() || state == JellyfinController.State.RUNNING;
                boolean isReadinessActive = stage == JellyfinController.StartupStage.CHECKING_READINESS && state != JellyfinController.State.RUNNING;
                updateStageRow(txtStage4, "4. Checking readiness & migrating database", isReadinessDone, isReadinessActive);

                boolean isServerReady = stage == JellyfinController.StartupStage.READY || state == JellyfinController.State.RUNNING;
                updateStageRow(txtStage5, "5. Ready (Server running)", isServerReady, false);
            }

            if (isStarting) {
                mainHandler.removeCallbacks(startupProgressPoller);
                mainHandler.postDelayed(startupProgressPoller, 500);
            } else if (isJustReady) {
                long remaining = readyGraceMs - (System.currentTimeMillis() - startupCompletedTimeMs);
                mainHandler.removeCallbacks(startupProgressPoller);
                mainHandler.postDelayed(startupProgressPoller, Math.max(100, remaining + 50));
            }
        }

        // Real-Time Server Error Diagnosis Card
        updateErrorDiagnosticCard(state);
        checkAndShowErrorPopup(state, controller.getLastError());

        // Authoritative Readiness Guard for OPEN JELLYFIN WEB UI & START SERVER
        boolean isReady = (state == JellyfinController.State.RUNNING && stage == JellyfinController.StartupStage.READY);
        boolean busy = (state == JellyfinController.State.INITIALIZING || state == JellyfinController.State.STARTING || state == JellyfinController.State.STOPPING);
        boolean crashLoop = (state == JellyfinController.State.CRASH_LOOP);
        boolean failed = (state == JellyfinController.State.FAILED || state == JellyfinController.State.CRASHED);

        if (btnOpenJellyfin != null) {
            if (state == JellyfinController.State.RUNNING) {
                btnOpenJellyfin.setVisibility(View.VISIBLE);
                if (isReady) {
                    applyButtonStyle(btnOpenJellyfin, "OPEN JELLYFIN", Color.WHITE, Color.BLACK, true);
                } else {
                    applyButtonStyle(btnOpenJellyfin, "STARTING WEB UI...", Color.parseColor("#27272A"), Color.WHITE, false);
                }
            } else {
                btnOpenJellyfin.setVisibility(View.GONE);
            }
        }

        if (btnStartServer != null) {
            if (state == JellyfinController.State.RUNNING) {
                btnStartServer.setVisibility(View.GONE);
            } else {
                btnStartServer.setVisibility(View.VISIBLE);
                if (state == JellyfinController.State.STARTING || state == JellyfinController.State.INITIALIZING) {
                    applyButtonStyle(btnStartServer, "STARTING SERVER...", Color.parseColor("#27272A"), getWarningColor(), false);
                } else if (state == JellyfinController.State.STOPPING) {
                    applyButtonStyle(btnStartServer, "STOPPING SERVER...", Color.parseColor("#27272A"), Color.parseColor("#F43F5E"), false);
                } else if (crashLoop) {
                    applyButtonStyle(btnStartServer, "SERVER CRASHED", Color.parseColor("#3F1D24"), getDangerColor(), false);
                } else if (failed) {
                    applyButtonStyle(btnStartServer, "RETRY START SERVER", getDangerColor(), Color.WHITE, true);
                } else if (!JellyfinBootstrapper.isInitialized(this)) {
                    applyButtonStyle(btnStartServer, "SETUP / RETRY INSTALL", Color.WHITE, Color.BLACK, true);
                } else {
                    applyButtonStyle(btnStartServer, "START SERVER", Color.WHITE, Color.BLACK, true);
                }
            }
        }

        if (btnStopServer != null) {
            if (state == JellyfinController.State.RUNNING) {
                applyDockButtonStyle(btnStopServer, "Stop", Color.parseColor("#E11D48"), Color.WHITE, R.drawable.ic_stop, true);
            } else {
                applyDockButtonStyle(btnStopServer, "Stop", Color.parseColor("#18181B"), Color.parseColor("#52525B"), R.drawable.ic_stop, false);
            }
        }

        if (btnRestartServer != null) {
            boolean canRestart = !busy && !crashLoop && (state == JellyfinController.State.RUNNING);
            if (canRestart) {
                applyDockButtonStyle(btnRestartServer, "Restart", Color.parseColor("#27272A"), Color.WHITE, R.drawable.ic_restart, true);
            } else {
                applyDockButtonStyle(btnRestartServer, "Restart", Color.parseColor("#18181B"), Color.parseColor("#52525B"), R.drawable.ic_restart, false);
            }
        }

        if (btnResetCrash != null) {
            if (crashLoop) {
                btnResetCrash.setVisibility(View.VISIBLE);
                boolean dbCorrupt = !BackupRestoreManager.isDatabaseHealthy(
                        new File(com.termux.shared.termux.TermuxConstants.TERMUX_HOME_DIR, ".local/share/jellyfin/data/jellyfin.db"));
                btnResetCrash.setText(dbCorrupt ? "AUTO-HEAL DATABASE & RESTART" : "RESET CRASH LOOP & RESTART");
            } else {
                btnResetCrash.setVisibility(View.GONE);
            }
        }

        // Show REINSTALL RUNTIME button on Home dashboard when installation/startup failed or user wants to re-bootstrap
        if (btnReinstallRuntime != null) {
            boolean showReinstall = failed || !JellyfinBootstrapper.isInitialized(this);
            btnReinstallRuntime.setVisibility(showReinstall ? View.VISIBLE : View.GONE);
            btnReinstallRuntime.setEnabled(!busy);
        }

        // Refresh Settings Runtime Status if visible
        refreshRuntimeStatusUI();

        // Refresh live server health & resources
        refreshServerHealthUI();

        // Broadcast state change to Home Screen Widgets and Quick Settings Tile
        com.fishbowl.app.widget.FishbowlWidgetProvider.updateAllWidgets(this);
        FishbowlQuickSettingsTileService.requestTileUpdate(this);
    }

    private void updateStageRow(TextView tv, String label, boolean completed, boolean active) {
        if (tv == null) return;
        if (completed) {
            tv.setText("[READY]  " + label);
            tv.setTextColor(Color.parseColor("#81C784"));
        } else if (active) {
            tv.setText("[IN PROGRESS]  " + label);
            tv.setTextColor(getWarningColor());
        } else {
            tv.setText("[WAITING]  " + label);
            tv.setTextColor(getSecondaryTextColor());
        }
    }

    // -- Storage & Network Helpers ----------------------------------------------

    private volatile String cachedRawLanIp = null;
    private volatile String cachedRawTailscaleIp = null;
    private volatile boolean isScanningNetwork = false;

    private void updateLanAddressViews(String rawLan, String rawTailscale) {
        if (clientEndpointsContainer != null) {
            renderClientStreamingEndpoints(rawLan, rawTailscale);
            return;
        }
        if (lanIpValueText != null) {
            View dotLan = (rowLanView != null) ? rowLanView.findViewWithTag("dot_lan") : null;
            if (rawLan == null) {
                lanIpValueText.setText("Wi-Fi not connected");
                lanIpValueText.setTextColor(Color.parseColor("#71717A"));
                setEndpointCopyState(btnCopyLanIp, rowLanView, dotLan, false);
            } else {
                lanIpValueText.setText(rawLan + ":8096");
                lanIpValueText.setTextColor(Color.parseColor("#E4E4E7"));
                setEndpointCopyState(btnCopyLanIp, rowLanView, dotLan, true);
            }
        }
        if (localIpValueText != null) {
            View dotLocal = (rowLocalView != null) ? rowLocalView.findViewWithTag("dot_local") : null;
            localIpValueText.setText("127.0.0.1:8096");
            localIpValueText.setTextColor(Color.parseColor("#E4E4E7"));
            setEndpointCopyState(btnCopyLocalIp, rowLocalView, dotLocal, true);
        }
        if (tailscaleIpValueText != null) {
            View dotTailscale = (rowTailscaleView != null) ? rowTailscaleView.findViewWithTag("dot_tailscale") : null;
            if (rawTailscale == null) {
                tailscaleIpValueText.setText("Tailscale not active");
                tailscaleIpValueText.setTextColor(Color.parseColor("#71717A"));
                setEndpointCopyState(btnCopyTailscaleIp, rowTailscaleView, dotTailscale, false);
            } else {
                tailscaleIpValueText.setText(rawTailscale + ":8096");
                tailscaleIpValueText.setTextColor(Color.parseColor("#E4E4E7"));
                setEndpointCopyState(btnCopyTailscaleIp, rowTailscaleView, dotTailscale, true);
            }
        }
    }

    private void refreshLanAddress() {
        // Fast path: instant render from in-memory cache with zero UI thread block
        updateLanAddressViews(cachedRawLanIp, cachedRawTailscaleIp);

        // Background asynchronous interface traversal
        if (!isScanningNetwork) {
            isScanningNetwork = true;
            bgExecutor.execute(() -> {
                try {
                    String rawLan = getRawLanIp();
                    String rawTailscale = getRawTailscaleIp();
                    cachedRawLanIp = rawLan;
                    cachedRawTailscaleIp = rawTailscale;
                    runOnUiThread(() -> updateLanAddressViews(rawLan, rawTailscale));
                } finally {
                    isScanningNetwork = false;
                }
            });
        }
    }

    public String getRawLanIp() {
        return NetworkUtils.getRawLanIp();
    }

    private String getLanAddress() {
        return NetworkUtils.getLanAddress();
    }

    public String getRawTailscaleIp() {
        return NetworkUtils.getRawTailscaleIp();
    }

    private String getTailscaleAddress() {
        return NetworkUtils.getTailscaleAddress();
    }

    private boolean isTailscaleIp(String ip) {
        return NetworkUtils.isTailscaleIp(ip);
    }

    private void setupNetworkMonitor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                networkCallback = new ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(@NonNull Network n) { runOnUiThread(() -> refreshLanAddress()); }
                    @Override public void onLost(@NonNull Network n) { runOnUiThread(() -> refreshLanAddress()); }
                    @Override public void onCapabilitiesChanged(@NonNull Network n, @NonNull NetworkCapabilities c) { runOnUiThread(() -> refreshLanAddress()); }
                };
                try {
                    NetworkRequest req = new NetworkRequest.Builder()
                            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                            .build();
                    cm.registerNetworkCallback(req, networkCallback);
                } catch (Exception ignored) {}
            }
        } else {
            connectivityReceiver = new BroadcastReceiver() {
                @Override public void onReceive(Context ctx, Intent intent) { refreshLanAddress(); }
            };
            registerReceiver(connectivityReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        }
    }

    private void teardownNetworkMonitor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && networkCallback != null) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                try { cm.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
            }
            networkCallback = null;
        }
        if (connectivityReceiver != null) {
            try { unregisterReceiver(connectivityReceiver); } catch (Exception ignored) {}
            connectivityReceiver = null;
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 102);
            }
        }
    }

    private void requestStoragePermissionIfNeeded() {
        MediaStorageManager sm = MediaStorageManager.getInstance(this);
        if (!sm.hasStoragePermission()) {
            sm.requestStoragePermission(this);
        }
    }

    private void requestIgnoreBatteryOptimizationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                try {
                    Intent intent = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception ignored) {}
            }
        }
    }

    // -- Design Utilities -------------------------------------------------------

    private Button createPillCopyButton() {
        Button btn = new Button(this);
        btn.setText("COPY");
        btn.setTextSize(10f);
        btn.setLetterSpacing(0.04f);
        btn.setAllCaps(true);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setTextColor(getPrimaryTextColor());
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            btn.setStateListAnimator(null);
        }

        GradientDrawable shape = createBorderedRoundedDrawable(getSurfaceElevatedColor(), getBorderColor(), dp(1), dp(6));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(colorWithAlpha(getAccentColor(), 80)),
                    shape,
                    null);
            btn.setBackground(ripple);
        } else {
            btn.setBackground(shape);
        }

        btn.setPadding(dp(10), 0, dp(10), 0);
        btn.setMinWidth(dp(56));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        btn.setLayoutParams(p);
        return btn;
    }

    private Button createPixelButton(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11f);
        b.setLetterSpacing(0.03f);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            b.setStateListAnimator(null);
        }

        int strokeColor;
        if (bgColor == getSurfaceElevatedColor() || bgColor == getSurfaceColor() || bgColor == Color.TRANSPARENT) {
            strokeColor = getBorderColor();
        } else if (bgColor == Color.WHITE) {
            strokeColor = Color.argb(40, 255, 255, 255);
        } else {
            strokeColor = colorWithAlpha(textColor, 45);
        }
        GradientDrawable defaultShape = createBorderedRoundedDrawable(bgColor, strokeColor, dp(1), dp(10));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int rippleColor = (textColor == Color.WHITE || textColor == Color.parseColor("#090D12"))
                    ? Color.argb(80, 255, 255, 255)
                    : colorWithAlpha(getAccentColor(), 80);
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(rippleColor),
                    defaultShape,
                    null);
            b.setBackground(ripple);
        } else {
            b.setBackground(defaultShape);
        }

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(36));
        params.topMargin = dp(6);
        b.setLayoutParams(params);

        // Tactile press animation without swallowing click events
        b.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
            }
            return false; // Crucial: allow click listener to receive event!
        });

        return b;
    }

    private Button createOutlinePixelButton(String text, int outlineColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(10.5f);
        b.setLetterSpacing(0.04f);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            b.setStateListAnimator(null);
        }

        GradientDrawable defaultShape = createBorderedRoundedDrawable(Color.BLACK, outlineColor, dp(1), dp(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int rippleColor = colorWithAlpha(outlineColor, 60);
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(rippleColor),
                    defaultShape,
                    null);
            b.setBackground(ripple);
        } else {
            b.setBackground(defaultShape);
        }

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(34));
        b.setLayoutParams(params);

        b.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).start();
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
            }
            return false;
        });

        return b;
    }

    private void applyOutlineButtonStyle(Button b, int outlineColor, int textColor) {
        if (b == null) return;
        b.setTextColor(textColor);
        GradientDrawable defaultShape = createBorderedRoundedDrawable(Color.BLACK, outlineColor, dp(1), dp(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int rippleColor = colorWithAlpha(outlineColor, 60);
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(rippleColor),
                    defaultShape,
                    null);
            b.setBackground(ripple);
        } else {
            b.setBackground(defaultShape);
        }
    }

    private void applyButtonStyle(Button btn, String text, int bgColor, int textColor, boolean enabled) {
        if (btn == null) return;
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setEnabled(enabled);
        btn.setAlpha(1.0f);
        btn.setTextSize(12);
        btn.setLetterSpacing(0.06f);
        btn.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        btn.setAllCaps(true);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setPadding(0, 0, 0, 0);
        btn.setGravity(Gravity.CENTER);
        btn.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            btn.setStateListAnimator(null);
        }

        int strokeColor = (bgColor == Color.WHITE) ? Color.WHITE : Color.TRANSPARENT;
        GradientDrawable defaultShape = createBorderedRoundedDrawable(bgColor, strokeColor, 0, dp(10));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int rippleColor = (bgColor == Color.WHITE)
                    ? Color.argb(40, 0, 0, 0)
                    : Color.argb(40, 255, 255, 255);
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(rippleColor),
                    defaultShape,
                    null);
            btn.setBackground(ripple);
        } else {
            btn.setBackground(defaultShape);
        }
    }

    private void applyDockButtonStyle(Button btn, String text, int bgColor, int textColor, int iconRes, boolean enabled) {
        if (btn == null) return;
        btn.setTextColor(textColor);
        btn.setEnabled(enabled);
        btn.setAlpha(enabled ? 1.0f : 0.65f);
        btn.setTextSize(12);
        btn.setLetterSpacing(0.06f);
        btn.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setPadding(0, 0, 0, 0);
        btn.setGravity(Gravity.CENTER);
        btn.setIncludeFontPadding(false);
        btn.setAllCaps(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            btn.setStateListAnimator(null);
        }

        btn.setText(text.toUpperCase(Locale.US));
        btn.setCompoundDrawables(null, null, null, null);

        int strokeColor = (bgColor == Color.WHITE) ? Color.WHITE : Color.TRANSPARENT;
        GradientDrawable bgShape = createBorderedRoundedDrawable(
                bgColor,
                strokeColor,
                0,
                dp(10)
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int rippleColor = (bgColor == Color.WHITE)
                    ? Color.argb(40, 0, 0, 0)
                    : Color.argb(40, 255, 255, 255);
            android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(rippleColor),
                    bgShape,
                    null);
            btn.setBackground(ripple);
        } else {
            btn.setBackground(bgShape);
        }
    }

    private static class CenteredImageSpan extends ImageSpan {
        CenteredImageSpan(Drawable drawable) {
            super(drawable);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, @NonNull Paint paint) {
            Drawable b = getDrawable();
            canvas.save();
            Paint.FontMetricsInt fm = paint.getFontMetricsInt();
            int transY = (y + fm.descent + y + fm.ascent) / 2 - b.getBounds().bottom / 2;
            canvas.translate(x, transY);
            b.draw(canvas);
            canvas.restore();
        }
    }

    private GradientDrawable createRoundedDrawable(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radiusDp);
        return gd;
    }

    private GradientDrawable createBorderedRoundedDrawable(int bgColor, int borderColor, int strokeWidthPx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setStroke(strokeWidthPx, borderColor);
        gd.setCornerRadius(radiusDp);
        return gd;
    }

    private int colorWithAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private final UpdateManager.UpdateListener updateListener = new UpdateManager.UpdateListener() {
        @Override
        public void onUpdateStateChanged(UpdateManager.State state) {
            refreshUpdateUI();
        }

        @Override
        public void onDownloadProgress(long bytesDownloaded, long totalBytes) {
            refreshUpdateProgress(bytesDownloaded, totalBytes);
        }
    };

    private void updateChannelSelectionUI() {
        if (btnChannelStable == null || btnChannelBeta == null) return;
        String channel = UpdateManager.getInstance(this).getUpdateChannel();
        boolean isBeta = UpdateManager.CHANNEL_BETA.equals(channel);

        if (!isBeta) {
            btnChannelStable.setBackground(createRoundedDrawable(getAccentColor(), dp(6)));
            btnChannelStable.setTextColor(Color.WHITE);
            btnChannelBeta.setBackground(null);
            btnChannelBeta.setTextColor(Color.parseColor("#71717A"));
        } else {
            btnChannelBeta.setBackground(createRoundedDrawable(Color.parseColor("#F59E0B"), dp(6)));
            btnChannelBeta.setTextColor(Color.WHITE);
            btnChannelStable.setBackground(null);
            btnChannelStable.setTextColor(Color.parseColor("#71717A"));
        }

        if (updateChannelBadge != null) {
            updateChannelBadge.setText(isBeta ? "Beta preview and bleeding-edge builds" : "Official stable releases (Recommended)");
            updateChannelBadge.setTextColor(Color.parseColor("#71717A"));
            updateChannelBadge.setBackground(null);
            updateChannelBadge.setPadding(0, dp(2), 0, 0);
        }
    }

    private void refreshUpdateUI() {
        if (updateStatusText == null || updateActionBtn == null) return;
        UpdateManager manager = UpdateManager.getInstance(this);
        UpdateManager.State state = manager.getCurrentState();

        int currentCode = manager.getCurrentVersionCode(this);
        String currentName = manager.getCurrentVersionName(this);
        String channel = manager.getUpdateChannel();
        String channelLabel = UpdateManager.CHANNEL_BETA.equals(channel) ? "Beta Channel" : "Stable Channel";

        StringBuilder sb = new StringBuilder();
        sb.append("- Installed Build: v").append(currentName).append(" (Build ").append(currentCode).append(")\n");
        sb.append("- Update Channel: ").append(channelLabel).append("\n");
        if (manager.getLatestVersionCode() > 0) {
            sb.append("- Latest on GitHub: v").append(manager.getLatestVersionName())
              .append(" (Build ").append(manager.getLatestVersionCode()).append(")\n");
        }
        sb.append("\n");
        String verInfo = sb.toString();

        updateChannelSelectionUI();
        if (updateForceDownloadBtn != null) {
            updateForceDownloadBtn.setVisibility(View.GONE);
        }

        switch (state) {
            case IDLE:
                updateStatusText.setText(verInfo + "Status: Ready to check GitHub for updates.");
                updateActionBtn.setText("Check for updates");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.checkForUpdates(this, true));
                break;
            case CHECKING:
                updateStatusText.setText(verInfo + "Checking GitHub releases for " + channelLabel + "...");
                updateActionBtn.setVisibility(View.GONE);
                break;
            case UP_TO_DATE:
                if (manager.getLatestVersionCode() > 0 && currentCode > manager.getLatestVersionCode()) {
                    updateStatusText.setText(verInfo + "Status: You are running an active development build (Build " + currentCode + "), which is newer than the latest GitHub release (Build " + manager.getLatestVersionCode() + "). All integrated companion services are up to date.");
                } else if (manager.getLatestVersionCode() > 0 && currentCode == manager.getLatestVersionCode()) {
                    updateStatusText.setText(verInfo + "Status: You're running the latest official release for " + channelLabel + ". All integrated companion services are up to date.");
                } else {
                    updateStatusText.setText(verInfo + "Status: Your app and all integrated services are up to date.");
                }
                updateActionBtn.setText("Check for updates");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.checkForUpdates(this, true));
                if (updateForceDownloadBtn != null && !manager.getApkUrl().isEmpty()) {
                    updateForceDownloadBtn.setVisibility(View.VISIBLE);
                    updateForceDownloadBtn.setText("Force Re-download (v" + manager.getLatestVersionName() + ")");
                    updateForceDownloadBtn.setOnClickListener(v -> manager.startDownload(this));
                }
                break;
            case UPDATE_AVAILABLE:
                updateStatusText.setText(verInfo + "Status: Update Available! (v" + manager.getLatestVersionName() + ")\n\nWhat's new:\n" + manager.getLatestReleaseNotes());
                updateActionBtn.setText("Download update");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.startDownload(this));
                break;
            case DOWNLOADING:
                updateStatusText.setText(verInfo + "Status: Downloading update...");
                updateActionBtn.setVisibility(View.GONE);
                break;
            case DOWNLOAD_COMPLETE:
                updateStatusText.setText(verInfo + "Status: Update downloaded successfully.");
                updateActionBtn.setText("Verify and install");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.installUpdate(this));
                break;
            case VERIFYING:
                updateStatusText.setText(verInfo + "Status: Verifying SHA-256 package checksum...");
                updateActionBtn.setVisibility(View.GONE);
                break;
            case VERIFICATION_SUCCESSFUL:
                updateStatusText.setText(verInfo + "Status: Package verified and integrity confirmed.");
                updateActionBtn.setText("Install update");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.installUpdate(this));
                break;
            case VERIFICATION_FAILED:
                updateStatusText.setText(verInfo + "Status: Update verification failed (corrupt file).");
                updateActionBtn.setText("Retry download");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.startDownload(this));
                break;
            case PERMISSION_REQUIRED:
                updateStatusText.setText(verInfo + "Status: Permission to install unknown apps is required.");
                updateActionBtn.setText("Open settings");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.openInstallPermissionSettings(this));
                break;
            case DOWNLOAD_FAILED:
                updateStatusText.setText(verInfo + "Status: Update download failed. Check network connection.");
                updateActionBtn.setText("Retry download");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.startDownload(this));
                break;
            case NETWORK_UNAVAILABLE:
                updateStatusText.setText(verInfo + "Status: Unable to reach GitHub or rate limit exceeded. Please check connection.");
                updateActionBtn.setText("Check for updates");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.checkForUpdates(this, true));
                break;
            case RELEASE_UNAVAILABLE:
                updateStatusText.setText(verInfo + "Status: No releases currently available for " + channelLabel + ".");
                updateActionBtn.setText("Check for updates");
                updateActionBtn.setVisibility(View.VISIBLE);
                updateActionBtn.setOnClickListener(v -> manager.checkForUpdates(this, true));
                break;
        }
    }

    private void refreshUpdateProgress(long downloaded, long total) {
        if (updateStatusText == null) return;
        UpdateManager manager = UpdateManager.getInstance(this);
        String currentName = manager.getCurrentVersionName(this);
        int currentCode = manager.getCurrentVersionCode(this);
        String channel = manager.getUpdateChannel();
        String channelLabel = UpdateManager.CHANNEL_BETA.equals(channel) ? "Beta Channel" : "Stable Channel";
        String verInfo = "- Installed: v" + currentName + " (" + currentCode + ") - " + channelLabel + "\n\n";

        long downloadedMb = downloaded / (1024 * 1024);
        long totalMb = total / (1024 * 1024);
        int percent = total > 0 ? (int) ((downloaded * 100) / total) : 0;

        updateStatusText.setText(verInfo + "Downloading update: Pocketfin v" + manager.getLatestVersionName() + "\n" + percent + "%\nProgress: " + downloadedMb + " MB / " + totalMb + " MB");
    }

    private String readFirstLine(File f) {
        if (!f.exists()) return "";
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(f))) {
            String line = br.readLine();
            return line != null ? line.trim() : "";
        } catch (Throwable t) {
            return "";
        }
    }
}
