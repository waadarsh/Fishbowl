package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public class WebThemeTest {

    @Test
    public void onlyJellyfinWebPagesAreThemed() {
        Assert.assertTrue(WebTheme.appliesTo("http://127.0.0.1:8096/web/"));
        Assert.assertTrue(WebTheme.appliesTo("http://127.0.0.1:8096/web/index.html#/home"));
        Assert.assertFalse(WebTheme.appliesTo("http://127.0.0.1:7878/web/"));
        Assert.assertFalse(WebTheme.appliesTo("http://127.0.0.1:8096/System/Info"));
        Assert.assertFalse(WebTheme.appliesTo("about:blank"));
        Assert.assertFalse(WebTheme.appliesTo(null));
    }

    @Test
    public void theStyleSheetCannotBreakOutOfTheScript() {
        Assert.assertEquals("\"a\\\"b\\\\c\\nd\"", WebTheme.literal("a\"b\\c\nd"));
        Assert.assertEquals("\"\\u000d\\u2028\"", WebTheme.literal("\r "));
    }

    @Test
    public void switchingOffOnlyRemovesTheStyle() {
        Assert.assertTrue(WebTheme.script(false, "body{}").contains("s.remove()"));
        Assert.assertFalse(WebTheme.script(false, "body{}").contains("body{}"));
        Assert.assertTrue(WebTheme.script(true, "body{}").contains("s.textContent=\"body{}\""));
    }

    @Test
    public void theStyleSheetLoadsNothingFromOutside() throws IOException {
        String css = new String(Files.readAllBytes(Paths.get("src/main/assets/pocketfin-web.css")),
                StandardCharsets.UTF_8);
        Assert.assertFalse(css.contains("@import"));
        Assert.assertFalse(css.contains("url("));
        Assert.assertEquals(css.chars().filter(c -> c == '{').count(), css.chars().filter(c -> c == '}').count());
    }
}
