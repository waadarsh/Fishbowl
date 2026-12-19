package com.fishbowl.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FontConfigTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void pointsFontconfigAtTheAppsOwnFolder() throws Exception {
        File prefix = temp.newFolder("usr");
        new File(prefix, "share/fonts").mkdirs();
        Map<String, String> env = new HashMap<>();

        FontConfig.apply(prefix, env);

        File file = new File(prefix, "etc/fonts/fonts.conf");
        assertEquals(file.getAbsolutePath(), env.get("FONTCONFIG_FILE"));
        assertEquals(file.getParentFile().getAbsolutePath(), env.get("FONTCONFIG_PATH"));
        assertEquals(new File(prefix, "var/cache").getAbsolutePath(), env.get("XDG_CACHE_HOME"));
        String xml = new String(Files.readAllBytes(file.toPath()), "UTF-8");
        assertTrue(xml.contains("<dir>/system/fonts</dir>"));
        assertTrue(xml.contains("<dir>" + new File(prefix, "share/fonts").getAbsolutePath() + "</dir>"));
        assertTrue(xml.contains("<cachedir>" + new File(prefix, "var/cache/fontconfig").getAbsolutePath() + "</cachedir>"));
        assertTrue(!xml.contains("com.termux"));
        assertTrue(new File(prefix, "var/cache/fontconfig").isDirectory());
    }

    @Test
    public void leavesAnUnchangedFileAloneAndRewritesAChangedOne() throws Exception {
        File prefix = temp.newFolder("usr");
        Map<String, String> env = new HashMap<>();
        FontConfig.apply(prefix, env);
        File file = new File(prefix, "etc/fonts/fonts.conf");
        assertTrue(file.setLastModified(1_000_000L));

        FontConfig.apply(prefix, env);
        assertEquals(1_000_000L, file.lastModified());

        Files.write(file.toPath(), "broken".getBytes("UTF-8"));
        FontConfig.apply(prefix, env);
        assertTrue(new String(Files.readAllBytes(file.toPath()), "UTF-8").contains("<fontconfig>"));
    }

    @Test
    public void skipsTheBundledFontsFolderWhenThereIsNone() throws Exception {
        File prefix = temp.newFolder("usr");
        String xml = FontConfig.configuration(prefix, new File(prefix, "var/cache"));
        assertTrue(!xml.contains("share/fonts"));
        assertTrue(xml.contains("<dir>/system/fonts</dir>"));
    }
}
