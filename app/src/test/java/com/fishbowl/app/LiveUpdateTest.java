package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

public class LiveUpdateTest {

    @Test
    public void onlyAndroid16AndNewerAskForPromotion() {
        Assert.assertFalse(LiveUpdate.wanted(35, false, false));
        Assert.assertTrue(LiveUpdate.wanted(36, false, false));
        Assert.assertTrue(LiveUpdate.wanted(37, false, false));
    }

    @Test
    public void errorsAndSwipedAwayNotificationsAreNotPromoted() {
        Assert.assertFalse(LiveUpdate.wanted(37, true, false));
        Assert.assertFalse(LiveUpdate.wanted(37, false, true));
    }

    @Test
    public void onlySamsungIsMarkedAsLimited() {
        Assert.assertTrue(LiveUpdate.limitedByMaker("samsung"));
        Assert.assertTrue(LiveUpdate.limitedByMaker("Samsung"));
        Assert.assertFalse(LiveUpdate.limitedByMaker("Google"));
        Assert.assertFalse(LiveUpdate.limitedByMaker(null));
    }

    @Test
    public void theChipTextIsShort() {
        Assert.assertEquals("Online", LiveUpdate.chipText(false, true, 0));
        Assert.assertEquals("45%", LiveUpdate.chipText(true, false, 45));
        Assert.assertEquals("100%", LiveUpdate.chipText(true, false, 140));
        Assert.assertEquals("Wait", LiveUpdate.chipText(false, false, 0));
        for (String text : new String[] {
                LiveUpdate.chipText(false, true, 0), LiveUpdate.chipText(true, false, 100),
                LiveUpdate.chipText(false, false, 0)}) {
            Assert.assertTrue(text, text.length() < 7);
        }
    }
}
