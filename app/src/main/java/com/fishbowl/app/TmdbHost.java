package com.fishbowl.app;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Chooses the address Jellyfin's TMDB plugin calls.
 *
 * Some networks silently drop api.themoviedb.org, so api.tmdb.org is used instead. The address is
 * the TmdbApiHost setting of the TMDb plugin, which the Jellyfin build in patches/jellyfin adds. A request that
 * hangs matters more than it looks: Jellyfin treats the resulting timeout as a cancelled scan and
 * never reads the episodes of the show. A name that fails at once is logged and skipped, and the
 * files are still listed from their names, so that is what we use when TMDB only hangs.
 */
final class TmdbHost {
    private static final String TAG = "TmdbHost";

    static final String ALTERNATE = "api.tmdb.org";
    static final String FAIL_FAST = "tmdb.invalid"; // RFC 2606: never resolves

    /** The TMDb plugin's settings, under the Jellyfin data directory. */
    private static final String PLUGIN_CONFIG = "plugins/configurations/Jellyfin.Plugin.Tmdb.xml";
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private TmdbHost() {}

    /** Call before Jellyfin starts, off the main thread. */
    static void apply(File dataDir) {
        File config = new File(dataDir, PLUGIN_CONFIG);
        String host = hangs(ALTERNATE) ? FAIL_FAST : ALTERNATE;
        try {
            if (setHost(config, host)) {
                Log.i(TAG, "Jellyfin TMDB address set to " + host);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not set the TMDB address: " + t.getMessage());
        }
    }

    /** True only when connecting times out; other failures are already fast. */
    private static boolean hangs(String host) {
        boolean timedOut = false;
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(address, 443), CONNECT_TIMEOUT_MS);
                    return false;
                } catch (SocketTimeoutException e) {
                    timedOut = true;
                } catch (IOException ignored) {
                    // refused or unreachable: try the next address
                }
                if (timedOut) break;
            }
        } catch (Exception e) {
            Log.d(TAG, "TMDB check skipped: " + e.getMessage());
        }
        return timedOut;
    }

    /**
     * Sets TmdbApiHost in the plugin's settings file, creating the file if the server has not yet.
     * Jellyfin fills every other setting with its default when it reads a file that lacks them.
     *
     * @return true if the file changed
     */
    static boolean setHost(File config, String host) throws IOException {
        String element = "<TmdbApiHost>" + host + "</TmdbApiHost>";
        String text;
        if (config.isFile()) {
            text = read(config);
            String changed;
            if (text.contains(element)) {
                return false;
            } else if (text.matches("(?s).*<TmdbApiHost\\s*/>.*")) {
                changed = text.replaceFirst("<TmdbApiHost\\s*/>", element);
            } else if (text.matches("(?s).*<TmdbApiHost>.*?</TmdbApiHost>.*")) {
                changed = text.replaceFirst("<TmdbApiHost>.*?</TmdbApiHost>", element);
            } else {
                // not there yet: add it as the first setting
                changed = text.replaceFirst("(<PluginConfiguration[^>]*>)", "$1\n  " + element);
            }
            if (changed.equals(text)) {
                Log.w(TAG, "No place for the TMDB address in " + config.getName());
                return false;
            }
            text = changed;
        } else {
            File folder = config.getParentFile();
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("Could not create " + folder);
            }
            text = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<PluginConfiguration xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
                    + " xmlns:xsd=\"http://www.w3.org/2001/XMLSchema\">\n  " + element
                    + "\n</PluginConfiguration>\n";
        }
        File tmp = new File(config.getParentFile(), "." + config.getName() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(config) && !(config.delete() && tmp.renameTo(config))) {
            throw new IOException("Could not replace " + config);
        }
        return true;
    }

    // java.nio.file needs API 26, and the app supports older versions
    private static String read(File file) throws IOException {
        byte[] data = new byte[(int) file.length()];
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(file))) {
            in.readFully(data);
        }
        return new String(data, StandardCharsets.UTF_8);
    }
}
