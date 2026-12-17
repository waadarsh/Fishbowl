package com.fishbowl.app;

import com.fishbowl.app.ui.WebUi;
import com.fishbowl.app.ui.WebViews;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import androidx.activity.OnBackPressedCallback;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;

import com.termux.BuildConfig;
import com.termux.R;

import java.net.InetAddress;

/**
 * Phase 12: Playback & Streaming Performance Hardened Jellyfin Activity.
 * Also supports generic in-app service Web UI loading (Radarr, Sonarr, Prowlarr, Transmission, Seerr).
 */
public final class JellyfinWebActivity extends AppCompatActivity implements JellyfinController.Listener {
    private static final String TAG = "JellyfinWebActivity";

    public static final String EXTRA_URL = "extra_url";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_SERVICE_ID = "extra_service_id";

    private WebView web;
    private FrameLayout rootLayout;
    private View loadingView;
    private final WebUi webUi = new WebUi();
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private JellyfinController controller;
    private boolean loaded = false;
    private String customUrl = null;
    private String customTitle = null;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean isDestroyed = false;

    private static final int COLOR_BG = Color.BLACK;
    private static final int COLOR_SURFACE = Color.BLACK;
    private static final int COLOR_TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private static final int COLOR_TEXT_MUTED = Color.parseColor("#8A9198");
    private static final int COLOR_ACCENT = Color.parseColor("#10B981");

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        customUrl = intent != null ? intent.getStringExtra(EXTRA_URL) : null;
        customTitle = intent != null ? intent.getStringExtra(EXTRA_TITLE) : null;
        if (customUrl != null && !customUrl.isEmpty()) {
            loaded = false;
            connectToCustomService();
        }
    }

    @SuppressLint("SetJavaScriptEnabled") 
    @Override 
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        controller = JellyfinController.getInstance();

        customUrl = getIntent() != null ? getIntent().getStringExtra(EXTRA_URL) : null;
        customTitle = getIntent() != null ? getIntent().getStringExtra(EXTRA_TITLE) : null;

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(COLOR_BG);

        // Create WebView (invisible initially until server is RUNNING)
        getOnBackPressedDispatcher().addCallback(this, backCallback);
        web = new WebView(this);
        web.setVisibility(View.GONE);

        // Configure CookieManager for session/cookie persistence
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(web, true);
        }

        // Configure WebSettings for playback & UI performance
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        web.addJavascriptInterface(new FishbowlWebBridge(), "FishbowlBridge");
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadsImagesAutomatically(true);
        settings.setBlockNetworkImage(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            settings.setMediaPlaybackRequiresUserGesture(false);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            settings.setOffscreenPreRaster(true);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }

        // Enable responsive mobile viewport: respects <meta name="viewport" content="width=device-width">
        // so Radarr and Sonarr automatically detect and render their sleek mobile UI on phones,
        // while continuing to render the desktop UI when accessed from a desktop PC browser.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);

        String defaultUa = settings.getUserAgentString();
        if (defaultUa != null && !defaultUa.contains("Mobile")) {
            settings.setUserAgentString(defaultUa + " Mobile Safari/537.36");
        }

        // Set WebChromeClient for HTML5 full-screen video playback & console diagnostics
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (BuildConfig.DEBUG) {
                    Log.d("JellyfinWebJS", message.message() + " -- From line "
                            + message.lineNumber() + " of " + message.sourceId());
                }
                return true;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    onHideCustomView();
                    return;
                }
                customView = view;
                customViewCallback = callback;
                customView.setBackgroundColor(Color.BLACK);
                rootLayout.addView(customView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                updateBackCallback();
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                rootLayout.removeView(customView);
                customView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
                web.setVisibility(View.VISIBLE);
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                updateBackCallback();
            }
        });

        // Set WebViewClient with smart LAN/loopback host validation and playback diagnostic logging
        web.setWebViewClient(new WebViewClient() {
            private String currentAttemptId = "";
            private long lastAttemptTime = 0;

            @Override 
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { 
                if (request == null || request.getUrl() == null) return false;
                String host = request.getUrl().getHost();
                if (!isLocalOrLanHost(host)) {
                    try {
                        Intent browserIntent = new Intent(Intent.ACTION_VIEW, request.getUrl());
                        startActivity(browserIntent);
                    } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }

            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (BuildConfig.DEBUG && request != null && request.getUrl() != null) {
                    String urlPath = request.getUrl().getPath();
                    if (urlPath != null && (urlPath.contains("/Items/") || urlPath.contains("/Videos/") || urlPath.contains("/hls/") || urlPath.contains("/Trailers"))) {
                        long now = System.currentTimeMillis();
                        if (now - lastAttemptTime > 4000 || currentAttemptId.isEmpty()) {
                            currentAttemptId = java.util.UUID.randomUUID().toString().substring(0, 8);
                        }
                        lastAttemptTime = now;

                        // Sanitize URL to ensure passwords, tokens, and secrets are NEVER logged
                        android.net.Uri uri = request.getUrl();
                        android.net.Uri.Builder cleanBuilder = uri.buildUpon().clearQuery();
                        for (String paramName : uri.getQueryParameterNames()) {
                            if (!"api_key".equalsIgnoreCase(paramName) && !"token".equalsIgnoreCase(paramName) && !"X-Emby-Token".equalsIgnoreCase(paramName)) {
                                cleanBuilder.appendQueryParameter(paramName, uri.getQueryParameter(paramName));
                            } else {
                                cleanBuilder.appendQueryParameter(paramName, "[REDACTED]");
                            }
                        }
                        String sanitizedUrl = cleanBuilder.build().toString();

                        String actionType = "OTHER_MEDIA_REQ";
                        if (urlPath.contains("/PlaybackInfo")) actionType = "PLAYBACK_INFO";
                        else if (urlPath.contains("/Trailers")) actionType = "TRAILER_REQ";
                        else if (urlPath.contains("/stream") || urlPath.contains("/master.m3u8") || urlPath.contains("/main.m3u8")) actionType = "STREAM_REQ";
                        else if (urlPath.contains("/hls/")) actionType = "HLS_TRANSCODE_REQ";

                        Log.d("JellyfinPlaybackDiag", String.format(
                                "[PLAYBACK_DIAG] [AttemptID: %s] [Timestamp: %d] [Action: %s] [Path: %s] [Method: %s]",
                                currentAttemptId, now, actionType, sanitizedUrl, request.getMethod()));
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                applyTheme(url); // early, so the plain look does not flash first
            }

            @Override
            public void onReceivedSslError(WebView view, android.webkit.SslErrorHandler handler, android.net.http.SslError error) {
                Log.e(TAG, "SSL certificate validation failed: " + (error != null ? error.toString() : "unknown") + ". Rejecting connection for security.");
                if (handler != null) {
                    handler.cancel();
                }
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                super.doUpdateVisitedHistory(view, url, isReload);
                // Also reports the page changes Jellyfin makes without loading a new page
                updateBackCallback();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                updateBackCallback();
                // Guarantee responsive mobile viewport for any UI missing meta tag
                view.evaluateJavascript(
                    "(function() {" +
                    "  if (!document.querySelector('meta[name=\"viewport\"]')) {" +
                    "    var meta = document.createElement('meta');" +
                    "    meta.name = 'viewport';" +
                    "    meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes';" +
                    "    document.getElementsByTagName('head')[0].appendChild(meta);" +
                    "  }" +
                    "})();", null);

                applyTheme(url);

                // Only install authorized local authentication bridge callbacks on verified local service origins
                if (!isLocalServiceUrl(url)) {
                    return;
                }

                view.evaluateJavascript(
                    "(function() {" +
                    "  if (window._fbHooksInstalled) return;" +
                    "  window._fbHooksInstalled = true;" +
                    "  function parseJsonBody(b) {" +
                    "    if (!b) return null;" +
                    "    try { if (typeof b === 'string') return JSON.parse(b); } catch (e) {}" +
                    "    return null;" +
                    "  }" +
                    "  function handleAuthPayload(uUrl, data) {" +
                    "    if (!data || !window.FishbowlBridge) return;" +
                    "    try {" +
                    "      var pw = data.NewPw || data.newPw || data.Password || data.password || data.Pw || data.pw || '';" +
                    "      var u = data.Name || data.name || data.Username || data.username || data.UserName || '';" +
                    "      if (pw) { window.FishbowlBridge.notifyPasswordChanged(u, pw); }" +
                    "    } catch (e) {}" +
                    "  }" +
                    "  if (window.fetch) {" +
                    "    var origFetch = window.fetch;" +
                    "    window.fetch = function() {" +
                    "      var uArg = arguments[0];" +
                    "      var init = arguments[1];" +
                    "      if (init && init.body) {" +
                    "        var strU = typeof uArg === 'string' ? uArg : (uArg && uArg.url ? uArg.url : '');" +
                    "        var parsed = parseJsonBody(init.body);" +
                    "        if (parsed) handleAuthPayload(strU, parsed);" +
                    "      }" +
                    "      return origFetch.apply(this, arguments);" +
                    "    };" +
                    "  }" +
                    "  var origSend = XMLHttpRequest.prototype.send;" +
                    "  XMLHttpRequest.prototype.send = function(b) {" +
                    "    if (b) {" +
                    "      var parsed = parseJsonBody(b);" +
                    "      if (parsed) handleAuthPayload(this._fbUrl || '', parsed);" +
                    "    }" +
                    "    return origSend.apply(this, arguments);" +
                    "  };" +
                    "  var origOpen = XMLHttpRequest.prototype.open;" +
                    "  XMLHttpRequest.prototype.open = function(m, u) {" +
                    "    this._fbUrl = u;" +
                    "    return origOpen.apply(this, arguments);" +
                    "  };" +
                    "})();", null);
            }

            private int connectionRetryCount = 0;

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame() && connectionRetryCount < 4) {
                    connectionRetryCount++;
                    Log.w(TAG, "WebView main frame error (attempt " + connectionRetryCount + "): " + (error != null ? error.getDescription() : "unknown") + ", retrying...");
                    handler.postDelayed(() -> {
                        if (!isDestroyed && view != null) {
                            view.loadUrl(customUrl != null ? customUrl : "http://127.0.0.1:8096");
                        }
                    }, 1500);
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                Log.w(TAG, "WebView render process killed (crashed=" + (detail != null && detail.didCrash()) + ")");
                if (view != null) {
                    if (view.getParent() instanceof ViewGroup) {
                        ((ViewGroup) view.getParent()).removeView(view);
                    }
                    try {
                        view.destroy();
                    } catch (Throwable ignored) {}
                }
                return true; // Keep app process alive
            }
        });

        // Create Native Loading View
        loadingView = createLoadingView();

        rootLayout.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rootLayout.addView(loadingView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(COLOR_BG);

        View header = createHeaderBar(customUrl);
        container.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, -2));
        container.addView(rootLayout, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        setContentView(container);

        if (customUrl != null && !customUrl.isEmpty()) {
            connectToCustomService();
        } else {
            controller.addListener(this);
            checkServerState(controller.getState());
        }
    }

    private void applyTheme(String url) {
        if (web != null && isLocalServiceUrl(url) && WebTheme.appliesTo(url)) {
            web.evaluateJavascript(WebTheme.script(this), null);
            String picker = WebFolderPicker.script(this);
            if (picker != null) web.evaluateJavascript(picker, null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The switch in Settings may have changed while this page was open
        if (web != null) applyTheme(web.getUrl());
    }

    private boolean isLocalOrLanHost(String host) {
        if (host == null || host.isEmpty()) return true;
        if ("127.0.0.1".equals(host) || "localhost".equals(host)) return true;

        try {
            InetAddress addr = InetAddress.getByName(host);
            return addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress();
        } catch (Exception ignored) {
            return false;
        }
    }

    private View createLoadingView() {
        webUi.setMessage("Starting " + (customTitle != null ? customTitle : "Pocketfin") + "...");
        return WebViews.loading(this, webUi);
    }

    private void connectToCustomService() {
        if (customUrl == null) return;
        loadingView.setVisibility(View.VISIBLE);
        web.setVisibility(View.GONE);
        webUi.setMessage("Connecting to " + (customTitle != null ? customTitle : "service") + "...");

        loaded = true;
        loadingView.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        web.loadUrl(customUrl);
    }

    private void checkServerState(JellyfinController.State state) {
        if (customUrl != null && !customUrl.isEmpty()) return;
        if (state == JellyfinController.State.RUNNING) {
            runOnUiThread(() -> {
                if (!loaded) {
                    loaded = true;
                    loadingView.setVisibility(View.GONE);
                    web.setVisibility(View.VISIBLE);
                    web.loadUrl("http://127.0.0.1:8096/web/");
                }
            });
        } else {
            runOnUiThread(() -> {
                if (loaded) {
                    loaded = false;
                    web.setVisibility(View.GONE);
                    loadingView.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private View createHeaderBar(String initialUrl) {
        return WebViews.header(this, () -> {
            if (web != null && web.canGoBack()) {
                web.goBack();
            } else {
                finish();
            }
        }, () -> {
            if (web != null) web.reload();
        }, () -> {
            try {
                String target = (web != null && web.getUrl() != null && !web.getUrl().isEmpty())
                        ? web.getUrl()
                        : (initialUrl != null ? initialUrl : "http://127.0.0.1:8096/web/");
                Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target));
                startActivity(i);
            } catch (Exception ignored) {}
        }, this::finish);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Match the strip behind the status bar to the bar above the page
        View content = findViewById(android.R.id.content);
        if (content != null) content.setBackgroundColor(Color.parseColor("#101526"));
    }

    /**
     * Back is claimed only while there is a full-screen video or an earlier page to return to.
     * Otherwise Android closes this screen and can show the predictive back preview.
     */
    private final OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            handleBack();
        }
    };

    private void updateBackCallback() {
        backCallback.setEnabled(customView != null || (web != null && web.canGoBack()));
    }

    private void handleBack() {
        if (customView != null) {
            if (customViewCallback != null) {
                customViewCallback.onCustomViewHidden();
                customViewCallback = null;
            }
            if (rootLayout != null) {
                rootLayout.removeView(customView);
            }
            customView = null;
            if (web != null) web.setVisibility(View.VISIBLE);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            updateBackCallback();
        } else if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            finish();
        }
    }

    @Override 
    public void onServerChanged(JellyfinController.State state) {
        if (customUrl != null && !customUrl.isEmpty()) return;
        checkServerState(state);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().flush();
        }
    }

    @Override
    protected void onDestroy() {
        isDestroyed = true;
        handler.removeCallbacksAndMessages(null);
        controller.removeListener(this);
        if (web != null) {
            web.loadUrl("about:blank");
            web.stopLoading();
            web.setWebChromeClient(null);
            web.setWebViewClient(null);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    public class FishbowlWebBridge {
        @android.webkit.JavascriptInterface
        public void notifyPasswordChanged(String username, String password) {
            if (password == null || password.trim().isEmpty()) return;
            // The page calls this on the web view's own thread, where the page address cannot be read
            handler.post(() -> {
                String currentUrl = (web != null) ? web.getUrl() : null;
                if (!isLocalServiceUrl(currentUrl)) {
                    Log.w(TAG, "Rejected unauthorized FishbowlWebBridge call from origin: " + currentUrl);
                    return;
                }
                WebPasswordCapture.remember(JellyfinWebActivity.this, username, password);
            });
        }
    }

    private boolean isLocalServiceUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        try {
            android.net.Uri uri = android.net.Uri.parse(url);
            String host = uri.getHost();
            int port = uri.getPort();
            if (host == null) return false;
            boolean isLocal = "127.0.0.1".equals(host) || "localhost".equals(host) || isLocalOrLanHost(host);
            boolean isAllowedPort = (port == 8096 || port == 7878 || port == 8989 || port == 9696
                    || port == 9091 || port == 5055 || port == 6767 || port == 8686 || port == 9117);
            return isLocal && isAllowedPort;
        } catch (Throwable t) {
            return false;
        }
    }

}
