package com.fishbowl.app;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Android only lets an app targeting 29 or higher start programs that came inside its APK. The
 * programs the server needs are packaged as lib*.so, which Android unpacks into the native library
 * folder, and are linked from the places the bundle expects them.
 */
public final class ServerPrograms {
    private static final String TAG = "ServerPrograms";

    /** Place under $PREFIX and the packaged file behind it. */
    static final String[][] LINKS = {
            {"opt/jellyfin/bin/ffmpeg.bin", "libffmpeg.so"},
            {"opt/jellyfin/bin/ffprobe.bin", "libffprobe.so"},
            {"opt/jellyfin/bin/ffmpeg", "libffmpegsh.so"},     // video chip launcher script
            {"opt/jellyfin/bin/ffprobe", "libffprobesh.so"},
    };

    private ServerPrograms() {}

    /** The native library folder moves with every app update, so this runs before every start. */
    public static void link(Context context) {
        link(TermuxConstants.TERMUX_PREFIX_DIR, new File(context.getApplicationInfo().nativeLibraryDir),
                (target, link) -> Os.symlink(target, link.getAbsolutePath()));
    }

    static void link(File prefixDir, File nativeDir, VideoChip.Linker linker) {
        for (String[] entry : LINKS) {
            File link = new File(prefixDir, entry[0]);
            if (!link.getParentFile().isDirectory()) continue; // bundle not unpacked yet
            try {
                link.delete(); // also removes a link left by the previous install
                linker.link(new File(nativeDir, entry[1]).getAbsolutePath(), link);
            } catch (Exception e) {
                Log.w(TAG, "Could not link " + link + ": " + e.getMessage());
            }
        }
    }

    /** Ends a server of ours that outlived the app process. */
    public static void killLeftoverServer() {
        for (int pid : serverProcesses()) android.os.Process.killProcess(pid);
    }

    public static boolean hasServerProcess() {
        return !serverProcesses().isEmpty();
    }

    /** Android only shows us our own processes, so another app's server is never in this list. */
    private static List<Integer> serverProcesses() {
        List<Integer> found = new ArrayList<>();
        File[] processes = new File("/proc").listFiles();
        if (processes == null) return found;
        for (File process : processes) {
            try {
                int pid = Integer.parseInt(process.getName());
                if (pid == android.os.Process.myPid()) continue;
                byte[] buffer = new byte[4096];
                int length;
                try (java.io.FileInputStream in = new java.io.FileInputStream(new File(process, "cmdline"))) {
                    length = in.read(buffer);
                }
                if (new String(buffer, 0, Math.max(0, length)).contains("jellyfin.dll")) found.add(pid);
            } catch (Exception ignored) {
                // not a process folder, or it has already exited
            }
        }
        return found;
    }

    /** The command that runs a .NET program: our launcher, the runtime folder, the host library. */
    public static List<String> dotnet(Context context, File prefixDir, File program) {
        File root = new File(prefixDir, "lib/dotnet");
        return new ArrayList<>(Arrays.asList(
                new File(context.getApplicationInfo().nativeLibraryDir, "libdotnethost.so").getAbsolutePath(),
                root.getAbsolutePath(),
                new File(newestHost(new File(root, "host/fxr")), "libhostfxr.so").getAbsolutePath(),
                program.getAbsolutePath()));
    }

    static File newestHost(File fxrDir) {
        String[] versions = fxrDir.list();
        String newest = "";
        if (versions != null) {
            for (String version : versions) {
                if (newest.isEmpty() || compareVersions(version, newest) > 0) newest = version;
            }
        }
        return new File(fxrDir, newest);
    }

    private static int compareVersions(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int diff = number(x, i) - number(y, i);
            if (diff != 0) return diff;
        }
        return 0;
    }

    private static int number(String[] parts, int index) {
        if (index >= parts.length) return 0;
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
