package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs the FFmpeg launcher script with stand-ins for FFmpeg and FFprobe. */
public class VideoChipLauncherTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static void write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        file.setExecutable(true);
    }

    /** The arguments the real FFmpeg was finally started with, for a source in this format. */
    private String transcode(String format) throws Exception {
        File root = folder.newFolder(format);
        File bin = new File(root, "bin");
        assertTrue(bin.mkdirs());
        File launcher = new File("src/main/programs/libffmpegsh.so");
        Files.copy(launcher.toPath(), new File(bin, "ffmpeg").toPath());
        write(new File(bin, "ffprobe"), "#!/bin/sh\necho " + format + ",24/1\n");
        write(new File(bin, "ffmpeg.bin"), "#!/bin/sh\necho \"$*\" >> \"${0%/*}/calls\"\n");
        write(new File(root, "use-video-chip"), "");

        // Android will not run the bundle's own helpers, such as head, from the app's storage
        File broken = new File(root, "broken");
        assertTrue(broken.mkdirs());
        write(new File(broken, "head"), "#!/bin/sh\necho 'head: Permission denied' >&2\nexit 126\n");

        ProcessBuilder run = new ProcessBuilder("sh", bin.getPath().replace('\\', '/') + "/ffmpeg",
                "-i", "in.mkv", "-codec:v:0", "libx264", "out.ts");
        run.redirectErrorStream(true);
        String path = "PATH";
        for (String name : run.environment().keySet()) {
            if (name.equalsIgnoreCase(path)) path = name;
        }
        run.environment().put(path, broken.getAbsolutePath() + File.pathSeparator + run.environment().get(path));
        Process process;
        try {
            process = run.start();
        } catch (IOException noShell) {
            Assume.assumeNoException(noShell);
            return "";
        }
        assertTrue(process.waitFor(30, TimeUnit.SECONDS));
        assertEquals(0, process.exitValue());
        List<String> calls = Files.readAllLines(new File(bin, "calls").toPath(), StandardCharsets.UTF_8);
        return calls.get(calls.size() - 1);
    }

    @Test
    public void decodesOnTheChipWhereItCan() throws Exception {
        for (String format : new String[]{"h264", "hevc", "vp9", "av1"}) {
            String last = transcode(format);
            assertTrue(last, last.contains("-c:v " + format + "_mediacodec -i in.mkv"));
            assertTrue(last, last.contains("h264_mediacodec"));
        }
    }

    @Test
    public void leavesOtherFormatsToTheProcessorToDecode() throws Exception {
        String last = transcode("mpeg2video");
        assertTrue(last, last.startsWith("-i in.mkv"));
        assertTrue(last, last.contains("h264_mediacodec"));
    }
}
