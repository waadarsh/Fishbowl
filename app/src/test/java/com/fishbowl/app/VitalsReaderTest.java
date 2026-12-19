package com.fishbowl.app;

import com.fishbowl.app.ui.VitalCard;

import org.junit.Assert;
import org.junit.Test;

public class VitalsReaderTest {

    @Test
    public void readsProcessorTicksFromProcStat() {
        // A real line from the phone: utime 893, stime 282.
        String stat = "8920 (libdotnethost.s) S 8749 3491 0 0 -1 1077936128 257297 215675 2382 1276 893 282 102 153 20 0 19 0";
        Assert.assertEquals(1175, VitalsReader.cpuTicks(stat));
        // A name with spaces and brackets must not move the fields.
        Assert.assertEquals(1175, VitalsReader.cpuTicks(
                "1 (a b) c) S 1 1 0 0 -1 0 0 0 0 0 893 282 0 0 20 0 1 0"));
        Assert.assertEquals(-1, VitalsReader.cpuTicks(null));
        Assert.assertEquals(-1, VitalsReader.cpuTicks("garbage"));
        Assert.assertEquals(-1, VitalsReader.cpuTicks("1 (x) S 1 2"));
    }

    @Test
    public void processorShareIsOfAllCores() {
        // 400 ticks at 100 per second is 4 busy seconds. Over 2 seconds on 8 cores that is 25 percent.
        Assert.assertEquals(25.0, VitalsReader.cpuPercent(400, 2000, 100, 8), 0.001);
        Assert.assertEquals(100.0, VitalsReader.cpuPercent(100000, 1000, 100, 4), 0.001);
        Assert.assertEquals(0.0, VitalsReader.cpuPercent(0, 2000, 100, 8), 0.001);
        Assert.assertTrue(VitalsReader.cpuPercent(10, 0, 100, 8) < 0);
        Assert.assertTrue(VitalsReader.cpuPercent(-1, 2000, 100, 8) < 0);
    }

    @Test
    public void countsWorkOfProcessesThatCameAndWent() {
        java.util.Map<Integer, Long> before = new java.util.HashMap<>();
        before.put(10, 1000L); // the server
        before.put(20, 500L);  // an FFmpeg that is about to end
        java.util.Map<Integer, Long> after = new java.util.HashMap<>();
        after.put(10, 1100L);  // 100 more ticks
        after.put(30, 250L);   // a new FFmpeg: all its 250 ticks are new
        // The one that ended (20) is not counted, and nothing goes negative.
        Assert.assertEquals(350, VitalsReader.busyTicks(before, after));
        after.put(10, 900L);   // a counter that went back counts as nothing
        Assert.assertEquals(250, VitalsReader.busyTicks(before, after));
    }

    @Test
    public void recognisesFfmpegPrograms() {
        Assert.assertTrue(VitalsReader.isFfmpegProgram("ffmpeg.bin\0-i\0x"));
        Assert.assertTrue(VitalsReader.isFfmpegProgram("/data/lib/libffprobe.so\0-v"));
        Assert.assertFalse(VitalsReader.isFfmpegProgram("/system/bin/sh\0/x/ffmpeg"));
        Assert.assertFalse(VitalsReader.isFfmpegProgram("/data/lib/libdotnethost.so\0x"));
    }

    @Test
    public void findsTheServerAndTheTranscodes() {
        String server = "/data/app/x/lib/arm64/libdotnethost.so\0/data/data/p/files/usr/lib/dotnet\0/data/data/p";
        Assert.assertTrue(VitalsReader.isServer(server));
        Assert.assertFalse(VitalsReader.isServer("/system/bin/sh\0libdotnethost.so"));

        String ffmpeg = "/data/app/x/lib/arm64/libffmpeg.so\0-i\0/m/a.mkv\0-f\0hls\0/c/transcodes/abc.m3u8";
        Assert.assertTrue(VitalsReader.isTranscode(ffmpeg));
        Assert.assertFalse(VitalsReader.isTranscode("/system/bin/sh\0/x/ffmpeg\0/c/transcodes/abc.m3u8"));
        Assert.assertFalse(VitalsReader.isTranscode("/data/libffmpeg.so\0-i\0/m/a.mkv\0-f\0null\0-"));
        Assert.assertFalse(VitalsReader.isTranscode("/data/libffprobe.so\0/c/transcodes/x"));

        Assert.assertTrue(VitalsReader.usesChip(ffmpeg.replace("-f\0hls", "-c:v\0h264_mediacodec\0-f\0hls")));
        Assert.assertFalse(VitalsReader.usesChip(ffmpeg));
    }

