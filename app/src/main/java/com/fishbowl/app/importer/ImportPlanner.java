package com.fishbowl.app.importer;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Finds videos to import, works out where each belongs and groups them by show and season.
 * Plain Java with no Android classes, so it can be tested on the PC.
 */
public final class ImportPlanner {

    /** Smaller videos are clips and samples, not films or episodes. */
    public static final long MIN_BYTES = 20L * 1024 * 1024;
    /** Room left free on the library's drive. */
    public static final long SPARE_BYTES = 50L * 1024 * 1024;
    private static final int MAX_DEPTH = 8;

    public static final class Item {
        public final String uri;
        public final String name;
        /** File system path, or empty when only the address is known. */
        public final String path;
        public final long size;
        public final long modifiedMs;
        public boolean tv;
        public String title;
        public int year;
        public int season;
        public int episode;
        public final int endEpisode;

        Item(String uri, String name, String path, long size, long modifiedMs, MovieFilenameParser.ParsedMovie parsed) {
            this.uri = uri;
            this.name = name;
            this.path = path == null ? "" : path;
            this.size = size;
            this.modifiedMs = modifiedMs;
            this.tv = parsed.mediaType == MovieFilenameParser.MediaType.TV_SHOW;
            this.title = parsed.title;
            this.year = parsed.year;
            this.season = parsed.seasonNumber > 0 ? parsed.seasonNumber : 1;
            this.episode = parsed.episodeNumber > 0 ? parsed.episodeNumber : 1;
            this.endEpisode = parsed.endEpisodeNumber;
        }

        /** The same for every season of one show; each film stands alone. */
        public String showId() {
            return tv ? "tv:" + title.trim().toLowerCase(Locale.ROOT) : "movie:" + uri;
        }
    }

    /** One season of a show, or all the films together. */
    public static final class Group {
        public final String id;
        public final String title;
        public final boolean tv;
        public final List<Item> items = new ArrayList<>();

        Group(String id, String title, boolean tv) {
            this.id = id;
            this.title = title;
            this.tv = tv;
        }

        public long bytes() {
            return ImportPlanner.bytes(items);
        }
    }

    /** Tells whether a file was imported before. */
    public interface ImportedCheck {
        boolean wasImported(String name, String uri, String path);
    }

    public static final class Scan {
        public final List<Item> items = new ArrayList<>();
        public int alreadyImported;
    }

    private ImportPlanner() {}

    /** The file named by a Downloads document id such as "raw:/storage/…", or "". */
    static String rawPath(String documentId) {
        return documentId != null && documentId.startsWith("raw:/") ? documentId.substring(4) : "";
    }

    /** The media store row behind a document id such as "video:12" or "msf:12", or -1. */
    static long mediaId(String documentId) {
        if (documentId == null || !documentId.matches("(video|document|msf):\\d{1,18}")) return -1;
        return Long.parseLong(documentId.substring(documentId.indexOf(':') + 1));
    }

    public static Item item(String uri, String name, String path, long size, long modifiedMs) {
        return new Item(uri, name, path, size, modifiedMs, MovieFilenameParser.parse(name));
    }

    /**
     * Every video below {@code root}, leaving out hidden folders, the media library itself and
     * files already imported. There is no limit on how many are returned.
     */
    public static Scan scan(File root, List<File> libraryDirs, File moviesDir, File tvDir, ImportedCheck imported) {
        Scan scan = new Scan();
        List<String> excluded = new ArrayList<>();
        for (File dir : libraryDirs) excluded.add(canonical(dir));
        walk(root, 0, excluded, moviesDir, tvDir, imported, scan);
        return scan;
    }

