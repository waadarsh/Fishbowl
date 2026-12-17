package com.fishbowl.app;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import com.termux.shared.termux.TermuxConstants;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Transcoding on the phone's video chip. Replaces the bundled jellyfin-ffmpeg with the same
 * version built with MediaCodec (tools/jellyfin-ffmpeg) and puts a launcher script in front of
 * it, which picks the chip or software encoder and falls back to software.
 */
public final class VideoChip {
    private static final String TAG = "VideoChip";
    private static final String ASSET_DIR = "videochip/";
    private static final String SWITCH_FILE = "opt/jellyfin/use-video-chip";

    /** Asset name and place under opt/jellyfin. The programs themselves are in the APK, see ServerPrograms. */
    static final String[][] FILES = {
            {"lib/libavutil.so.59.39.100", "lib/libavutil.so.59.39.100"},
            {"lib/libswresample.so.5.3.100", "lib/libswresample.so.5.3.100"},
            {"lib/libswscale.so.8.3.100", "lib/libswscale.so.8.3.100"},
            {"lib/libpostproc.so.58.3.100", "lib/libpostproc.so.58.3.100"},
            {"lib/libavcodec.so.61.19.101", "lib/libavcodec.so.61.19.101"},
            {"lib/libavformat.so.61.7.103", "lib/libavformat.so.61.7.103"},
            {"lib/libavfilter.so.10.5.100", "lib/libavfilter.so.10.5.100"},
            {"lib/libavdevice.so.61.3.100", "lib/libavdevice.so.61.3.100"},
    };

    interface AssetSource {
        InputStream open(String path) throws IOException;
    }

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
        deploy(context.getAssets()::open, TermuxConstants.TERMUX_PREFIX_DIR, new File("/system/lib64"),
                (target, link) -> Os.symlink(target, link.getAbsolutePath()));
    }

    /** Cheap when already done. Leaves a bundle with a different FFmpeg version alone. */
    static void deploy(AssetSource assets, File prefixDir, File systemLibDir, Linker linker) {
        File root = new File(prefixDir, "opt/jellyfin");
        if (!new File(root, "lib/libavcodec.so.61.19.101").exists()) return;

        // Write everything beside its target first, so a full disk cannot leave a half-done mix
        List<File> staged = new ArrayList<>();
        List<File> targets = new ArrayList<>();
        try {
            for (String[] file : FILES) {
                File target = new File(root, file[1]);
                byte[] wanted;
                try (InputStream in = assets.open(ASSET_DIR + file[0])) {
                    wanted = readFully(in);
                }
                if (target.exists() && target.length() == wanted.length) {
                    try (InputStream in = new FileInputStream(target)) {
                        if (Arrays.equals(wanted, readFully(in))) continue;
                    }
                }
                File tmp = new File(target.getParentFile(), "." + target.getName() + ".tmp");
                staged.add(tmp);
                targets.add(target);
                try (OutputStream out = new FileOutputStream(tmp)) {
                    out.write(wanted);
                }
                tmp.setReadable(true, false);
                tmp.setExecutable(true, false);
            }
            linkSystemLibraries(new File(prefixDir, "lib"), new File(root, "syslib"), systemLibDir, linker);
            for (int i = 0; i < staged.size(); i++) {
                File tmp = staged.get(i);
                File target = targets.get(i);
                if (!tmp.renameTo(target) && !(target.delete() && tmp.renameTo(target))) {
                    throw new IOException("Could not replace " + target);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Video chip transcoding not installed: " + e.getMessage());
        } finally {
            for (File tmp : staged) {
                if (tmp.exists()) tmp.delete();
            }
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

    private static byte[] readFully(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int r;
        while ((r = in.read(buf)) != -1) {
            out.write(buf, 0, r);
        }
        return out.toByteArray();
    }
}
