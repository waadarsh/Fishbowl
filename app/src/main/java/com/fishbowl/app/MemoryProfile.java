/*
 * The memory tiers and their limits are adapted from LowRamConfig.kt in FinBowl
 * (https://github.com/Suz41/FinBowl), copyright Sujal Achari and contributors, GPL-3.0.
 * Changed for Pocketfin in December 2026: rewritten in Java, the normal profile adds no limits,
 * no thread pool caps, and the transcoding values are put back when the limits are lifted.
 */
package com.fishbowl.app;

import android.app.ActivityManager;
import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How much memory Jellyfin may use. Takes effect the next time the server starts. */
public final class MemoryProfile {

    private static final String TAG = "MemoryProfile";
    private static final String PREFS = "fishbowl_settings";
    private static final String KEY = "memory_profile";

    /** Phones sold as 4 GB report a little less than 4096 MB. */
    private static final long SMALL_PHONE_MB = 3584;
    private static final long VERY_SMALL_PHONE_MB = 2048;

    public enum Mode {
        AUTO("auto"), ULTRA_LOW("ultra_low"), LOW("low"), BALANCED("balanced");

        public final String key;

        Mode(String key) {
            this.key = key;
        }

        public static Mode of(String key) {
            for (Mode mode : values()) {
                if (mode.key.equals(key)) return mode;
            }
            return AUTO;
        }
    }

    private MemoryProfile() {}

    /** The limits that apply: ULTRA_LOW, LOW or BALANCED (no limits). */
    static Mode effective(Mode mode, long totalMb) {
        if (mode != Mode.AUTO) return mode;
        // An unreadable size gets no limits, the same as before this setting existed
        if (totalMb <= 0 || totalMb > SMALL_PHONE_MB) return Mode.BALANCED;
        return totalMb <= VERY_SMALL_PHONE_MB ? Mode.ULTRA_LOW : Mode.LOW;
    }

