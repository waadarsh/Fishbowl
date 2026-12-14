package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class VideoChipTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final List<String> links = new ArrayList<>();

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static void write(File file, String text) throws IOException {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), bytes(text));
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private void deploy(File prefix, File system, VideoChip.AssetSource assets) {
        VideoChip.deploy(assets, prefix, system, (target, link) -> links.add(link.getName()));
    }

    private File bundle() throws IOException {
        File prefix = folder.newFolder("usr");
        write(new File(prefix, "opt/jellyfin/bin/ffmpeg"), "old ffmpeg");
        write(new File(prefix, "opt/jellyfin/lib/libavcodec.so.61.19.101"), "old codec");
        write(new File(prefix, "lib/libEGL.so"), "bundle");
        write(new File(prefix, "lib/libass.so"), "bundle");
        return prefix;
    }

    @Test
    public void putsTheLauncherInFrontOfTheNewBinaries() throws IOException {
        File prefix = bundle();
        File system = folder.newFolder("system");
        write(new File(system, "libEGL.so"), "system");

        deploy(prefix, system, path -> new ByteArrayInputStream(bytes("new " + path)));

        assertEquals("new videochip/ffmpeg-launcher.sh", read(new File(prefix, "opt/jellyfin/bin/ffmpeg")));
        assertEquals("new videochip/bin/ffmpeg", read(new File(prefix, "opt/jellyfin/bin/ffmpeg.bin")));
        assertEquals("new videochip/lib/libavcodec.so.61.19.101",
                read(new File(prefix, "opt/jellyfin/lib/libavcodec.so.61.19.101")));
        // only names Android also has are redirected to the system
        assertEquals(1, links.size());
        assertEquals("libEGL.so", links.get(0));
    }

    @Test
    public void keepsTheBundleWhenAFileCannotBeRead() throws IOException {
        File prefix = bundle();

        deploy(prefix, folder.newFolder("system"), path -> {
            if (path.endsWith("ffmpeg-launcher.sh")) throw new IOException("missing");
            return new ByteArrayInputStream(bytes("new " + path));
        });

        assertEquals("old ffmpeg", read(new File(prefix, "opt/jellyfin/bin/ffmpeg")));
        assertEquals("old codec", read(new File(prefix, "opt/jellyfin/lib/libavcodec.so.61.19.101")));
        assertFalse(new File(prefix, "opt/jellyfin/bin/ffmpeg.bin").exists());
    }

    @Test
    public void leavesADifferentFfmpegVersionAlone() throws IOException {
        File prefix = folder.newFolder("usr");
        write(new File(prefix, "opt/jellyfin/bin/ffmpeg"), "newer ffmpeg");
        write(new File(prefix, "opt/jellyfin/lib/libavcodec.so.62.1.0"), "newer codec");

        deploy(prefix, folder.newFolder("system"), path -> new ByteArrayInputStream(bytes("new " + path)));

        assertEquals("newer ffmpeg", read(new File(prefix, "opt/jellyfin/bin/ffmpeg")));
    }
}
