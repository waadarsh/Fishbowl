package com.fishbowl.app.importer;

import org.junit.Assert;
import org.junit.Test;

public class ChosenFileTest {

    @Test
    public void documentIdsLeadBackToTheFile() {
        Assert.assertEquals("/storage/emulated/0/Download/a.mkv",
                ImportPlanner.rawPath("raw:/storage/emulated/0/Download/a.mkv"));
        Assert.assertEquals("", ImportPlanner.rawPath("msf:12"));
        Assert.assertEquals(12, ImportPlanner.mediaId("msf:12"));
        Assert.assertEquals(7, ImportPlanner.mediaId("video:7"));
        Assert.assertEquals(-1, ImportPlanner.mediaId("primary:Download/a.mkv"));
        Assert.assertEquals(-1, ImportPlanner.mediaId(null));
    }
}
