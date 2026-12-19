package com.fishbowl.app;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.Charset;

/**
 * Pocketfin's look for the Jellyfin pages in its own web view. It is added to the page on the phone,
 * and, from the server's start, in the server's Custom CSS (see BrandingCss) for other Jellyfin apps.
 */
public final class WebTheme {

    private static final String TAG = "WebTheme";
    private static final String PREFS = "web_theme";
    private static final String KEY_ON = "on";
    private static final String ASSET = "pocketfin-web.css";
    private static final String ELEMENT = "pocketfin-theme";

    private WebTheme() {}

    public static boolean isOn(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true);
    }

    public static void setOn(Context context, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply();
    }

    /** Only Jellyfin's own web pages, not other local services shown in the same web view. */
    static boolean appliesTo(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            return uri.getPort() == 8096 && uri.getPath() != null && uri.getPath().startsWith("/web");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Puts a string into a script as a literal. */
    static String literal(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c == '\n') out.append("\\n");
            else if (c < ' ' || c == ' ' || c == ' ') out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    /** Adds the style to the page, or takes it away when the theme is off. */
    static String script(boolean on, String css) {
        String remove = "var s=document.getElementById('" + ELEMENT + "');";
        if (!on) return "(function(){" + remove + "if(s)s.remove();})();";
        return "(function(){" + remove
                + "if(!s){s=document.createElement('style');s.id='" + ELEMENT + "';}"
                + "s.textContent=" + literal(css) + ";"
                + "(document.head||document.documentElement).appendChild(s);})();";
    }

    static String script(Context context) {
        String css = css(context);
        return css == null ? script(false, "") : script(true, css);
    }

    /** The theme's style sheet, or null when the theme is off or cannot be read. */
    static String css(Context context) {
        if (!isOn(context)) return null;
        try (InputStream in = context.getAssets().open(ASSET)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
            return new String(bytes.toByteArray(), Charset.forName("UTF-8"));
        } catch (IOException e) {
            Log.w(TAG, "Could not read the web theme: " + e.getMessage());
            return null;
        }
    }
}
