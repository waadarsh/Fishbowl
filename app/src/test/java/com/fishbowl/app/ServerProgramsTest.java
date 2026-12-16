package com.fishbowl.app;

import static org.junit.Assert.assertEquals;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ServerProgramsTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void newestHostComparesNumbersNotText() throws Exception {
        File fxr = folder.newFolder("fxr");
        new File(fxr, "9.0.19").mkdir();
        new File(fxr, "10.0.12").mkdir();
        assertEquals("10.0.12", ServerPrograms.newestHost(fxr).getName());
    }

    @Test
    public void linksNothingBeforeTheBundleIsUnpacked() throws Exception {
        List<String> linked = new ArrayList<>();
        ServerPrograms.link(folder.newFolder("usr"), folder.newFolder("lib"), (t, l) -> linked.add(t));
        assertEquals(0, linked.size());
    }

    @Test
    public void linksEveryProgramOnceUnpacked() throws Exception {
        File usr = folder.newFolder("usr");
        new File(usr, "opt/jellyfin/bin").mkdirs();
        List<String> linked = new ArrayList<>();
        ServerPrograms.link(usr, folder.newFolder("lib"), (t, l) -> linked.add(t));
        assertEquals(ServerPrograms.LINKS.length, linked.size());
    }

    @Test
    public void launcherScriptsUseUnixLineEndings() throws Exception {
        for (String name : new String[] {"libffmpegsh.so", "libffprobesh.so"}) {
            java.io.File script = new java.io.File("src/main/programs", name);
            byte[] bytes = java.nio.file.Files.readAllBytes(script.toPath());
            for (byte b : bytes) org.junit.Assert.assertNotEquals(name + " has a carriage return", 13, b);
        }
    }
}
