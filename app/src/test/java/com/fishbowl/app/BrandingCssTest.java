package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

public class BrandingCssTest {
    private static final String CSS = "a > b { color: red; } /* x & y */";

    @Test
    public void createsTheFileWhenThereIsNone() {
        String xml = BrandingCss.update(null, CSS);
        Assert.assertTrue(xml.contains("<CustomCss>"));
        Assert.assertTrue(xml.contains("a &gt; b"));
        Assert.assertTrue(xml.contains("&amp; y"));
        Assert.assertNull(BrandingCss.update(null, null));
    }

    @Test
    public void keepsTheOwnersCssAndRemovesOnlyOurBlock() {
        String base = "<?xml version=\"1.0\"?>\n<BrandingOptions>\n  <LoginDisclaimer>hi</LoginDisclaimer>\n"
                + "  <CustomCss>p &gt; q { top: 0 }</CustomCss>\n</BrandingOptions>\n";
        String on = BrandingCss.update(base, CSS);
        Assert.assertTrue(on.contains("p &gt; q { top: 0 }"));
        Assert.assertTrue(on.contains(BrandingCss.START));
        Assert.assertTrue(on.contains("<LoginDisclaimer>hi</LoginDisclaimer>"));
        Assert.assertEquals(on, BrandingCss.update(on, CSS)); // nothing changes the second time
        String off = BrandingCss.update(on, null);
        Assert.assertTrue(off.contains("p &gt; q { top: 0 }"));
        Assert.assertFalse(off.contains(BrandingCss.START));
    }

    @Test
    public void handlesAnEmptyElementAndAMissingOne() {
        String empty = "<BrandingOptions>\n  <CustomCss />\n</BrandingOptions>";
        String on = BrandingCss.update(empty, CSS);
        Assert.assertTrue(on.contains(BrandingCss.START));
        Assert.assertEquals("<BrandingOptions>\n  <CustomCss />\n</BrandingOptions>", BrandingCss.update(on, null));
        String none = "<BrandingOptions>\n</BrandingOptions>";
        Assert.assertTrue(BrandingCss.update(none, CSS).contains("<CustomCss>"));
        Assert.assertEquals(none, BrandingCss.update(none, null));
    }
}
