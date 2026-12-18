package com.fishbowl.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

public class PurgeRuntimeTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static File file(File root, String path) throws Exception {
        File file = new File(root, path);
        file.getParentFile().mkdirs();
        assertTrue(file.createNewFile());
        return file;
    }

    @Test
    public void keepsTheVideoChipSwitchAndNothingElse() throws Exception {
        File prefix = folder.newFolder("usr");
        File kept = file(prefix, VideoChip.SWITCH_FILE);
        File beside = file(prefix, "opt/jellyfin/bin/ffmpeg");
        File elsewhere = file(prefix, "lib/dotnet/dotnet");

        JellyfinBootstrapper.purgeRuntime(prefix);

        assertTrue(kept.isFile());
        assertFalse(beside.getParentFile().exists());
        assertFalse(elsewhere.getParentFile().getParentFile().exists());
    }

    @Test
    public void removesEverythingWhenTheSwitchIsOff() throws Exception {
        File prefix = folder.newFolder("usr");
        file(prefix, "opt/jellyfin/bin/ffmpeg");

        JellyfinBootstrapper.purgeRuntime(prefix);

        assertFalse(prefix.exists());
    }
}