    private static void walk(File dir, int depth, List<String> excluded, File moviesDir, File tvDir,
                             ImportedCheck imported, Scan scan) {
        if (depth > MAX_DEPTH || isInside(canonical(dir), excluded)) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.getName().startsWith(".")) continue;
            if (child.isDirectory()) {
                walk(child, depth + 1, excluded, moviesDir, tvDir, imported, scan);
            } else if (MovieFilenameParser.isSupportedMediaExtension(extension(child.getName()))
                    && child.length() >= MIN_BYTES && !isInside(canonical(child), excluded)) {
                String uri = "file://" + child.getAbsolutePath();
                Item item = item(uri, child.getName(), child.getAbsolutePath(), child.length(), child.lastModified());
                File destination = destination(item, moviesDir, tvDir);
                if (imported.wasImported(item.name, uri, item.path) || destination.length() > 0) {
                    scan.alreadyImported++;
                } else {
                    scan.items.add(item);
                }
            }
        }
    }

    private static boolean isInside(String path, List<String> folders) {
        for (String folder : folders) {
            if (path.equals(folder) || path.startsWith(folder + File.separator)) return true;
        }
        return false;
    }

    private static String canonical(File file) {
        try {
            return file.getCanonicalPath();
        } catch (IOException e) {
            return file.getAbsolutePath();
        }
    }

    static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Where the importer will put {@code item}. Matches the naming in MovieImportManager. */
    public static File destination(Item item, File moviesDir, File tvDir) {
        String ext = extension(item.name);
        if (item.tv) {
            File folder = new File(tvDir, MovieFilenameParser.buildSanitizedTvFolder(item.title, item.year, item.season));
            return new File(folder, MovieFilenameParser.buildSanitizedTvFile(
                    item.title, item.season, item.episode, item.endEpisode, ext));
        }
        File folder = new File(moviesDir, MovieFilenameParser.buildSanitizedName(item.title, item.year, ""));
        return new File(folder, MovieFilenameParser.buildSanitizedName(item.title, item.year, ext));
    }

    /** Shows by name and season with their episodes in order, then the films. */
    public static List<Group> group(List<Item> items) {
        List<Item> sorted = new ArrayList<>(items);
        Collections.sort(sorted, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                if (a.tv != b.tv) return a.tv ? -1 : 1;
                int byTitle = a.title.compareToIgnoreCase(b.title);
                if (byTitle != 0) return byTitle;
                if (a.tv && a.season != b.season) return Integer.compare(a.season, b.season);
                if (a.tv && a.episode != b.episode) return Integer.compare(a.episode, b.episode);
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        Map<String, Group> groups = new LinkedHashMap<>();
        for (Item item : sorted) {
            String id = item.tv ? item.showId() + "|" + item.season : "movies";
            Group group = groups.get(id);
            if (group == null) {
                String title = item.tv ? item.title + " · Season " + item.season : "Movies";
                group = new Group(id, title, item.tv);
                groups.put(id, group);
            }
            group.items.add(item);
        }
        return new ArrayList<>(groups.values());
    }

    public static long bytes(List<Item> items) {
        long total = 0;
        for (Item item : items) total += item.size;
        return total;
    }

    /**
     * Free space the import needs. Moving within one drive frees each original as it goes, so only
     * the largest file has to fit; otherwise everything does.
     */
    public static long spaceNeeded(List<Item> items, boolean move, String libraryPath) {
        if (items.isEmpty()) return 0;
        long largest = 0;
        boolean sameDrive = true;
        for (Item item : items) {
            largest = Math.max(largest, item.size);
            sameDrive &= !item.path.isEmpty() && drive(item.path).equals(drive(libraryPath));
        }
        return (move && sameDrive ? largest : bytes(items)) + SPARE_BYTES;
    }

    private static String drive(String path) {
        String[] parts = path.replace('\\', '/').split("/");
        return parts.length > 2 ? parts[1] + "/" + parts[2] : path;
    }

    public static String date(long millis, Locale locale) {
        return millis > 0 ? new SimpleDateFormat("dd MMM yyyy", locale).format(new Date(millis)) : "";
    }
}