    @Test
    public void formatsSizesAndRates() {
        Assert.assertEquals("208 B", VitalsReader.bytes(208));
        Assert.assertEquals("1.5 KB", VitalsReader.bytes(1500));
        Assert.assertEquals("1.1 GB", VitalsReader.bytes(1_100_000_000L));
        Assert.assertEquals("128 GB", VitalsReader.bytes(128_000_000_000L));
        Assert.assertEquals("208 B/s", VitalsReader.rate(208.4));
        Assert.assertEquals("2.5 MB/s", VitalsReader.rate(2_500_000));
    }

    @Test
    public void batteryAndTemperature() {
        VitalCard charging = VitalsReader.batteryCard(80, 2); // BATTERY_STATUS_CHARGING
        Assert.assertEquals("80%", charging.getValue());
        Assert.assertEquals("Charging", charging.getSub());
        Assert.assertEquals(0.8f, charging.getProgress(), 0.001f);
        Assert.assertEquals("On battery", VitalsReader.batteryCard(40, 3).getSub());
        Assert.assertEquals("Full", VitalsReader.batteryCard(100, 5).getSub());
        Assert.assertNull(VitalsReader.batteryCard(-1, 1).getProgress());

        VitalCard warm = VitalsReader.temperatureCard(350);
        Assert.assertEquals("35.0 °C", warm.getValue());
        Assert.assertEquals(0.5f, warm.getProgress(), 0.001f);
        Assert.assertEquals(0f, VitalsReader.temperatureCard(100).getProgress(), 0.001f);
        Assert.assertEquals(1f, VitalsReader.temperatureCard(600).getProgress(), 0.001f);
        Assert.assertEquals("—", VitalsReader.temperatureCard(Integer.MIN_VALUE).getValue());
    }

    @Test
    public void memoryStorageAndNetwork() {
        VitalCard memory = VitalsReader.memoryCard(2_000_000_000L, 8_000_000_000L);
        Assert.assertEquals("2.0 GB", memory.getValue());
        Assert.assertEquals("free of 8.0 GB", memory.getSub());
        Assert.assertEquals(0.75f, memory.getProgress(), 0.001f); // the ring shows what is used

        VitalCard storage = VitalsReader.storageCard(60_000_000_000L, 240_000_000_000L);
        Assert.assertEquals("60.0 GB", storage.getValue());
        Assert.assertEquals(0.75f, storage.getProgress(), 0.001f);
        Assert.assertEquals("—", VitalsReader.storageCard(-1, -1).getValue());

        VitalCard net = VitalsReader.networkCard(208, 39);
        Assert.assertEquals("↓ 208 B/s", net.getValue());
        Assert.assertEquals("↑ 39 B/s", net.getSub());
        Assert.assertEquals("…", VitalsReader.networkCard(-1, -1).getValue());
        Assert.assertEquals(1f, VitalsReader.networkCard(20_000_000, 0).getProgress(), 0.001f);
    }

    @Test
    public void processorCardStates() {
        Assert.assertEquals("12%", VitalsReader.cpuCard(12.2).getValue());
        Assert.assertEquals("Server + FFmpeg", VitalsReader.cpuCard(12.2).getSub());
        Assert.assertEquals("Server not running", VitalsReader.cpuCard(-1).getSub());
        Assert.assertEquals("Measuring", VitalsReader.cpuCard(-2).getSub());
    }

    @Test
    public void transcodeAndChipCards() {
        Assert.assertEquals("0", VitalsReader.streams(0).getValue());
        Assert.assertEquals("video converting", VitalsReader.streams(1).getSub());
        Assert.assertEquals("2", VitalsReader.streams(2).getValue());

        Assert.assertEquals("Ready", VitalsReader.videoChip(0, 0, true).getValue());
        Assert.assertEquals("Off", VitalsReader.videoChip(0, 0, false).getValue());
        Assert.assertEquals("In use", VitalsReader.videoChip(2, 2, true).getValue());
        Assert.assertEquals("Not used", VitalsReader.videoChip(1, 0, false).getValue());
        Assert.assertEquals("1 of 2", VitalsReader.videoChip(2, 1, true).getValue());
    }
}
