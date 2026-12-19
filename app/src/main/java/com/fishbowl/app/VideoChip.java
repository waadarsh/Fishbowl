package com.fishbowl.app;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.IOException;

/**
 * Transcoding on the phone's video chip. The bundled jellyfin-ffmpeg is built with MediaCodec
 * (.github/workflows/ffmpeg-build.yml on the ci/runtime-build branch), and a launcher script in
 * front of it picks the chip or software encoder and falls back to software.
 */
public final class VideoChip {
    private static final String TAG = "VideoChip";
    static final String SWITCH_FILE = "opt/jellyfin/use-video-chip";

    interface Linker {
        void link(String target, File link) throws Exception;
    }

    private VideoChip() {}

    /**
     * Lets Jellyfin send HEVC to players that take it, only while the chip makes it: HEVC on the
     * processor is very heavy. Jellyfin reads the file as it starts.
     */
    static void applyHevcOutput(File encodingXml, boolean allowed) throws IOException {
        if (!encodingXml.isFile()) return;
        String xml = MemoryProfile.readText(encodingXml);
        String wanted = String.valueOf(allowed);
        if (wanted.equals(MemoryProfile.read(xml, "AllowHevcEncoding"))) return;
        MemoryProfile.save(encodingXml, MemoryProfile.write(xml, "AllowHevcEncoding", wanted));
    }

    public static boolean isSwitchedOn() {
        return new File(TermuxConstants.TERMUX_PREFIX_DIR, SWITCH_FILE).exists();
    }

    /** The launcher reads this file at the start of every transcode, so no restart is needed. */
    public static boolean setSwitchedOn(boolean on) {
        File flag = new File(TermuxConstants.TERMUX_PREFIX_DIR, SWITCH_FILE);
        try {
            if (on) return flag.exists() || flag.createNewFile();
            return !flag.exists() || flag.delete();
        } catch (IOException e) {
            Log.w(TAG, "Could not change " + flag + ": " + e.getMessage());
            return false;
        }
    }

    public static void deploy(Context context) {
        if (context == null) return;
        deploy(TermuxConstants.TERMUX_PREFIX_DIR, new File("/system/lib64"),
                (target, link) -> Os.symlink(target, link.getAbsolutePath()));
    }

    /** Cheap when already done. */
    static void deploy(File prefixDir, File systemLibDir, Linker linker) {
        File root = new File(prefixDir, "opt/jellyfin");
        if (!new File(root, "lib").isDirectory()) return; // bundle not unpacked yet
        try {
            linkSystemLibraries(new File(prefixDir, "lib"), new File(root, "syslib"), systemLibDir, linker);
        } catch (Exception e) {
            Log.w(TAG, "Video chip transcoding not set up: " + e.getMessage());
        }
    }

    /**
     * The MediaCodec libraries need Android's own libEGL, libcrypto and so on. The bundle has
     * libraries of the same names that are found first, so the launcher lists these links ahead.
     */
    private static void linkSystemLibraries(File bundleLibDir, File linkDir, File systemLibDir, Linker linker)
            throws Exception {
        if (!linkDir.isDirectory() && !linkDir.mkdirs()) throw new IOException("Could not create " + linkDir);
        String[] names = bundleLibDir.list();
        if (names == null) return;
        for (String name : names) {
            File system = new File(systemLibDir, name);
            if (!name.endsWith(".so") || !system.exists()) continue;
            File link = new File(linkDir, name);
            link.delete();
            linker.link(system.getAbsolutePath(), link);
        }
    }
}
