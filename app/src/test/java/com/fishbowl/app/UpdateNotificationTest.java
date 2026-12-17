package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

public class UpdateNotificationTest {

    @Test
    public void cancellingStopsTheCopy() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(UpdateManager.copyUnlessCancelled(
                new ByteArrayInputStream(new byte[20_000]), out, () -> false, copied -> {}));
        assertEquals(20_000, out.size());

        out.reset();
        AtomicBoolean cancelled = new AtomicBoolean();
        assertFalse(UpdateManager.copyUnlessCancelled(
                new ByteArrayInputStream(new byte[20_000]), out, cancelled::get, copied -> cancelled.set(true)));
        assertEquals(8192, out.size());
    }

    @Test
    public void aDownloadedReleaseIsOfferedAgainAfterACheck() {
        // Even the version already installed, when it was fetched again
        assertEquals(UpdateManager.State.VERIFICATION_SUCCESSFUL, UpdateManager.stateAfterCheck(5, 5, 5));
        assertEquals(UpdateManager.State.VERIFICATION_SUCCESSFUL, UpdateManager.stateAfterCheck(6, 5, 6));
        // A newer release than the one downloaded
        assertEquals(UpdateManager.State.UPDATE_AVAILABLE, UpdateManager.stateAfterCheck(7, 5, 6));
        assertEquals(UpdateManager.State.UP_TO_DATE, UpdateManager.stateAfterCheck(5, 5, -1));
    }

    @Test
    public void aDownloadStopsWaitingOnceSomethingIsInstalled() {
        assertTrue(UpdateManager.isStillWaiting(100, 100, 7, 7));
        assertFalse(UpdateManager.isStillWaiting(100, 100, 8, 7));
        assertFalse(UpdateManager.isStillWaiting(40, 100, 7, 7));
        assertFalse(UpdateManager.isStillWaiting(0, -1, 7, 7));
    }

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
