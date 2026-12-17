package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

public class HevcOutputTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void followsTheSwitchAndLeavesOtherSettingsAlone() throws Exception {
        File xml = folder.newFile("encoding.xml");
        String before = "<EncodingOptions>\n  <Kept>yes</Kept>\n"
                + "  <AllowHevcEncoding>false</AllowHevcEncoding>\n</EncodingOptions>\n";
        Files.write(xml.toPath(), before.getBytes(StandardCharsets.UTF_8));

        VideoChip.applyHevcOutput(xml, true);
        assertEquals(before.replace(">false<", ">true<"), read(xml));
        VideoChip.applyHevcOutput(xml, false);
        assertEquals(before, read(xml));
    }

    @Test
    public void addsTheSettingWhereItIsMissingAndCreatesNoFile() throws Exception {
        File xml = folder.newFile("encoding.xml");
        Files.write(xml.toPath(), "<EncodingOptions>\n</EncodingOptions>\n".getBytes(StandardCharsets.UTF_8));
        VideoChip.applyHevcOutput(xml, true);
        assertTrue(read(xml).contains("<AllowHevcEncoding>true</AllowHevcEncoding>"));

        File missing = new File(folder.getRoot(), "none.xml");
        VideoChip.applyHevcOutput(missing, true);
        assertFalse(missing.exists());
    }

    @Test
    public void needsAnHevcEncoderOnTheChip() {
        assertTrue(VideoSupport.encodesHevc(VideoSupport.formats(Arrays.asList(
                new VideoSupport.Chip("video/hevc", true, 3, false)))));
        assertFalse(VideoSupport.encodesHevc(VideoSupport.formats(Arrays.asList(
                new VideoSupport.Chip("video/hevc", false, 3, false)))));
    }
}
