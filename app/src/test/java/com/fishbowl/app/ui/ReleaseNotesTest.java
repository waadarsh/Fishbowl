package com.fishbowl.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

public class ReleaseNotesTest {

    @Test
    public void dropsTheMarkdownMarks() {
        List<NoteLine> lines = UpdatePanelKt.releaseNoteLines(
                "Fifth beta.\r\n\r\n**Changes**\r\n- The `v1` tag\r\n");
        assertEquals(3, lines.size());
        assertEquals(new NoteLine("Fifth beta.", false, false), lines.get(0));
        assertEquals(new NoteLine("Changes", true, false), lines.get(1));
        assertEquals(new NoteLine("The v1 tag", false, true), lines.get(2));
    }
}
