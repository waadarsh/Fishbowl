package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class JellyfinResetTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private File file(String path) throws IOException {
        File file = new File(folder.getRoot(), path);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), new byte[] {1});
        return file;
    }

    @Test
    public void jellyfinDataAndAutomaticCopiesGoButTheRestStays() throws IOException {
        File db = file("home/.local/share/jellyfin/data/jellyfin.db");
        File config = file("home/.config/jellyfin/system.xml");
        File cache = file("home/.cache/jellyfin/images/a");
        File mirror = file("media/data/jellyfin.db-wal");
        File auto = file("media/Backups/auto_jellyfin_backup.db");
        File oldAuto = file("downloads/auto_jellyfin_backup.db");

        File movie = file("media/Movies/film.mkv");
        File exported = file("media/Backups/fishbowl_backup_1.zip");
        File otherHome = file("home/.config/other/keep");

        File root = folder.getRoot();
        Assert.assertTrue(JellyfinReset.wipe(new File(root, "home"), new File(root, "media"),
                new File(root, "media/Backups"), new File(root, "downloads")));

        for (File gone : new File[] {db, config, cache, mirror, auto, oldAuto}) {
            Assert.assertFalse(gone.getPath(), gone.exists());
        }
        for (File kept : new File[] {movie, exported, otherHome}) {
            Assert.assertTrue(kept.getPath(), kept.exists());
        }
    }

    @Test
    public void aLinkIsRemovedWithoutTouchingWhatItPointsTo() throws IOException {
        File movie = file("media/Movies/film.mkv");
        File data = new File(folder.getRoot(), "data");
        Assert.assertTrue(data.mkdirs());
        File link = new File(data, "movies");
        try {
            Files.createSymbolicLink(link.toPath(), movie.getParentFile().toPath());
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            Assume.assumeNoException("this machine cannot make links", e);
        }
        Assert.assertTrue(JellyfinReset.delete(data));
        Assert.assertTrue(movie.exists());
        Assert.assertFalse(data.exists());
    }
}
