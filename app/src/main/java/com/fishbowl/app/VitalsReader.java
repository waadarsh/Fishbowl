package com.fishbowl.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.TrafficStats;
import android.os.BatteryManager;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.system.Os;
import android.system.OsConstants;

import com.fishbowl.app.ui.VitalCard;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The numbers behind the Vitals cards on the Home screen: battery, temperature, memory, storage,
 * network, the server's own processor use, and the video transcodes that are running.
 *
 * Android does not let an app read the whole phone's processor use, so the CPU card shows the
 * server's own. Transcodes are found by looking at the app's own FFmpeg processes, so no Jellyfin
 * login is needed. Direct play does not start FFmpeg, so it is not counted there; the Network card
 * shows it as traffic.
 *
 * Call {@link #sample} from a background thread, and only while the Home screen is visible.
 */
final class VitalsReader {

    private static final String SERVER_HOST = "libdotnethost.so";
    private static final String TRANSCODE_DIR = "/transcodes/";
    /** Network ring is full at about 100 Mbit/s. */
    private static final double NETWORK_FULL_BYTES_PER_SECOND = 12_500_000d;

    private final Context context;
    private java.util.Map<Integer, Long> lastProcessTicks;
    private long lastTicksAtMs;
    private long lastRx = -1;
    private long lastTx = -1;
    private long lastNetAtMs;

    VitalsReader(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Reads everything once and returns the cards in display order. */
    List<VitalCard> sample(File mediaDir, boolean chipSwitchOn) {
        long now = SystemClock.elapsedRealtime();
        List<VitalCard> cards = new ArrayList<>();
        cards.addAll(battery());
        cards.add(cpu(now));
        cards.add(memory());
        cards.add(storage(mediaDir));
        cards.add(network(now));
        int[] t = transcodes();
        cards.add(streams(t[0]));
        cards.add(videoChip(t[0], t[1], chipSwitchOn));
        return cards;
    }

    private List<VitalCard> battery() {
        Intent b = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        List<VitalCard> out = new ArrayList<>();
        if (b == null) {
            out.add(batteryCard(-1, 0));
            out.add(temperatureCard(Integer.MIN_VALUE));
            return out;
        }
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
        int percent = level < 0 || scale <= 0 ? -1 : Math.round(level * 100f / scale);
        out.add(batteryCard(percent, status));
        out.add(temperatureCard(b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE)));
        return out;
    }

    private VitalCard cpu(long now) {
        int cores = Runtime.getRuntime().availableProcessors();
        // The server, plus the FFmpeg and ffprobe programs it starts: that is where a transcode's work is done.
        java.util.Map<Integer, Long> ticksNow = new java.util.HashMap<>();
        boolean serverRunning = false;
        File[] entries = new File("/proc").listFiles();
        if (entries != null) {
            for (File entry : entries) {
                if (!isNumber(entry.getName())) continue;
                String cmd = read(new File(entry, "cmdline"));
                if (cmd == null) continue;
                boolean server = isServer(cmd);
                if (!server && !isFfmpegProgram(cmd)) continue;
                long ticks = cpuTicks(read(new File(entry, "stat")));
                if (ticks < 0) continue;
                ticksNow.put(Integer.parseInt(entry.getName()), ticks);
                serverRunning |= server;
            }
        }
        if (!serverRunning) {
            lastProcessTicks = null;
            return cpuCard(-1);
        }
        double percent = -2; // first reading: nothing to compare with yet
        if (lastProcessTicks != null) {
            percent = cpuPercent(busyTicks(lastProcessTicks, ticksNow), now - lastTicksAtMs, clockTicksPerSecond(), cores);
            if (percent < 0) percent = -2;
        }
        lastProcessTicks = ticksNow;
        lastTicksAtMs = now;
        return cpuCard(percent);
    }

    private VitalCard memory() {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (am == null) return memoryCard(-1, -1);
        am.getMemoryInfo(info);
        return memoryCard(info.availMem, info.totalMem);
    }

    private VitalCard storage(File dir) {
        File target = dir;
        while (target != null && !target.exists()) target = target.getParentFile();
        if (target == null) target = android.os.Environment.getExternalStorageDirectory();
        try {
            StatFs fs = new StatFs(target.getAbsolutePath());
            return storageCard(fs.getAvailableBytes(), fs.getTotalBytes());
        } catch (IllegalArgumentException e) {
            return storageCard(-1, -1);
        }
    }

    private VitalCard network(long now) {
        int uid = Process.myUid();
        long rx = TrafficStats.getUidRxBytes(uid);
        long tx = TrafficStats.getUidTxBytes(uid);
        if (rx == TrafficStats.UNSUPPORTED || tx == TrafficStats.UNSUPPORTED) return networkCard(-1, -1);
        double down = -1;
        double up = -1;
        if (lastRx >= 0 && now > lastNetAtMs) {
            double seconds = (now - lastNetAtMs) / 1000d;
            down = Math.max(0, rx - lastRx) / seconds;
            up = Math.max(0, tx - lastTx) / seconds;
        }
        lastRx = rx;
        lastTx = tx;
        lastNetAtMs = now;
        return networkCard(down, up);
    }

    /** {transcodes, how many of them use the video chip} */
    private int[] transcodes() {
        int total = 0;
        int chip = 0;
        File[] entries = new File("/proc").listFiles();
        if (entries == null) return new int[] {0, 0};
        for (File entry : entries) {
            if (!isNumber(entry.getName())) continue;
            String cmd = read(new File(entry, "cmdline"));
            if (cmd == null || !isTranscode(cmd)) continue;
            total++;
            if (usesChip(cmd)) chip++;
        }
        return new int[] {total, chip};
    }

    private int serverPid() {
        File[] entries = new File("/proc").listFiles();
        if (entries == null) return -1;
        for (File entry : entries) {
            if (!isNumber(entry.getName())) continue;
            String cmd = read(new File(entry, "cmdline"));
            if (cmd != null && isServer(cmd)) return Integer.parseInt(entry.getName());
        }
        return -1;
    }

    private static long clockTicksPerSecond() {
        try {
            long t = Os.sysconf(OsConstants._SC_CLK_TCK);
            return t > 0 ? t : 100;
        } catch (Throwable e) {
            return 100;
        }
    }

    private static String read(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[4096];
            int n = in.read(buffer);
            return n <= 0 ? "" : new String(buffer, 0, n, StandardCharsets.UTF_8);
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    // ---- Pure helpers (unit tested) ----

    static boolean isNumber(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    /** The first argument of a /proc/PID/cmdline text, where arguments are separated by NUL. */
    static String firstArgument(String cmdline) {
        int end = cmdline.indexOf('\0');
        return end < 0 ? cmdline : cmdline.substring(0, end);
    }

    static boolean isServer(String cmdline) {
        return firstArgument(cmdline).endsWith(SERVER_HOST);
    }

    /** An FFmpeg that writes into Jellyfin's transcode folder. A wrapper shell script does not count twice. */
    static boolean isTranscode(String cmdline) {
        String first = firstArgument(cmdline);
        String name = first.substring(first.lastIndexOf('/') + 1);
        if (name.equals("sh") || name.equals("bash") || name.equals("dash") || name.equals("mksh")) return false;
        return name.contains("ffmpeg") && cmdline.contains(TRANSCODE_DIR);
    }

    static boolean usesChip(String cmdline) {
        return cmdline.contains("_mediacodec");
    }

    /** utime plus stime, in clock ticks, from the text of /proc/PID/stat. -1 when it cannot be read. */
    static long cpuTicks(String stat) {
        if (stat == null) return -1;
        int close = stat.lastIndexOf(')');
        if (close < 0) return -1;
        String[] rest = stat.substring(close + 1).trim().split("\\s+");
        // rest[0] is field 3 (state), so utime (field 14) is rest[11] and stime (field 15) is rest[12].
        if (rest.length < 13) return -1;
        try {
            return Long.parseLong(rest[11]) + Long.parseLong(rest[12]);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** An FFmpeg or ffprobe program, not a shell script that starts one. */
    static boolean isFfmpegProgram(String cmdline) {
        String first = firstArgument(cmdline);
        String name = first.substring(first.lastIndexOf('/') + 1);
        return name.contains("ffmpeg") || name.contains("ffprobe");
    }

    /**
     * Ticks used between two readings by a changing set of processes. A process that was not there
     * before counts in full, since it started after the last reading; one that has ended is not counted.
     */
    static long busyTicks(java.util.Map<Integer, Long> before, java.util.Map<Integer, Long> after) {
        long total = 0;
        for (java.util.Map.Entry<Integer, Long> e : after.entrySet()) {
            Long old = before.get(e.getKey());
            long delta = e.getValue() - (old == null ? 0 : old);
            if (delta > 0) total += delta;
        }
        return total;
    }

    /** Share of the whole processor (all cores) used by {@code busyTicks} over the time, 0 to 100. */
    static double cpuPercent(long busyTicks, long elapsedMs, long ticksPerSecond, int cores) {
        if (elapsedMs <= 0 || ticksPerSecond <= 0 || cores <= 0 || busyTicks < 0) return -1;
        double busySeconds = busyTicks / (double) ticksPerSecond;
        double percent = busySeconds / (elapsedMs / 1000d * cores) * 100d;
        return Math.max(0, Math.min(100, percent));
    }

    static String bytes(long value) {
        double v = value;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unit = 0;
        while (v >= 1000 && unit < units.length - 1) {
            v /= 1000;
            unit++;
        }
        if (unit == 0) return String.format(Locale.US, "%d B", value);
        return String.format(Locale.US, v >= 100 ? "%.0f %s" : "%.1f %s", v, units[unit]);
    }

    static String rate(double bytesPerSecond) {
        return bytes(Math.round(bytesPerSecond)) + "/s";
    }

    private static float fraction(double part, double whole) {
        if (whole <= 0) return 0f;
        return (float) Math.max(0, Math.min(1, part / whole));
    }

    static VitalCard batteryCard(int percent, int status) {
        if (percent < 0) return new VitalCard("battery", "Battery", "—", "Unknown", null);
        String sub;
        if (status == BatteryManager.BATTERY_STATUS_CHARGING) sub = "Charging";
        else if (status == BatteryManager.BATTERY_STATUS_FULL) sub = "Full";
        else sub = "On battery";
        return new VitalCard("battery", "Battery", percent + "%", sub, percent / 100f);
    }

    /** tenths is the battery's own unit, tenths of a degree Celsius. */
    static VitalCard temperatureCard(int tenths) {
        if (tenths == Integer.MIN_VALUE) return new VitalCard("temperature", "Temp", "—", "Battery", null);
        double c = tenths / 10d;
        // The ring runs from a cool 20 degrees to a hot 50.
        return new VitalCard("temperature", "Temp", String.format(Locale.US, "%.1f °C", c), "Battery",
                fraction(c - 20, 30));
    }

    static VitalCard cpuCard(double percent) {
        String sub = "Server + FFmpeg";
        if (percent == -1) return new VitalCard("cpu", "CPU", "—", "Server not running", null);
        if (percent < 0) return new VitalCard("cpu", "CPU", "…", "Measuring", null);
        return new VitalCard("cpu", "CPU", Math.round(percent) + "%", sub, (float) (percent / 100d));
    }

    static VitalCard memoryCard(long free, long total) {
        if (total <= 0 || free < 0) return new VitalCard("memory", "Memory", "—", "Unknown", null);
        return new VitalCard("memory", "Memory", bytes(free), "free of " + bytes(total),
                fraction(total - free, total));
    }

    static VitalCard storageCard(long free, long total) {
        if (total <= 0 || free < 0) return new VitalCard("storage", "Storage", "—", "Unknown", null);
        return new VitalCard("storage", "Storage", bytes(free), "free of " + bytes(total),
                fraction(total - free, total));
    }

    static VitalCard networkCard(double down, double up) {
        if (down < 0 || up < 0) return new VitalCard("network", "Network", "…", "Measuring", null);
        return new VitalCard("network", "Network", "↓ " + rate(down), "↑ " + rate(up),
                fraction(down + up, NETWORK_FULL_BYTES_PER_SECOND));
    }

    static VitalCard streams(int transcodes) {
        if (transcodes == 0) return new VitalCard("streams", "Transcoding", "0", "None running", 0f);
        return new VitalCard("streams", "Transcoding", String.valueOf(transcodes),
                transcodes == 1 ? "video converting" : "videos converting", fraction(transcodes, 4));
    }

    static VitalCard videoChip(int transcodes, int onChip, boolean switchOn) {
        if (transcodes == 0) {
            return new VitalCard("chip", "Video chip", switchOn ? "Ready" : "Off", "No transcode now", null);
        }
        if (onChip == transcodes) return new VitalCard("chip", "Video chip", "In use", "Hardware", 1f);
        if (onChip == 0) return new VitalCard("chip", "Video chip", "Not used", "Software", 0f);
        return new VitalCard("chip", "Video chip", onChip + " of " + transcodes, "Rest in software",
                fraction(onChip, transcodes));
    }
}
