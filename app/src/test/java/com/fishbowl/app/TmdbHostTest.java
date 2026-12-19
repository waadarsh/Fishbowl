package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class TmdbHostTest {

    private static final String CONFIG = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<PluginConfiguration xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n"
            + "  <TmdbApiKey />\n  <TmdbApiHost />\n  <IncludeAdult>false</IncludeAdult>\n"
            + "</PluginConfiguration>\n";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static String text(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void createsTheSettingsFileWhenTheServerHasNotYet() throws IOException {
        File config = new File(tmp.getRoot(), "plugins/configurations/Jellyfin.Plugin.Tmdb.xml");

        Assert.assertTrue(TmdbHost.setHost(config, TmdbHost.ALTERNATE));

        String text = text(config);
        Assert.assertTrue(text.contains("<TmdbApiHost>api.tmdb.org</TmdbApiHost>"));
        Assert.assertTrue(text.contains("<PluginConfiguration"));
        Assert.assertTrue(text.trim().endsWith("</PluginConfiguration>"));
    }

    @Test
    public void switchesBetweenHostsAndKeepsOtherSettings() throws IOException {
        File config = tmp.newFile("Jellyfin.Plugin.Tmdb.xml");
        Files.write(config.toPath(), CONFIG.getBytes(StandardCharsets.UTF_8));

        for (String host : new String[]{TmdbHost.ALTERNATE, TmdbHost.FAIL_FAST,
                TmdbHost.ALTERNATE, TmdbHost.FAIL_FAST}) {
            Assert.assertTrue(TmdbHost.setHost(config, host));
            Assert.assertEquals(CONFIG.replace("<TmdbApiHost />",
                    "<TmdbApiHost>" + host + "</TmdbApiHost>"), text(config));
            Assert.assertFalse(TmdbHost.setHost(config, host));
        }
    }

    @Test
    public void addsTheSettingToAFileThatLacksIt() throws IOException {
        File config = tmp.newFile("Jellyfin.Plugin.Tmdb.xml");
        String old = CONFIG.replace("  <TmdbApiHost />\n", "");
        Files.write(config.toPath(), old.getBytes(StandardCharsets.UTF_8));

        Assert.assertTrue(TmdbHost.setHost(config, TmdbHost.ALTERNATE));

        String text = text(config);
        Assert.assertTrue(text.contains("<TmdbApiHost>api.tmdb.org</TmdbApiHost>"));
        Assert.assertTrue(text.contains("<TmdbApiKey />"));
        Assert.assertTrue(text.contains("<IncludeAdult>false</IncludeAdult>"));
    }
}
