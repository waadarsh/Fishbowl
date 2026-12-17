package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class VideoSupportTest {

    @Test
    public void takesTheBestOfSeveralDecoders() {
        List<VideoSupport.Format> formats = VideoSupport.formats(Arrays.asList(
                new VideoSupport.Chip("video/hevc", false, 2, false),
                new VideoSupport.Chip("video/hevc", false, 3, true),
                new VideoSupport.Chip("video/hevc", true, 4, false),
                new VideoSupport.Chip("video/av01", false, 0, false)));

        assertEquals("HEVC", formats.get(1).getName());
        assertEquals("up to 4K, 10-bit", formats.get(1).getDecode());
        assertEquals("up to 8K", formats.get(1).getEncode());
        assertEquals("below 720p", formats.get(3).getDecode());
        assertNull(formats.get(3).getEncode());
        assertNull(formats.get(0).getDecode());
    }
}
