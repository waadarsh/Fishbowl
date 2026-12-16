package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public class TranscodingDiagnosticsTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    /** Stands in for FFmpeg: prints many lines, then exits with a code or keeps printing for ever. */
    public static class FakeFfmpeg {
        public static void main(String[] args) throws Exception {
            for (int i = 0; i < 2000; i++) System.out.println("decode error " + i);
            System.out.println("last line");
            System.out.flush();
            if (args[0].equals("hang")) {
                while (true) {
                    System.out.println("last line");
                    Thread.sleep(5);
                }
            }
            System.exit(Integer.parseInt(args[0]));
        }
    }

    private static List<String> fake(String behaviour) {
        String java = new File(System.getProperty("java.home"), "bin/java").getAbsolutePath();
        // Only the test classes: the whole test classpath is too long for a Windows command line
        String classes;
        try {
            classes = new File(FakeFfmpeg.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
        } catch (java.net.URISyntaxException e) {
            throw new AssertionError(e);
        }
        return Arrays.asList(java, "-cp", classes,
                FakeFfmpeg.class.getName(), behaviour);
    }

    private static TranscodingDiagnostics.Run ended(boolean timedOut, int exitCode, String output) {
        return new TranscodingDiagnostics.Run(timedOut, exitCode, output, 1000);
    }

    @Test(timeout = 30000)
    public void stopsAProcessThatNeverFinishesAndKeepsOnlyTheEndOfItsOutput() throws Exception {
        TranscodingDiagnostics.Run run = TranscodingDiagnostics.runLimited(fake("hang"), null, 4000);

        assertTrue(run.timedOut);
        assertFalse(run.succeeded());
        assertTrue(run.tail.length() <= 4096);
        assertTrue(run.tail.contains("last line"));
        assertFalse(run.tail.contains("decode error 0\n"));
        assertTrue(run.durationMs < 10000);
    }

    @Test(timeout = 30000)
    public void reportsTheExitCodeOfAFailedRun() throws Exception {
        TranscodingDiagnostics.Run run = TranscodingDiagnostics.runLimited(fake("3"), null, 20000);

        assertFalse(run.timedOut);
        assertEquals(3, run.exitCode);
        String message = TranscodingDiagnostics.describeFailure(run);
        assertTrue(message.startsWith("FFmpeg failed with exit code 3."));
        assertTrue(message.endsWith("last line"));
    }

    @Test
    public void onlyBlamesTheBuildWhenFfmpegSaysSo() {
        assertTrue(TranscodingDiagnostics.describeFailure(ended(false, 1, "Unknown decoder 'hevc_mediacodec'"))
                .startsWith("This FFmpeg build cannot use the video chip."));

        String timedOut = TranscodingDiagnostics.describeFailure(ended(true, -1, "Failed to dequeue output buffer"));
        assertTrue(timedOut.startsWith("FFmpeg did not finish within 20 seconds"));
        assertFalse(timedOut.contains("build"));
    }

    @Test
    public void namesTheChipAsTheEngineOnlyWhileTheSwitchIsOn() {
        assertTrue(TranscodingDiagnostics.activeEngine(true, true).startsWith("Video chip"));
        assertTrue(TranscodingDiagnostics.activeEngine(true, false).startsWith("Software"));
        assertEquals("Software", TranscodingDiagnostics.activeEngine(false, true));
    }

    @Test
    public void listsOnlyTheHardwareMethodsNotTheVersionBanner() {
        String output = "ffmpeg version 7.1.4\n  configuration: --enable-vaapi\n"
                + "Hardware acceleration methods:\nmediacodec\nopencl\n\n";

        assertEquals(Arrays.asList("mediacodec", "opencl"), TranscodingDiagnostics.parseHwaccels(output));
        assertTrue(TranscodingDiagnostics.parseHwaccels("ffmpeg version 7.1.4\n").isEmpty());
    }

    @Test
    public void readsSpeedAndAverageFrameRate() {
        TranscodingDiagnostics.TranscodeTestResult result = new TranscodingDiagnostics.TranscodeTestResult();

        TranscodingDiagnostics.readProgress(ended(false, 0,
                "frame=   19 fps=0.0 speed= 1.2x\rframe=   60 fps=0.0 Lsize=N/A speed=2.26x    \n"), result);

        assertEquals("2.26x", result.speed);
        assertEquals("60", result.fps);
    }

    @Test
    public void makesTheTestClipInTheFormatVideoChipsDecode() {
        List<String> command = TranscodingDiagnostics.testClipCommand("ffmpeg", "out.mkv");

        assertEquals("yuv420p", command.get(command.indexOf("-pix_fmt") + 1));
    }

    @Test
    public void benchmarksTheBinaryBehindTheVideoChipLauncher() throws Exception {
        File prefix = folder.newFolder("usr");
        File bin = new File(prefix, "opt/jellyfin/bin");
        assertTrue(bin.mkdirs());
        File launcher = new File(bin, "ffmpeg");
        assertTrue(launcher.createNewFile() && launcher.setExecutable(true));
        assertEquals(launcher, TranscodingDiagnostics.benchmarkBinary(prefix));

        File real = new File(bin, "ffmpeg.bin");
        assertTrue(real.createNewFile() && real.setExecutable(true));
        assertEquals(real, TranscodingDiagnostics.benchmarkBinary(prefix));
    }
}
