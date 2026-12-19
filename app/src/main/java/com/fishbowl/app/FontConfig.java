package com.fishbowl.app;

import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

/**
 * Tells fontconfig, which draws burned-in subtitles through libass, where its settings and cache are.
 *
 * The bundled library looks in Termux's folder, which this app cannot reach: it printed "Cannot load
 * default config file" on every transcode with burned-in subtitles and could not keep a cache. It reads
 * the FONTCONFIG_FILE, FONTCONFIG_PATH and XDG_CACHE_HOME settings first, so no rebuild is needed.
 */
final class FontConfig {
    private static final String TAG = "FontConfig";

    static final String SYSTEM_FONTS = "/system/fonts";

    private FontConfig() {}

    /** Writes the configuration if it changed and adds the settings to the server's environment. */
    static void apply(File prefixDir, Map<String, String> env) {
        File etcDir = new File(prefixDir, "etc/fonts");
        File cacheRoot = new File(prefixDir, "var/cache");
        File file = new File(etcDir, "fonts.conf");
        try {
            write(file, configuration(prefixDir, cacheRoot));
        } catch (IOException e) {
            Log.w(TAG, "Could not write " + file + ": " + e.getMessage());
            return;
        }
        File cache = new File(cacheRoot, "fontconfig");
        if (!cache.isDirectory() && !cache.mkdirs()) Log.w(TAG, "Could not create " + cache);
        env.put("FONTCONFIG_FILE", file.getAbsolutePath());
        env.put("FONTCONFIG_PATH", etcDir.getAbsolutePath());
        env.put("XDG_CACHE_HOME", cacheRoot.getAbsolutePath());
    }

    static String configuration(File prefixDir, File cacheRoot) {
        File bundled = new File(prefixDir, "share/fonts");
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\"?>\n")
                .append("<!DOCTYPE fontconfig SYSTEM \"urn:fontconfig:fonts.dtd\">\n")
                .append("<fontconfig>\n")
                .append("  <dir>").append(SYSTEM_FONTS).append("</dir>\n");
        if (bundled.isDirectory()) xml.append("  <dir>").append(escape(bundled.getAbsolutePath())).append("</dir>\n");
        xml.append("  <cachedir>").append(escape(new File(cacheRoot, "fontconfig").getAbsolutePath())).append("</cachedir>\n")
                .append("</fontconfig>\n");
        return xml.toString();
    }

    private static void write(File file, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        File dir = file.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create " + dir);
        if (file.isFile() && file.length() == bytes.length
                && java.util.Arrays.equals(Files.readAllBytes(file.toPath()), bytes)) {
            return;
        }
        Files.write(file.toPath(), bytes);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;");
    }
}
