package com.fishbowl.app.importer;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ImportPlannerTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static void video(File parent, String name, long size) throws IOException {
        parent.mkdirs();
        try (RandomAccessFile out = new RandomAccessFile(new File(parent, name), "rw")) {
            out.setLength(size);
        }
    }

    private ImportPlanner.Scan scan(File root, File library) {
        return ImportPlanner.scan(root, Arrays.asList(library), new File(library, "Movies"),
                new File(library, "TV"), (name, uri, path) -> name.startsWith("Seen"));
    }

    @Test
    public void findsEveryVideoInTheFolderWithNoLimit() throws IOException {
        File downloads = folder.newFolder("Download");
        File season = new File(downloads, "Show Season 1/Season 1");
        for (int i = 1; i <= 60; i++) {
            video(season, String.format(Locale.ROOT, "Show S01E%02d.mkv", i), ImportPlanner.MIN_BYTES);
        }
        video(downloads, "Clip.mp4", ImportPlanner.MIN_BYTES - 1);
        video(downloads, "notes.txt", ImportPlanner.MIN_BYTES);
        video(new File(downloads, ".hidden"), "Hidden.mkv", ImportPlanner.MIN_BYTES);
        video(downloads, "Seen Film (2020).mkv", ImportPlanner.MIN_BYTES);

        ImportPlanner.Scan found = scan(downloads, folder.newFolder("Library"));

        Assert.assertEquals(60, found.items.size());
        Assert.assertEquals(1, found.alreadyImported);
    }

    @Test
    public void leavesOutTheLibraryAndWhatIsAlreadyThere() throws IOException {
        File root = folder.newFolder("storage");
        File library = new File(root, "PocketfinMedia");
        video(new File(library, "Movies/Old (1999)"), "Old (1999).mkv", ImportPlanner.MIN_BYTES);
        video(new File(root, "other"), "Old (1999).mkv", ImportPlanner.MIN_BYTES);
        video(new File(root, "PocketfinMediaBackup"), "New (2001).mkv", ImportPlanner.MIN_BYTES);

        ImportPlanner.Scan found = scan(root, library);

        Assert.assertEquals(1, found.items.size());
        Assert.assertEquals("New (2001).mkv", found.items.get(0).name);
        Assert.assertEquals(1, found.alreadyImported);
    }

    private static ImportPlanner.Item item(String name, long size) {
        return ImportPlanner.item("file:///storage/emulated/0/TV/" + name, name, "/storage/emulated/0/TV/" + name, size, 0);
    }

    @Test
    public void groupsEpisodesByShowAndSeasonInOrder() {
        List<ImportPlanner.Group> groups = ImportPlanner.group(Arrays.asList(
                item("Some Film (2020).mkv", 1), item("My Show S02E01.mkv", 1),
                item("My Show S01E02.mkv", 1), item("My Show S01E01.mkv", 1)));

        Assert.assertEquals(3, groups.size());
        Assert.assertEquals("My Show · Season 1", groups.get(0).title);
        Assert.assertEquals(1, groups.get(0).items.get(0).episode);
        Assert.assertEquals(2, groups.get(0).items.get(1).episode);
        Assert.assertEquals("My Show · Season 2", groups.get(1).title);
        Assert.assertEquals("Movies", groups.get(2).title);
    }

    @Test
    public void aCorrectedNameChangesTheDestination() {
        ImportPlanner.Item episode = item("My Shwo S02E03.mkv", 1);
        Assert.assertEquals(episode.showId(), item("My Shwo S01E01.mkv", 1).showId());

        episode.title = "My Show";
        episode.year = 2021;

        File to = ImportPlanner.destination(episode, new File("Movies"), new File("TV"));
        Assert.assertEquals(new File("TV/My Show (2021)/Season 02/My Show - S02E03.mkv"), to);
    }

    @Test
    public void copyNeedsRoomForEverythingButMoveOnOneDriveOnlyForTheLargest() {
        List<ImportPlanner.Item> items = Arrays.asList(item("A S01E01.mkv", 300), item("A S01E02.mkv", 500));
        String library = "/storage/emulated/0/PocketfinMedia/Movies";

        Assert.assertEquals(800 + ImportPlanner.SPARE_BYTES, ImportPlanner.spaceNeeded(items, false, library));
        Assert.assertEquals(500 + ImportPlanner.SPARE_BYTES, ImportPlanner.spaceNeeded(items, true, library));
        Assert.assertEquals(800 + ImportPlanner.SPARE_BYTES,
                ImportPlanner.spaceNeeded(items, true, "/storage/1234-ABCD/Movies"));
    }

    @Test
    public void datesUseTheMonthName() {
        Assert.assertTrue(ImportPlanner.date(1796731200000L, Locale.US).contains("Dec"));
        Assert.assertEquals("", ImportPlanner.date(0, Locale.US));
    }
}
