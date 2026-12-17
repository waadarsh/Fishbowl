package com.fishbowl.app;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

/** Makes Jellyfin's folder window usable on a phone; see assets/pocketfin-picker.js. */
final class WebFolderPicker {

    private static final String ASSET = "pocketfin-picker.js";

    private WebFolderPicker() {}

    /** The script, or null if it cannot be read. */
    static String script(Context context) {
        try (InputStream in = context.getAssets().open(ASSET)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
            return call(new String(bytes.toByteArray(), Charset.forName("UTF-8")), MediaStorageManager.DEFAULT_MEDIA_ROOT);
        } catch (IOException e) {
            Log.w("WebFolderPicker", "Could not read the folder helper: " + e.getMessage());
            return null;
        }
    }

    static String call(String function, String mediaRoot) {
        StringBuilder folders = new StringBuilder();
        for (String[] folder : new String[][] {
                {"Movies", MediaStorageManager.SUB_MOVIES},
                {"TV", MediaStorageManager.SUB_TV},
                {"Music", MediaStorageManager.SUB_MUSIC}}) {
            if (folders.length() > 0) folders.append(',');
            folders.append('[').append(WebTheme.literal(folder[0])).append(',')
                    .append(WebTheme.literal(mediaRoot + "/" + folder[1])).append(']');
        }
        return function.trim() + "([" + folders + "]);";
    }
}