    static long heapLimitMb(Mode effective, long totalMb) {
        if (effective == Mode.ULTRA_LOW) return clamp(totalMb > 0 ? totalMb * 24 / 100 : 320, 224, 384);
        if (effective == Mode.LOW) return clamp(totalMb > 0 ? totalMb * 28 / 100 : 576, 384, 704);
        return 0;
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Settings for the .NET runtime. It reads these numbers as hexadecimal. Adds nothing for no limits. */
    static void addEnvironment(Map<String, String> env, Mode effective, long totalMb) {
        if (effective != Mode.ULTRA_LOW && effective != Mode.LOW) return;
        boolean ultra = effective == Mode.ULTRA_LOW;
        env.put("DOTNET_GCHeapHardLimit", Long.toHexString(heapLimitMb(effective, totalMb) * 1024 * 1024));
        env.put("DOTNET_GCHighMemPercent", ultra ? "32" : "3c"); // 50% or 60% of the phone's memory
        env.put("DOTNET_GCConserveMemory", ultra ? "9" : "6");
        env.put("DOTNET_DefaultStackSize", "100000"); // 1 MB
        env.put("COMPlus_DefaultStackSize", "100000");
    }

    private static Map<String, String> encodingValues(Mode effective) {
        Map<String, String> values = new LinkedHashMap<>();
        if (effective != Mode.ULTRA_LOW && effective != Mode.LOW) return values;
        boolean ultra = effective == Mode.ULTRA_LOW;
        values.put("EncodingThreadCount", "2");
        values.put("EnableThrottling", "true");
        values.put("ThrottleDelaySeconds", ultra ? "60" : "90");
        values.put("EnableSegmentDeletion", "true");
        values.put("SegmentKeepSeconds", ultra ? "180" : "240");
        values.put("MaxMuxingQueueSize", "1024");
        return values;
    }

    /**
     * Changes only the transcoding values a limited profile needs, and remembers what they were.
     * Lifting the limits puts them back, unless they were changed again in the meantime.
     */
    static void updateEncodingXml(File xmlFile, File memoFile, Mode effective) throws IOException {
        Map<String, String> wanted = encodingValues(effective);
        if (!xmlFile.isFile() || (wanted.isEmpty() && !memoFile.isFile())) return;

        String xml = readText(xmlFile);
        Properties memo = new Properties();
        if (memoFile.isFile()) {
            try (InputStream in = new FileInputStream(memoFile)) {
                memo.load(in);
            }
        }

        if (wanted.isEmpty()) {
            for (String name : memo.stringPropertyNames()) {
                if (!name.startsWith("set.")) continue;
                String tag = name.substring(4);
                if (memo.getProperty(name).equals(read(xml, tag))) {
                    xml = write(xml, tag, memo.getProperty("was." + tag));
                }
            }
            save(xmlFile, xml);
            if (!memoFile.delete()) Log.w(TAG, "Could not remove " + memoFile);
            return;
        }

        for (Map.Entry<String, String> entry : wanted.entrySet()) {
            String tag = entry.getKey();
            String current = read(xml, tag);
            // Keep the value from before any limit; a different one now was chosen by the person
            if (current == null) {
                if (!memo.containsKey("set." + tag)) memo.remove("was." + tag);
            } else if (!current.equals(memo.getProperty("set." + tag))) {
                memo.setProperty("was." + tag, current);
            }
            memo.setProperty("set." + tag, entry.getValue());
            xml = write(xml, tag, entry.getValue());
        }
        // The memo goes first, so the old values survive if writing the settings fails
        try (OutputStream out = new FileOutputStream(memoFile)) {
            memo.store(out, "Transcoding values from before the memory profile");
        }
        save(xmlFile, xml);
    }

    private static Pattern element(String tag) {
        return Pattern.compile("<" + tag + ">([^<]*)</" + tag + ">");
    }

    private static String read(String xml, String tag) {
        Matcher matcher = element(tag).matcher(xml);
        return matcher.find() ? matcher.group(1) : null;
    }

    /** A null value removes the element. */
    private static String write(String xml, String tag, String value) {
        if (value == null) {
            return xml.replaceAll("[ \\t]*<" + tag + ">[^<]*</" + tag + ">\\r?\\n?", "");
        }
        String element = "<" + tag + ">" + value + "</" + tag + ">";
        Matcher matcher = element(tag).matcher(xml);
        if (matcher.find()) return matcher.replaceFirst(Matcher.quoteReplacement(element));
        return xml.replace("</EncodingOptions>", "  " + element + "\n</EncodingOptions>");
    }

    private static String readText(File file) throws IOException {
        try (InputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeText(File file, String text) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void save(File file, String text) throws IOException {
        File temp = new File(file.getPath() + ".tmp");
        writeText(temp, text);
        if (!temp.renameTo(file)) {
            writeText(file, text);
            if (!temp.delete()) Log.w(TAG, "Could not remove " + temp);
        }
    }

    public static Mode configured(Context context) {
        return Mode.of(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, Mode.AUTO.key));
    }

    public static void setConfigured(Context context, Mode mode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode.key).apply();
    }

    public static long totalMemoryMb(Context context) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return 0;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        return info.totalMem / (1024 * 1024);
    }

    /** One line saying what the current choice does on this phone. */
    public static String describe(Context context) {
        long totalMb = totalMemoryMb(context);
        Mode effective = effective(configured(context), totalMb);
        if (effective == Mode.BALANCED) return "No limits";
        String name = effective == Mode.ULTRA_LOW ? "Ultra-low" : "Low";
        return name + ": Jellyfin limited to " + heapLimitMb(effective, totalMb) + " MB";
    }

    /** Called as the server starts. */
    static void apply(Context context, Map<String, String> env) {
        if (context == null) return;
        long totalMb = totalMemoryMb(context);
        Mode effective = effective(configured(context), totalMb);
        addEnvironment(env, effective, totalMb);
        File xml = JellyfinEncodingConfig.getEncodingXmlFile();
        try {
            updateEncodingXml(xml, new File(xml.getPath() + ".memory"), effective);
        } catch (IOException e) {
            Log.w(TAG, "Could not update " + xml + ": " + e.getMessage());
        }
    }
}
