package com.fishbowl.app;

import android.media.MediaCodecInfo;
import android.media.MediaCodecInfo.CodecProfileLevel;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/** What the phone's video chip says it can decode and encode, for the Settings card. */
public final class VideoSupport {
    private static final String TAG = "VideoSupport";

    private static final String[][] CODECS = {
            {"H.264", MediaFormat.MIMETYPE_VIDEO_AVC},
            {"HEVC", MediaFormat.MIMETYPE_VIDEO_HEVC},
            {"VP9", MediaFormat.MIMETYPE_VIDEO_VP9},
            {"AV1", MediaFormat.MIMETYPE_VIDEO_AV1},
    };

    private static final int[][] SIZES = {{1280, 720}, {1920, 1080}, {3840, 2160}, {7680, 4320}};
    private static final String[] SIZE_NAMES = {"below 720p", "720p", "1080p", "4K", "8K"};

    /** One decoder or encoder on the chip, for one format. */
    static final class Chip {
        final String mime;
        final boolean encoder;
        /** How many of {@link #SIZES} it reaches. */
        final int size;
        final boolean tenBit;

        Chip(String mime, boolean encoder, int size, boolean tenBit) {
            this.mime = mime;
            this.encoder = encoder;
            this.size = size;
            this.tenBit = tenBit;
        }
    }

    /** A line of the card. */
    public static final class Format {
        private final String name;
        private final String decode;
        private final String encode;

        Format(String name, String decode, String encode) {
            this.name = name;
            this.decode = decode;
            this.encode = encode;
        }

        public String getName() { return name; }
        /** "up to 4K, 10-bit", or null where the chip cannot. */
        public String getDecode() { return decode; }
        public String getEncode() { return encode; }
    }

    private VideoSupport() {}

    /** Whether the chip lists an HEVC encoder; without one, HEVC would be made on the processor. */
    static boolean encodesHevc(List<Format> formats) {
        for (Format format : formats) {
            if ("HEVC".equals(format.name)) return format.encode != null;
        }
        return false;
    }

    public static List<Format> read() {
        List<Chip> chips = new ArrayList<>();
        try {
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (!info.isHardwareAccelerated()) continue;
                for (String mime : info.getSupportedTypes()) {
                    for (String[] codec : CODECS) {
                        if (codec[1].equalsIgnoreCase(mime)) chips.add(describe(info, codec[1], mime));
                    }
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not read the codec list: " + e.getMessage());
            return new ArrayList<>();
        }
        return formats(chips);
    }

    private static Chip describe(MediaCodecInfo info, String known, String mime) {
        MediaCodecInfo.CodecCapabilities capabilities = info.getCapabilitiesForType(mime);
        MediaCodecInfo.VideoCapabilities video = capabilities.getVideoCapabilities();
        int size = 0;
        for (int[] wanted : SIZES) {
            if (video != null && video.getSupportedWidths().contains(wanted[0])
                    && video.getSupportedHeightsFor(wanted[0]).getUpper() >= wanted[1]) {
                size++;
            }
        }
        boolean tenBit = false;
        for (CodecProfileLevel level : capabilities.profileLevels) {
            if (isTenBit(known, level.profile)) tenBit = true;
        }
        return new Chip(known, info.isEncoder(), size, tenBit);
    }

    static boolean isTenBit(String mime, int profile) {
        switch (mime) {
            case MediaFormat.MIMETYPE_VIDEO_AVC:
                return profile == CodecProfileLevel.AVCProfileHigh10;
            case MediaFormat.MIMETYPE_VIDEO_HEVC:
                return profile == CodecProfileLevel.HEVCProfileMain10
                        || profile == CodecProfileLevel.HEVCProfileMain10HDR10
                        || profile == CodecProfileLevel.HEVCProfileMain10HDR10Plus;
            case MediaFormat.MIMETYPE_VIDEO_VP9:
                return profile == CodecProfileLevel.VP9Profile2
                        || profile == CodecProfileLevel.VP9Profile2HDR
                        || profile == CodecProfileLevel.VP9Profile2HDR10Plus;
            case MediaFormat.MIMETYPE_VIDEO_AV1:
                return profile == CodecProfileLevel.AV1ProfileMain10
                        || profile == CodecProfileLevel.AV1ProfileMain10HDR10
                        || profile == CodecProfileLevel.AV1ProfileMain10HDR10Plus;
            default:
                return false;
        }
    }

    /** One line a format, taking the best of the chip's decoders and of its encoders. */
    static List<Format> formats(List<Chip> chips) {
        List<Format> formats = new ArrayList<>();
        for (String[] codec : CODECS) {
            formats.add(new Format(codec[0], best(chips, codec[1], false), best(chips, codec[1], true)));
        }
        return formats;
    }

    private static String best(List<Chip> chips, String mime, boolean encoder) {
        int size = -1;
        boolean tenBit = false;
        for (Chip chip : chips) {
            if (chip.encoder != encoder || !chip.mime.equals(mime)) continue;
            size = Math.max(size, chip.size);
            tenBit |= chip.tenBit;
        }
        if (size < 0) return null;
        return (size == 0 ? SIZE_NAMES[0] : "up to " + SIZE_NAMES[size]) + (tenBit ? ", 10-bit" : "");
    }
}
