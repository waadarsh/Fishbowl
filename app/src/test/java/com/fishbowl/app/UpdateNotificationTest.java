package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateNotificationTest {

    @Test
    public void percentStaysInRange() {
        assertEquals(0, UpdateService.percentOf(10, -1));
        assertEquals(50, UpdateService.percentOf(120_000_000L, 240_000_000L));
        assertEquals(100, UpdateService.percentOf(300, 200));
    }

    @Test
    public void anOpenAppKeepsADownloadOnScreen() {
        assertTrue(UpdateManager.keepsDownload(true, UpdateManager.State.DOWNLOADING, true));
        assertTrue(UpdateManager.keepsDownload(false, UpdateManager.State.VERIFICATION_SUCCESSFUL, false));
        assertTrue(UpdateManager.keepsDownload(false, UpdateManager.State.PERMISSION_REQUIRED, false));
        assertFalse(UpdateManager.keepsDownload(false, UpdateManager.State.VERIFICATION_SUCCESSFUL, true));
        assertFalse(UpdateManager.keepsDownload(false, UpdateManager.State.UPDATE_AVAILABLE, false));
    }
}
