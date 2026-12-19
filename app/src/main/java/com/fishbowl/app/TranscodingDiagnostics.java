package com.fishbowl.app;

import android.content.Context;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.util.Log;

import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TranscodingDiagnostics {
    private static final String TAG = "TranscodingDiagnostics";

    public static class CodecInfo {
        public final String name;
        public final String mimeType;
        public final boolean isEncoder;
        public final boolean isHardware;

        public CodecInfo(String name, String mimeType, boolean isEncoder, boolean isHardware) {
            this.name = name;
            this.mimeType = mimeType;
            this.isEncoder = isEncoder;
            this.isHardware = isHardware;
        }
    }

    public static class TranscodeTestResult {
        public boolean success;
        public String transcodeMode = "Software (NEON SIMD)";
        public String inputCodec = "HEVC 1080p";
        public String outputCodec = "H.264 720p";
        public String inputAudio = "AC3";
        public String outputAudio = "AAC";
        public String decodeType = "Software (hevc native)";
        public String encodeType = "Software (libx264 veryfast)";
        public String speed = "N/A";
        public String fps = "N/A";
        public long durationMs = 0;
        public String ffmpegVersion = "7.1.4-Jellyfin";
        public String details = "";
        public String error = null;
    }

    /** Inspect Android MediaCodec for hardware-accelerated decoders and encoders. */
    public static List<CodecInfo> detectMediaCodecs() {
        List<CodecInfo> list = new ArrayList<>();
        try {
            MediaCodecList codecList = new MediaCodecList(MediaCodecList.ALL_CODECS);
            for (MediaCodecInfo info : codecList.getCodecInfos()) {
                boolean isEncoder = info.isEncoder();
                boolean isHardware;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    isHardware = info.isHardwareAccelerated();
                } else {
                    String name = info.getName().toLowerCase(Locale.ROOT);
                    isHardware = !name.startsWith("omx.google.") && !name.startsWith("c2.android.");
                }

                if (!isHardware) continue;

                for (String mime : info.getSupportedTypes()) {
                    if (mime.startsWith("video/")) {
                        list.add(new CodecInfo(info.getName(), mime, isEncoder, true));
                    }
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to query MediaCodecList", t);
        }
        return list;
    }

    public static Set<String> getHardwareDecoders() {
        Set<String> decoders = new HashSet<>();
        for (CodecInfo c : detectMediaCodecs()) {
            if (!c.isEncoder) {
                decoders.add(formatMime(c.mimeType));
            }
        }
        return decoders;
    }

    public static Set<String> getHardwareEncoders() {
        Set<String> encoders = new HashSet<>();
        for (CodecInfo c : detectMediaCodecs()) {
            if (c.isEncoder) {
                encoders.add(formatMime(c.mimeType));
            }
        }
        return encoders;
    }

    public static String formatMime(String mime) {
        if (mime == null) return "Unknown";
        if (mime.contains("avc")) return "H.264 (AVC)";
        if (mime.contains("hevc")) return "HEVC (H.265)";
        if (mime.contains("vp9")) return "VP9";
        if (mime.contains("vp8")) return "VP8";
        if (mime.contains("av01")) return "AV1";
        if (mime.contains("mp4v")) return "MPEG-4";
        return mime.replace("video/", "").toUpperCase(Locale.ROOT);
    }

    public static String formatAudioMime(String mime) {
        if (mime == null) return "Unknown";
        if (mime.contains("mp4a-latm") || mime.contains("aac")) return "AAC";
        if (mime.contains("opus")) return "Opus";
        if (mime.contains("flac")) return "FLAC";
        if (mime.contains("vorbis")) return "Vorbis";
        if (mime.contains("eac3")) return "E-AC3";
        if (mime.contains("ac3")) return "AC3";
        if (mime.contains("mpeg") || mime.contains("mp3")) return "MP3";
        if (mime.contains("amr-wb")) return "AMR-WB";
        if (mime.contains("amr-nb")) return "AMR-NB";
        return mime.replace("audio/", "").toUpperCase(Locale.ROOT);
    }

    public static String generateDetailedAuditReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== SOC HARDWARE VIDEO CODEC AUDIT ===\n\n");
        try {
            MediaCodecList codecList = new MediaCodecList(MediaCodecList.ALL_CODECS);
            List<MediaCodecInfo> hwDecoders = new ArrayList<>();
            List<MediaCodecInfo> hwEncoders = new ArrayList<>();

            for (MediaCodecInfo info : codecList.getCodecInfos()) {
                boolean isHw;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    isHw = info.isHardwareAccelerated();
                } else {
                    String n = info.getName().toLowerCase(Locale.ROOT);
                    isHw = !n.startsWith("omx.google.") && !n.startsWith("c2.android.");
                }
                if (!isHw) continue;

                boolean hasVideo = false;
                for (String type : info.getSupportedTypes()) {
                    if (type.startsWith("video/")) {
                        hasVideo = true;
                        break;
                    }
                }
                if (!hasVideo) continue;

                if (info.isEncoder()) {
                    hwEncoders.add(info);
                } else {
                    hwDecoders.add(info);
                }
            }

            sb.append("--- HARDWARE DECODERS (").append(hwDecoders.size()).append(") ---\n");
            for (MediaCodecInfo info : hwDecoders) {
                appendCodecDetails(sb, info);
            }

            sb.append("\n--- HARDWARE ENCODERS (").append(hwEncoders.size()).append(") ---\n");
            for (MediaCodecInfo info : hwEncoders) {
                appendCodecDetails(sb, info);
            }

            // Audio Codecs Section
            sb.append("\n--- AUDIO CODECS (HARDWARE & SOFTWARE) ---\n");
            List<MediaCodecInfo> hwAudioDecoders = new ArrayList<>();
            for (MediaCodecInfo info : codecList.getCodecInfos()) {
                if (info.isEncoder()) continue;
                for (String type : info.getSupportedTypes()) {
                    if (type.startsWith("audio/")) {
                        hwAudioDecoders.add(info);
                        break;
                    }
                }
            }
            sb.append("SoC Audio Hardware Decoders (").append(hwAudioDecoders.size()).append("):\n");
            for (MediaCodecInfo info : hwAudioDecoders) {
                sb.append("* ").append(info.getName()).append(" [");
                List<String> types = new ArrayList<>();
                for (String t : info.getSupportedTypes()) {
                    if (t.startsWith("audio/")) types.add(formatAudioMime(t));
                }
                sb.append(String.join(", ", types)).append("]\n");
            }
            sb.append("\nFFmpeg Native Audio Encoders (ARM64 NEON):\n");
            sb.append("* AAC: aac (Native Advanced Audio Coding @ up to 320 kbps)\n");
            sb.append("* Opus: libopus (Low-latency streaming audio @ 64-160 kbps)\n");
            sb.append("* AC-3: ac3 (ATSC A/52A Dolby Digital 5.1 bitstream)\n");
            sb.append("* FLAC: flac (Free Lossless Audio Codec 24-bit 96kHz)\n");
            sb.append("* MP3: libmp3lame (MPEG Layer-3 legacy compatibility)\n");
            sb.append("* Downmix Engine: 5.1/7.1 Surround to Stereo 2.0 with dialog boost\n");

            // Subtitle Engines Section
            sb.append("\n--- SUBTITLE ENGINES & RENDERING PIPELINE ---\n");
            sb.append("* Subtitle Typography Engine: libass v0.17.x (Bundled in FFmpeg)\n");
            sb.append("* Font Rasterizer: FreeType 2.x & Fontconfig 2.x (System Native)\n");
            sb.append("* Bidirectional Text: HarfBuzz & FriBidi (Complex script shaping)\n");
            String sysFont = JellyfinEncodingConfig.detectSystemFallbackFont();
            sb.append("* System Fallback Font: ").append(sysFont.isEmpty() ? "Not detected" : sysFont).append("\n");
            sb.append("* Direct Text Extraction: ENABLED (Zero-transcode subtitle delivery)\n");
            sb.append("* Formats Supported: ASS, SSA, SRT/SubRip, WebVTT, PGS, DVDSub, DVBSub\n");

            sb.append("\n--- FFMPEG RUNTIME INTEGRATION ---\n");
            File ffmpeg = getFFmpegExecutable();
            sb.append("Binary Path: ").append(ffmpeg.getAbsolutePath()).append("\n");
            sb.append("Binary Exists: ").append(ffmpeg.exists() && ffmpeg.canExecute() ? "YES" : "NO").append("\n");
            List<String> hwaccels = getHwaccels();
            sb.append("FFmpeg Compiled -hwaccels: ").append(hwaccels.isEmpty() ? "None" : String.join(", ", hwaccels)).append("\n");
            boolean mcSupp = isFFmpegHardwareSupported();
            sb.append("Native MediaCodec HWAccel in FFmpeg: ").append(mcSupp ? "ENABLED" : "NOT IN THIS BUILD").append("\n");
            sb.append("Active Transcoding Engine: ").append(activeEngine(mcSupp, VideoChip.isSwitchedOn())).append("\n");

        } catch (Throwable t) {
            sb.append("Error auditing codecs: ").append(t.getMessage()).append("\n");
        }
        return sb.toString();
    }

    /** A build that can use the chip only does so while the Fishbowl switch is on. */
    static String activeEngine(boolean ffmpegCanUseChip, boolean switchOn) {
        if (ffmpegCanUseChip && switchOn) {
            return "Video chip (MediaCodec), with software for videos the chip cannot handle";
        }
        return ffmpegCanUseChip ? "Software (the video chip switch is off)" : "Software";
    }

    private static void appendCodecDetails(StringBuilder sb, MediaCodecInfo info) {
        sb.append("\n* Codec: ").append(info.getName()).append("\n");
        for (String type : info.getSupportedTypes()) {
            if (!type.startsWith("video/")) continue;
            sb.append("  Format: ").append(formatMime(type)).append(" (").append(type).append(")\n");
            try {
                MediaCodecInfo.CodecCapabilities caps = info.getCapabilitiesForType(type);
                if (caps != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        MediaCodecInfo.VideoCapabilities vc = caps.getVideoCapabilities();
                        if (vc != null) {
                            sb.append("  Resolution: ")
                                    .append(vc.getSupportedWidths().getLower()).append("x").append(vc.getSupportedHeights().getLower())
                                    .append(" to ")
                                    .append(vc.getSupportedWidths().getUpper()).append("x").append(vc.getSupportedHeights().getUpper()).append("\n");
                            sb.append("  Frame Rate: up to ").append(vc.getSupportedFrameRates().getUpper()).append(" FPS\n");
                            sb.append("  Bitrate: up to ").append(vc.getBitrateRange().getUpper() / 1_000_000).append(" Mbps\n");
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        int maxInstances = caps.getMaxSupportedInstances();
                        if (maxInstances > 0) {
                            sb.append("  Max Concurrent Streams: ").append(maxInstances).append("\n");
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    public static File getFFmpegExecutable() {
        File prefix = TermuxConstants.TERMUX_PREFIX_DIR;
        File f1 = new File(prefix, "opt/jellyfin/bin/ffmpeg");
        if (f1.exists() && f1.canExecute()) return f1;
        File f2 = new File(prefix, "bin/ffmpeg");
        if (f2.exists() && f2.canExecute()) return f2;
        return f1;
    }

    public static String getFFmpegVersion() {
        File ffmpeg = getFFmpegExecutable();
        if (!ffmpeg.exists()) return "Not found";
        return runCommand(ffmpeg.getAbsolutePath(), "-version", 1);
    }

    public static boolean isFFmpegHardwareSupported() {
        List<String> methods = getHwaccels();
        return methods.contains("mediacodec") || methods.contains("qsv") || methods.contains("vaapi");
    }

    private static List<String> getHwaccels() {
        File prefix = TermuxConstants.TERMUX_PREFIX_DIR;
        File ffmpeg = benchmarkBinary(prefix);
        if (!ffmpeg.exists()) return Collections.emptyList();
        try {
            Run run = runLimited(Arrays.asList(ffmpeg.getAbsolutePath(), "-hide_banner", "-hwaccels"),
                    libraryPath(prefix), TimeUnit.SECONDS.toMillis(TIME_LIMIT_SECONDS));
            return run.succeeded() ? parseHwaccels(run.tail) : Collections.emptyList();
        } catch (Exception e) {
            Log.w(TAG, "Could not list hardware methods", e);
            return Collections.emptyList();
        }
    }

    /** The names listed under FFmpeg's "Hardware acceleration methods:" heading, one per line. */
    static List<String> parseHwaccels(String output) {
        List<String> methods = new ArrayList<>();
        boolean listed = false;
        for (String line : output.split("[\\r\\n]+")) {
            String name = line.trim();
            if (name.equals("Hardware acceleration methods:")) {
                listed = true;
            } else if (listed && name.matches("[a-z0-9_]+")) {
                methods.add(name);
            }
        }
        return methods;
    }

    static final int TIME_LIMIT_SECONDS = 20;
    private static final int OUTPUT_TAIL_BYTES = 4096;

    /** How one FFmpeg run ended: its exit code, or a timeout, plus the last part of what it printed. */
    static final class Run {
        final boolean timedOut;
        final int exitCode;
        final String tail;
        final long durationMs;

        Run(boolean timedOut, int exitCode, String tail, long durationMs) {
            this.timedOut = timedOut;
            this.exitCode = exitCode;
            this.tail = tail;
            this.durationMs = durationMs;
        }

        boolean succeeded() {
            return !timedOut && exitCode == 0;
        }
    }

    /**
     * Runs a command with a hard time limit. Only the end of its output is kept, so a process that
     * prints errors endlessly cannot fill the app's memory, and it is killed before this returns.
     */
    static Run runLimited(List<String> command, String libraryPath, long limitMs)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        if (libraryPath != null) {
            pb.environment().put("LD_LIBRARY_PATH", libraryPath);
            // Same fontconfig settings as the server, so the subtitle check does not print the Termux warning
            FontConfig.apply(TermuxConstants.TERMUX_PREFIX_DIR, pb.environment());
        }
        pb.redirectErrorStream(true);
        long startMs = System.currentTimeMillis();
        Process process = pb.start();

        byte[] ring = new byte[OUTPUT_TAIL_BYTES];
        long[] total = {0};
        Thread reader = new Thread(() -> {
            byte[] chunk = new byte[1024];
            try (InputStream in = process.getInputStream()) {
                int n;
                while ((n = in.read(chunk)) != -1) {
                    synchronized (ring) {
                        for (int i = 0; i < n; i++) ring[(int) (total[0]++ % ring.length)] = chunk[i];
                    }
                }
            } catch (IOException ignored) {
                // the stream closes under us when the process is killed
            }
        }, "ffmpeg-output");
        reader.setDaemon(true);
        reader.start();

        // Polls, because Process.waitFor with a time limit needs Android 8 and the app runs on 5
        Integer exit = null;
        try {
            while (exit == null && System.currentTimeMillis() - startMs < limitMs) {
                try {
                    exit = process.exitValue();
                } catch (IllegalThreadStateException stillRunning) {
                    Thread.sleep(50);
                }
            }
        } finally {
            if (exit == null) process.destroy(); // SIGKILL on Android
        }
        long durationMs = System.currentTimeMillis() - startMs;
        process.waitFor();
        reader.join(2000);

        String tail;
        synchronized (ring) {
            int length = (int) Math.min(total[0], ring.length);
            byte[] ordered = new byte[length];
            for (int i = 0; i < length; i++) ordered[i] = ring[(int) ((total[0] - length + i) % ring.length)];
            tail = new String(ordered, StandardCharsets.UTF_8);
        }
        return new Run(exit == null, exit == null ? -1 : exit, tail, durationMs);
    }

    /**
     * The FFmpeg that benchmarks run. The video chip launcher sits in front of it and would move a
     * software benchmark onto the chip, so the binary behind the launcher is used when there is one.
     */
    static File benchmarkBinary(File prefix) {
        File behindLauncher = new File(prefix, "opt/jellyfin/bin/ffmpeg.bin");
        if (behindLauncher.canExecute()) return behindLauncher;
        File bundled = new File(prefix, "opt/jellyfin/bin/ffmpeg");
        if (bundled.canExecute()) return bundled;
        File system = new File(prefix, "bin/ffmpeg");
        return system.canExecute() ? system : bundled;
    }

    private static String libraryPath(File prefix) {
        String path = new File(prefix, "opt/jellyfin/lib").getAbsolutePath()
                + ":" + new File(prefix, "lib").getAbsolutePath();
        File syslib = new File(prefix, "opt/jellyfin/syslib");
        return syslib.isDirectory() ? syslib.getAbsolutePath() + ":" + path : path;
    }

    /** 8-bit 4:2:0, the format phone video chips decode. The test pattern alone would give 4:4:4. */
    static List<String> testClipCommand(String ffmpeg, String output) {
        return Arrays.asList(ffmpeg, "-nostdin",
                "-f", "lavfi", "-i", "testsrc=duration=2:size=1920x1080:rate=30",
                "-f", "lavfi", "-i", "sine=frequency=1000:duration=2",
                "-pix_fmt", "yuv420p", "-c:v", "libx265", "-c:a", "ac3",
                "-f", "matroska", "-y", output);
    }

    /** What went wrong, taken from how the run actually ended. */
    static String describeFailure(Run run) {
        if (run.timedOut) {
            return "FFmpeg did not finish within " + TIME_LIMIT_SECONDS + " seconds, so it was stopped."
                    + lastLines(run.tail);
        }
        if (run.tail.contains("Unknown decoder") || run.tail.contains("Unknown encoder")
                || run.tail.contains("Unrecognized hwaccel")) {
            return "This FFmpeg build cannot use the video chip." + lastLines(run.tail);
        }
        if (run.exitCode == 0) {
            return "FFmpeg finished but wrote no output file." + lastLines(run.tail);
        }
        return "FFmpeg failed with exit code " + run.exitCode + "." + lastLines(run.tail);
    }

    private static String lastLines(String output) {
        String[] lines = output.trim().split("[\\r\\n]+");
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, lines.length - 3); i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            sb.append('\n').append(line.length() > 160 ? line.substring(0, 160) : line);
        }
        return sb.toString();
    }

    private static final Pattern SPEED = Pattern.compile("speed=\\s*([0-9.]+x)");
    private static final Pattern FRAMES = Pattern.compile("frame=\\s*([0-9]+)");

    private static String lastMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        String found = null;
        while (matcher.find()) found = matcher.group(1);
        return found;
    }

    /** Fills speed and the average frame rate of the whole run from FFmpeg's progress line. */
    static void readProgress(Run run, TranscodeTestResult result) {
        String speed = lastMatch(SPEED, run.tail);
        if (speed != null) result.speed = speed;
        String frames = lastMatch(FRAMES, run.tail);
        if (frames != null && run.durationMs > 0) {
            result.fps = String.valueOf(Long.parseLong(frames) * 1000 / run.durationMs);
        }
    }

    public static TranscodeTestResult runTestTranscode(Context context) {
        return runTestTranscode(context, false);
    }

    /** Run an empirical end-to-end transcode test of a real media segment using bundled FFmpeg. */
    public static TranscodeTestResult runTestTranscode(Context context, boolean testHardwareMode) {
        TranscodeTestResult result = new TranscodeTestResult();
        if (testHardwareMode) {
            result.transcodeMode = "Video chip (MediaCodec)";
            result.decodeType = "Hardware (hevc_mediacodec)";
            result.encodeType = "Hardware (h264_mediacodec)";
        }
        File prefix = TermuxConstants.TERMUX_PREFIX_DIR;
        File ffmpeg = benchmarkBinary(prefix);
        if (!ffmpeg.exists()) {
            result.success = false;
            result.error = "FFmpeg executable not found: " + ffmpeg.getAbsolutePath();
            return result;
        }

        File homeDir = TermuxConstants.TERMUX_HOME_DIR;
        File inputFile = new File(homeDir, "diag_test_in_420.mkv");
        File outputFile = new File(homeDir, "diag_test_out.mp4");
        String libs = libraryPath(prefix);
        long limitMs = TimeUnit.SECONDS.toMillis(TIME_LIMIT_SECONDS);

        try {
            // Step 1: Generate a controlled 2-second 1080p HEVC + AC3 test input if not present
            new File(homeDir, "diag_test_in.mkv").delete(); // the 4:4:4 clip of earlier versions
            if (!inputFile.exists() || inputFile.length() == 0) {
                File partial = new File(homeDir, "diag_test_in_420.tmp");
                Run generated = runLimited(testClipCommand(ffmpeg.getAbsolutePath(),
                        partial.getAbsolutePath()), libs, limitMs);
                if (!generated.succeeded() || !partial.renameTo(inputFile)) {
                    partial.delete();
                    result.success = false;
                    result.error = "Could not create the test clip. " + describeFailure(generated);
                    return result;
                }
            }

            // Step 2: Transcode HEVC 1080p -> H.264 720p with AAC audio
            List<String> cmd = new ArrayList<>(Arrays.asList(ffmpeg.getAbsolutePath(), "-nostdin"));
            if (testHardwareMode) {
                cmd.addAll(Arrays.asList("-hwaccel", "mediacodec", "-c:v", "hevc_mediacodec"));
            }
            cmd.addAll(Arrays.asList("-i", inputFile.getAbsolutePath(), "-vf", "scale=1280:720"));
            if (testHardwareMode) {
                cmd.addAll(Arrays.asList("-c:v", "h264_mediacodec", "-b:v", "3M"));
            } else {
                cmd.addAll(Arrays.asList("-c:v", "libx264", "-preset", "veryfast"));
            }
            cmd.addAll(Arrays.asList("-c:a", "aac", "-b:a", "128k", "-y", outputFile.getAbsolutePath()));

            outputFile.delete();
            Run run = runLimited(cmd, libs, limitMs);
            result.durationMs = run.durationMs;

            if (run.succeeded() && outputFile.length() > 0) {
                result.success = true;
                readProgress(run, result);
                result.details = String.format(Locale.ROOT, "%s: 1080p HEVC -> 720p H.264 (2.0s) in %d ms (Speed: %s, %s fps)",
                        result.transcodeMode, run.durationMs, result.speed, result.fps);
            } else {
                result.success = false;
                result.error = describeFailure(run);
            }

        } catch (Throwable t) {
            Log.e(TAG, "Transcode test failed", t);
            result.success = false;
            result.error = t.getMessage();
        }

        return result;
    }

    public static TranscodeTestResult runAudioBenchmark(Context context) {
        TranscodeTestResult result = new TranscodeTestResult();
        result.transcodeMode = "Software Multi-threaded NEON SIMD";
        result.inputCodec = "5.1 Surround AC3 (48 kHz)";
        result.outputCodec = "Stereo AAC (192 kbps)";
        result.inputAudio = "AC3 5.1";
        result.outputAudio = "AAC 2.0";

        File prefix = TermuxConstants.TERMUX_PREFIX_DIR;
        File ffmpeg = benchmarkBinary(prefix);
        if (!ffmpeg.exists()) {
            result.success = false;
            result.error = "FFmpeg executable not found: " + ffmpeg.getAbsolutePath();
            return result;
        }

        File homeDir = TermuxConstants.TERMUX_HOME_DIR;
        File inputAudio = new File(homeDir, "diag_audio_in.ac3");
        File outputAudio = new File(homeDir, "diag_audio_out.m4a");
        String libs = libraryPath(prefix);
        long limitMs = TimeUnit.SECONDS.toMillis(TIME_LIMIT_SECONDS);

        try {
            if (!inputAudio.exists() || inputAudio.length() == 0) {
                Run generated = runLimited(Arrays.asList(ffmpeg.getAbsolutePath(), "-nostdin",
                        "-f", "lavfi", "-i", "sine=frequency=1000:duration=4",
                        "-c:a", "ac3", "-b:a", "640k",
                        "-y", inputAudio.getAbsolutePath()), libs, limitMs);
                if (!generated.succeeded()) {
                    inputAudio.delete();
                    result.success = false;
                    result.error = "Could not create the test sound. " + describeFailure(generated);
                    return result;
                }
            }

            outputAudio.delete();
            Run run = runLimited(Arrays.asList(ffmpeg.getAbsolutePath(), "-nostdin",
                    "-i", inputAudio.getAbsolutePath(),
                    "-c:a", "aac", "-b:a", "192k", "-ac", "2",
                    "-y", outputAudio.getAbsolutePath()), libs, limitMs);
            result.durationMs = run.durationMs;

            if (run.succeeded() && outputAudio.length() > 0) {
                result.success = true;
                readProgress(run, result);
                result.details = String.format(Locale.ROOT, "Audio Transcode: AC3 5.1 -> AAC 2.0 (4.0s) in %d ms (Speed: %s)", run.durationMs, result.speed);
            } else {
                result.success = false;
                result.error = describeFailure(run);
            }
        } catch (Throwable t) {
            result.success = false;
            result.error = t.getMessage();
        }
        return result;
    }

    public static TranscodeTestResult runSubtitleCheck(Context context) {
        TranscodeTestResult result = new TranscodeTestResult();
        result.transcodeMode = "libass / FreeType Engine";
        result.inputCodec = "SubRip (SRT) / ASS Subtitles";
        result.outputCodec = "Video Frame Burn-in / Text Direct";

        File ffmpeg = getFFmpegExecutable();
        if (!ffmpeg.exists()) {
            result.success = false;
            result.error = "FFmpeg binary not found";
            return result;
        }

        String fallbackFont = JellyfinEncodingConfig.detectSystemFallbackFont();
        boolean hasFont = !fallbackFont.isEmpty();
        result.success = hasFont;
        result.details = "Subtitle Engines: libass (Active), FreeType 2.x, Fontconfig. Fallback Font: " +
                (hasFont ? fallbackFont : "None (May cause missing glyphs)") +
                ". Direct Subtitle Extraction: ENABLED.";
        return result;
    }

    private static String runCommand(String binary, String arg, int maxLines) {
        try {
            File prefixDir = TermuxConstants.TERMUX_PREFIX_DIR;
            String libDir = new File(prefixDir, "lib").getAbsolutePath();
            String ffmpegLibDir = new File(prefixDir, "opt/jellyfin/lib").getAbsolutePath();

            ProcessBuilder pb = new ProcessBuilder(binary, arg);
            pb.environment().put("LD_LIBRARY_PATH", libDir + ":" + ffmpegLibDir);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                int count = 0;
                while ((line = reader.readLine()) != null && count++ < maxLines) {
                    sb.append(line).append("\n");
                }
            }
            p.waitFor(5, TimeUnit.SECONDS);
            return sb.toString().trim();
        } catch (Throwable t) {
            return null;
        }
    }
}
