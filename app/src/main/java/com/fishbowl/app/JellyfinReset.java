package com.fishbowl.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Takes Jellyfin back to its first-run state: its database, settings and cache, and the automatic
 * copies of the database. Media files, backups the user exported and the server runtime are kept.
 */
final class JellyfinReset {

    private static final String PREFS = "jellyfin_reset";
    private static final String KEY_PENDING = "pending";

    private JellyfinReset() {}

    /**
     * Set from a reset until Jellyfin has made a new database. While it is set, a missing database
     * is not restored from a backup, which would bring the old account back.
     */
    static boolean isPending(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PENDING, false);
    }

    @SuppressLint("ApplySharedPref")
    static void setPending(Context context, boolean pending) {
        // commit, not apply: it has to be on disk before anything is deleted
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PENDING, pending).commit();
    }

    /** Deletes Jellyfin's data. Returns false if something could not be removed. */
    static boolean wipe(File home, File mediaRoot, File backupDir, File downloadsBackupDir) {
        boolean gone = true;
        for (String folder : new String[] {".local/share/jellyfin", ".config/jellyfin", ".cache/jellyfin"}) {
            gone &= delete(new File(home, folder));
        }
        gone &= deleteStartingWith(new File(mediaRoot, "data"), "jellyfin.db");
        gone &= deleteStartingWith(new File(mediaRoot, "Backups"), "auto_jellyfin_backup");
        gone &= deleteStartingWith(backupDir, "auto_jellyfin_backup");
        gone &= deleteStartingWith(downloadsBackupDir, "auto_jellyfin_backup");
        return gone;
    }

    private static boolean deleteStartingWith(File folder, String prefix) {
        File[] files = folder == null ? null : folder.listFiles((dir, name) -> name.startsWith(prefix));
        boolean gone = true;
        if (files != null) {
            for (File file : files) gone &= delete(file);
        }
        return gone;
    }

    /** Recursive delete that removes a link itself and never what it points to. */
    static boolean delete(File file) {
        if (!isLink(file)) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) delete(child);
            }
        }
        return file.delete() || !file.exists();
    }

    @SuppressLint("NewApi") // guarded below; 0 is the plain JVM of the unit tests
    private static boolean isLink(File file) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O || Build.VERSION.SDK_INT == 0) {
            return Files.isSymbolicLink(file.toPath());
        }
        try { // Android 7: a link is a path that resolves somewhere else
            File parent = file.getAbsoluteFile().getParentFile();
            File here = parent == null ? file.getAbsoluteFile() : new File(parent.getCanonicalFile(), file.getName());
            return !here.getCanonicalFile().equals(here);
        } catch (IOException e) {
            return true; // when unsure, do not walk into it
        }
    }
}
