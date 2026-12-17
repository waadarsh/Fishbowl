package com.fishbowl.app.importer;

import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.fishbowl.app.MediaStorageManager;
import com.fishbowl.app.StorageDriveHelper;
import com.fishbowl.app.ui.ButtonKind;
import com.fishbowl.app.ui.ImportEntry;
import com.fishbowl.app.ui.ImportPage;
import com.fishbowl.app.ui.ImporterActions;
import com.fishbowl.app.ui.ImporterUi;
import com.fishbowl.app.ui.ImporterViews;
import com.fishbowl.app.ui.PocketfinDialog;
import com.fishbowl.app.ui.PocketfinDialogKt;
import com.fishbowl.app.ui.ResultGroup;
import com.fishbowl.app.ui.ResultRow;
import com.fishbowl.app.ui.ReviewEntry;
import com.fishbowl.app.ui.Ticked;
import com.fishbowl.app.ui.Tone;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The media importer: find videos, choose them, check their names, then copy or move them. */
public final class MovieImportActivity extends AppCompatActivity implements ImporterActions {

    private static final MovieImportManager.ConflictStrategy[] CONFLICTS = {
            MovieImportManager.ConflictStrategy.SKIP,
            MovieImportManager.ConflictStrategy.KEEP_BOTH,
            MovieImportManager.ConflictStrategy.REPLACE,
    };

    /** The import in progress or just ended. Kept here so that it outlives this screen. */
    private static BatchImport batch;
    private static boolean batchWasMove;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor();

    private MovieImportJournal journal;
    private MovieImportManager importManager;
    private DownloadDetectionManager detectionManager;
    private final ImporterUi ui = new ImporterUi();

    private final List<ImportPlanner.Item> found = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private final Set<String> openRows = new HashSet<>();
    private final Set<String> openGroups = new HashSet<>();
    /** The files under each name on the review page. */
    private final Map<String, List<ImportPlanner.Item>> reviewing = new LinkedHashMap<>();
    /** Counts searches, so that a late result from an earlier one is ignored. */
    private int search;

    private final ActivityResultLauncher<String[]> filesPicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) addChosenFiles(uris);
            });

    private final ActivityResultLauncher<Uri> folderPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null) scanChosenFolder(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        journal = MovieImportJournal.getInstance(this);
        importManager = MovieImportManager.getInstance(this);
        detectionManager = DownloadDetectionManager.getInstance(this);

        configureSystemBars();
        setContentView(buildRootLayout());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                back();
            }
        });

        if (batch == null || batch.isFinished()) {
            handleIncomingIntent(getIntent());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Also reconnects a screen that another one, opened from a notification, had replaced.
        if (batch != null && ui.getPage() != ImportPage.RESULTS && ui.getPage() != ImportPage.REVIEW) {
            watchBatch();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    /** A download the app told the user about. */
    private void handleIncomingIntent(Intent intent) {
        if (intent == null || intent.getData() == null || (batch != null && !batch.isFinished())) return;
        addChosenFiles(Collections.singletonList(intent.getData()));
    }

    private void configureSystemBars() {
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        boolean light = !PocketfinDialogKt.systemIsDark();
        controller.setAppearanceLightStatusBars(light);
        controller.setAppearanceLightNavigationBars(light);
    }

    private View buildRootLayout() {
        ui.setMoviesDir(moviesDir().getAbsolutePath());
        ui.setTvDir(tvDir().getAbsolutePath());
        ui.setDetect(detectionManager.isDetectionEnabled());
        ui.setKeepScreenOn(detectionManager.isKeepScreenOnEnabled());
        refreshHistoryUI();
        return ImporterViews.importer(this, ui, this);
    }

    private File moviesDir() {
        return MediaStorageManager.getInstance(this).getMoviesDir();
    }

    private File tvDir() {
        return MediaStorageManager.getInstance(this).getTvDir();
    }

    // -- Screen actions --------------------------------------------------------

    @Override
    public void close() {
        finish();
    }

    @Override
    public void back() {
        switch (ui.getPage()) {
            case RESULTS:
                search++;
                ui.setPage(ImportPage.SOURCE);
                break;
            case REVIEW:
                showResults();
                ui.setPage(ImportPage.RESULTS);
                break;
            case DONE:
                done();
                break;
            default:
                // Leaving while importing is allowed; the import carries on.
                finish();
        }
    }

    @Override
    public void setDetect(boolean on) {
        detectionManager.setDetectionEnabled(on);
        ui.setDetect(on);
    }

    @Override
    public void setKeepScreenOn(boolean on) {
        detectionManager.setKeepScreenOnEnabled(on);
        ui.setKeepScreenOn(on);
    }

    @Override
    public void clearHistory() {
        journal.clearHistory();
        refreshHistoryUI();
    }

    private void refreshHistoryUI() {
        List<ImportEntry> out = new ArrayList<>();
        for (MovieImportJournal.ImportRecord r : journal.getRecentHistory(20)) {
            String label = r.movieTitle + (r.movieYear > 0 ? " (" + r.movieYear + ")" : "");
            if ("TV_SHOW".equalsIgnoreCase(r.mediaType) && r.seasonNumber > 0 && r.episodeNumber > 0) {
                label = r.movieTitle + String.format(Locale.ROOT, " - S%02dE%02d", r.seasonNumber, r.episodeNumber);
            }
            Tone tone = "COMPLETED".equals(r.status) ? Tone.GOOD
                    : "SKIPPED".equals(r.status) ? Tone.WARNING : Tone.BAD;
            out.add(new ImportEntry(label, r.operation != null ? r.operation : "MOVE", String.valueOf(r.status), tone,
                    r.sourcePath != null && !r.sourcePath.isEmpty() ? r.sourcePath : null,
                    String.valueOf(r.destinationPath),
                    r.errorMessage != null && !r.errorMessage.isEmpty() ? r.errorMessage : null));
        }
        ui.setHistory(out);
    }

    // -- Finding videos --------------------------------------------------------

    @Override
    public void scanDownloads() {
        scanFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Downloads");
    }

    @Override
    public void chooseFolder() {
        folderPicker.launch(null);
    }

    @Override
    public void chooseFiles() {
        filesPicker.launch(new String[]{"video/*", "application/x-matroska", "application/octet-stream"});
    }

    private void scanChosenFolder(Uri tree) {
        String path = StorageDriveHelper.resolveTreeUriToPath(this, tree);
        if (path == null || path.isEmpty() || !new File(path).isDirectory()) {
            showMessage("That folder cannot be read", "Choose a folder on the phone or its memory card.");
            return;
        }
        scanFolder(new File(path), path);
    }

    private void showMessage(String title, String message) {
        PocketfinDialog dialog = new PocketfinDialog(this).title(title);
        dialog.text(message);
        dialog.button("OK", ButtonKind.PRIMARY).show();
    }

    private void scanFolder(File folder, String name) {
        MediaStorageManager storage = MediaStorageManager.getInstance(this);
        if (!storage.hasStoragePermission()) {
            showMessage("Storage access needed", "Allow access to all files in Media storage, then try again.");
            return;
        }
        clearResults(name);
        ui.setSearching(true);
        final int ticket = search;
        List<File> library = Arrays.asList(storage.getMediaRoot(), moviesDir(), tvDir());
        File movies = moviesDir();
        File tv = tvDir();
        backgroundExecutor.execute(() -> {
            ImportPlanner.Scan scan = ImportPlanner.scan(folder, library, movies, tv, journal::isAlreadyImported);
            mainHandler.post(() -> {
                if (ticket != search) return;
                String left = scan.alreadyImported == 0 ? ""
                        : scan.alreadyImported + " already in your library " + (scan.alreadyImported == 1 ? "was" : "were") + " left out.";
                showFound(scan.items, scan.items.isEmpty() ? ("No new videos over 20 MB here. " + left).trim() : left);
            });
        });
    }

    private void addChosenFiles(List<Uri> uris) {
        clearResults("Chosen files");
        ui.setSearching(true);
        final int ticket = search;
        backgroundExecutor.execute(() -> {
            List<ImportPlanner.Item> items = new ArrayList<>();
            int unsupported = 0;
            for (Uri uri : uris) {
                ImportPlanner.Item item = describe(uri);
                if (MovieFilenameParser.isSupportedMediaExtension(MovieImportManager.getFileExtension(item.name))) {
                    items.add(item);
                } else {
                    unsupported++;
                }
            }
            final int left = unsupported;
            mainHandler.post(() -> {
                if (ticket != search) return;
                showFound(items, left == 0 ? "" : left + " not a supported video format.");
            });
        });
    }

    private ImportPlanner.Item describe(Uri uri) {
        String name = null;
        long size = 0;
        long modified = 0;
        String path = "file".equalsIgnoreCase(uri.getScheme()) ? uri.getPath() : "";
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    name = column(cursor, MediaStore.MediaColumns.DISPLAY_NAME);
                    size = number(cursor, MediaStore.MediaColumns.SIZE);
                    // Document providers give milliseconds, the media store seconds
                    modified = number(cursor, DocumentsContract.Document.COLUMN_LAST_MODIFIED);
                    if (modified == 0) modified = number(cursor, MediaStore.MediaColumns.DATE_MODIFIED) * 1000;
                }
            } catch (Throwable ignored) {}
            path = filePath(uri);
        }
        if (path != null && !path.isEmpty()) {
            File file = new File(path);
            if (file.isFile()) {
                size = file.length();
                modified = file.lastModified();
            }
        }
        if (name == null) {
            String last = uri.getLastPathSegment();
            name = last == null ? "media.mkv" : last.substring(last.lastIndexOf('/') + 1);
        }
        return ImportPlanner.item(uri.toString(), name, path, size, modified);
    }

    /** Where a chosen document is on the phone, or "" when it is not a file there. */
    private String filePath(Uri uri) {
        try {
            if (DocumentsContract.isDocumentUri(this, uri)) {
                String id = DocumentsContract.getDocumentId(uri);
                if ("com.android.externalstorage.documents".equals(uri.getAuthority())) {
                    String path = StorageDriveHelper.resolveTreeUriToPath(this, uri);
                    return path != null && new File(path).isFile() ? path : "";
                }
                String raw = ImportPlanner.rawPath(id);
                if (!raw.isEmpty()) return raw;
                long mediaId = ImportPlanner.mediaId(id);
                if (mediaId < 0) return "";
                return dataColumn(ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), mediaId));
            }
            return dataColumn(uri);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private String dataColumn(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, new String[]{MediaStore.MediaColumns.DATA}, null, null, null)) {
            String path = cursor != null && cursor.moveToFirst() ? column(cursor, MediaStore.MediaColumns.DATA) : null;
            return path == null ? "" : path;
        }
    }

    private static String column(Cursor cursor, String name) {
        int index = cursor.getColumnIndex(name);
        return index == -1 ? null : cursor.getString(index);
    }

    private static long number(Cursor cursor, String name) {
        int index = cursor.getColumnIndex(name);
        return index == -1 ? 0 : cursor.getLong(index);
    }

    private void clearResults(String sourceName) {
        search++;
        found.clear();
        selected.clear();
        openRows.clear();
        openGroups.clear();
        ui.setSourceName(sourceName);
        ui.setResultNote("");
        ui.setSearching(false);
        showResults();
        ui.setPage(ImportPage.RESULTS);
    }

    private void showFound(List<ImportPlanner.Item> items, String note) {
        found.addAll(items);
        for (ImportPlanner.Item item : items) selected.add(item.uri);
        List<ImportPlanner.Group> groups = ImportPlanner.group(found);
        if (groups.size() == 1) openGroups.add(groups.get(0).id);
        ui.setSearching(false);
        ui.setResultNote(note);
        showResults();
    }

    // -- Choosing --------------------------------------------------------------

    private void showResults() {
        List<ResultGroup> out = new ArrayList<>();
        for (ImportPlanner.Group group : ImportPlanner.group(found)) {
            List<ResultRow> rows = new ArrayList<>();
            int ticked = 0;
            for (ImportPlanner.Item item : group.items) {
                boolean checked = selected.contains(item.uri);
                if (checked) ticked++;
                String label = item.tv
                        ? String.format(Locale.ROOT, "Episode %d", item.episode)
                        : item.title + (item.year > 0 ? " (" + item.year + ")" : "");
                String date = ImportPlanner.date(item.modifiedMs, Locale.getDefault());
                rows.add(new ResultRow(item.uri, label,
                        MediaStorageManager.formatBytes(item.size) + (date.isEmpty() ? "" : " · " + date),
                        checked, openRows.contains(item.uri),
                        item.path.isEmpty() ? item.name : item.path,
                        ImportPlanner.destination(item, moviesDir(), tvDir()).getAbsolutePath()));
            }
            String noun = group.tv ? "episode" : "movie";
            String detail = rows.size() + " " + noun + (rows.size() == 1 ? "" : "s") + " · "
                    + MediaStorageManager.formatBytes(group.bytes());
            Ticked state = ticked == 0 ? Ticked.NONE : ticked == rows.size() ? Ticked.ALL : Ticked.SOME;
            out.add(new ResultGroup(group.id, group.title, detail, state, openGroups.contains(group.id), rows));
        }
        ui.setGroups(out);
        showSelection();
    }

    private List<ImportPlanner.Item> chosen() {
        List<ImportPlanner.Item> chosen = new ArrayList<>();
        for (ImportPlanner.Group group : ImportPlanner.group(found)) {
            for (ImportPlanner.Item item : group.items) {
                if (selected.contains(item.uri)) chosen.add(item);
            }
        }
        return chosen;
    }

    private void showSelection() {
        List<ImportPlanner.Item> chosen = chosen();
        ui.setSelectedCount(chosen.size());
        ui.setSelection(chosen.size() + " selected · " + MediaStorageManager.formatBytes(ImportPlanner.bytes(chosen)));
    }

    @Override
    public void setChecked(String key, boolean on) {
        if (on) selected.add(key); else selected.remove(key);
        showResults();
    }

    @Override
    public void setGroupChecked(String id, boolean on) {
        for (ImportPlanner.Group group : ImportPlanner.group(found)) {
            if (!group.id.equals(id)) continue;
            for (ImportPlanner.Item item : group.items) {
                if (on) selected.add(item.uri); else selected.remove(item.uri);
            }
        }
        showResults();
    }

    @Override
    public void setAllChecked(boolean on) {
        selected.clear();
        if (on) for (ImportPlanner.Item item : found) selected.add(item.uri);
        showResults();
    }

    @Override
    public void toggleGroup(String id) {
        if (!openGroups.remove(id)) openGroups.add(id);
        showResults();
    }

    @Override
    public void toggleRow(String key) {
        if (!openRows.remove(key)) openRows.add(key);
        showResults();
    }

    // -- Reviewing -------------------------------------------------------------

    @Override
    public void review() {
        reviewing.clear();
        int number = 0;
        Map<String, String> ids = new LinkedHashMap<>();
        for (ImportPlanner.Item item : chosen()) {
            String id = ids.get(item.showId());
            if (id == null) {
                // A new id each time, so that the text boxes start from the current names.
                id = search + "/" + System.nanoTime() + "/" + number++;
                ids.put(item.showId(), id);
                reviewing.put(id, new ArrayList<>());
            }
            reviewing.get(id).add(item);
        }
        if (reviewing.isEmpty()) return;
        ui.setMove(false);
        ui.setConflict(0);
        showReview();
        ui.setPage(ImportPage.REVIEW);
    }

    private void showReview() {
        List<ReviewEntry> out = new ArrayList<>();
        for (Map.Entry<String, List<ImportPlanner.Item>> entry : reviewing.entrySet()) {
            ImportPlanner.Item first = entry.getValue().get(0);
            int count = entry.getValue().size();
            String detail = count == 1 ? first.name : count + " episodes";
            String to = ImportPlanner.destination(first, moviesDir(), tvDir()).getAbsolutePath();
            out.add(new ReviewEntry(entry.getKey(), detail, first.title,
                    first.year > 0 ? String.valueOf(first.year) : "", first.tv, count == 1,
                    String.valueOf(first.season), String.valueOf(first.episode),
                    (count == 1 ? "Saves as " : "First file saves as ") + to));
        }
        ui.setReview(out);
        showSpace();
    }

    private void showSpace() {
        List<ImportPlanner.Item> chosen = chosen();
        long needed = ImportPlanner.spaceNeeded(chosen, ui.getMove(), moviesDir().getAbsolutePath());
        long free = -1;
        try {
            File folder = moviesDir();
            while (folder != null && !folder.exists()) folder = folder.getParentFile();
            if (folder != null) free = new StatFs(folder.getAbsolutePath()).getAvailableBytes();
        } catch (IllegalArgumentException ignored) {}
        boolean tooLittle = free >= 0 && free < needed;
        ui.setSpaceShort(tooLittle);
        String total = MediaStorageManager.formatBytes(ImportPlanner.bytes(chosen)) + " to import";
        if (free >= 0) total += " · " + MediaStorageManager.formatBytes(free) + " free";
        if (tooLittle) total += ". Needs " + MediaStorageManager.formatBytes(needed) + ".";
        ui.setSpaceLine(total);
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public void setName(String id, String name) {
        for (ImportPlanner.Item item : reviewed(id)) item.title = name;
        showReview();
    }

    @Override
    public void setYear(String id, String year) {
        for (ImportPlanner.Item item : reviewed(id)) item.year = number(year);
        showReview();
    }

    @Override
    public void setSeason(String id, String season) {
        for (ImportPlanner.Item item : reviewed(id)) item.season = Math.max(1, number(season));
        showReview();
    }

    @Override
    public void setEpisode(String id, String episode) {
        for (ImportPlanner.Item item : reviewed(id)) item.episode = Math.max(1, number(episode));
        showReview();
    }

    @Override
    public void setIsTv(String id, boolean tv) {
        for (ImportPlanner.Item item : reviewed(id)) item.tv = tv;
        showReview();
    }

    private List<ImportPlanner.Item> reviewed(String id) {
        List<ImportPlanner.Item> items = reviewing.get(id);
        return items != null ? items : Collections.<ImportPlanner.Item>emptyList();
    }

    @Override
    public void setMove(boolean move) {
        ui.setMove(move);
        showSpace();
    }

    @Override
    public void setConflict(int choice) {
        ui.setConflict(choice);
    }

    // -- Importing -------------------------------------------------------------

    @Override
    public void startImport() {
        List<ImportPlanner.Item> items = chosen();
        if (items.isEmpty() || (batch != null && !batch.isFinished())) return;
        if (importManager.isBusy()) {
            showMessage("Another import is running", "Try again when it has finished.");
            return;
        }
        for (ImportPlanner.Item item : items) {
            if (item.title.trim().isEmpty()) item.title = "Untitled";
        }
        batchWasMove = ui.getMove();
        batch = new BatchImport(new ManagerEngine(getApplicationContext(), batchWasMove, CONFLICTS[ui.getConflict()]), items);
        watchBatch();
        batch.start();
    }

    private void watchBatch() {
        batch.setListener(this::showBatch);
        showBatch(batch);
    }

    private void showBatch(BatchImport current) {
        if (!current.isFinished()) {
            ui.setPage(ImportPage.IMPORTING);
            ui.setPercent(current.percent());
            ui.setProgressTitle("File " + current.position() + " of " + current.total());
            ui.setProgressDetail(current.currentName());
            ui.setCancelling(current.isCancelled());
            if (detectionManager.isKeepScreenOnEnabled()) {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            return;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int done = current.imported().size();
        String summary = done + " of " + current.total() + (batchWasMove ? " moved" : " copied");
        if (current.skipped() > 0) summary += " · " + current.skipped() + " skipped";
        if (current.failed() > 0) summary += " · " + current.failed() + " failed";
        if (current.isCancelled()) summary += " · cancelled";
        ui.setSummaryTitle(summary);
        ui.setSummaryLines(new ArrayList<>(current.problems()));
        ui.setPage(ImportPage.DONE);
        refreshHistoryUI();
    }

    @Override
    public void cancelImport() {
        if (batch != null) batch.cancel();
    }

    @Override
    public void done() {
        if (batch != null) {
            batch.setListener(null);
            batch = null;
        }
        search++;
        found.clear();
        ui.setPage(ImportPage.SOURCE);
    }

    /** Imports each file with the single-file importer, which copies and verifies it. */
    private static final class ManagerEngine implements BatchImport.Engine {
        private final MovieImportManager manager;
        private final Context context;
        private final boolean move;
        private final MovieImportManager.ConflictStrategy strategy;

        ManagerEngine(Context context, boolean move, MovieImportManager.ConflictStrategy strategy) {
            this.context = context;
            this.manager = MovieImportManager.getInstance(context);
            this.move = move;
            this.strategy = strategy;
        }

        @Override
        public void cancel() {
            manager.cancelCurrentImport();
        }

        @Override
        public void start(ImportPlanner.Item item, BatchImport.Callback callback) {
            MediaStorageManager storage = MediaStorageManager.getInstance(context);
            String root = (item.tv ? storage.getTvDir() : storage.getMoviesDir()).getAbsolutePath();
            MovieMetadata metadata = new MovieMetadata(
                    item.tv ? MovieFilenameParser.MediaType.TV_SHOW : MovieFilenameParser.MediaType.MOVIE,
                    item.title.trim(), item.year, item.tv ? item.season : -1, item.tv ? item.episode : -1,
                    item.tv ? item.endEpisode : -1, item.title.trim(), "", "", 0, 1.0, "User Confirmed");
            manager.startImport(Uri.parse(item.uri), item.name, root, metadata, move, strategy,
                    new MovieImportManager.ImportListener() {
                        @Override
                        public void onProgress(MovieImportJournal.ImportRecord record, long written, long total, int percent) {
                            callback.progress(written);
                        }

                        @Override
                        public void onSuccess(MovieImportJournal.ImportRecord record, boolean jellyfinRefreshed) {
                            boolean skipped = "SKIPPED".equals(record.status);
                            end(skipped ? BatchImport.Result.SKIPPED : BatchImport.Result.DONE, null);
                        }

                        @Override
                        public void onError(MovieImportJournal.ImportRecord record, String message) {
                            end(BatchImport.Result.FAILED, message);
                        }

                        @Override
                        public void onCancelled(MovieImportJournal.ImportRecord record) {
                            end(BatchImport.Result.CANCELLED, null);
                        }

                        private void end(BatchImport.Result result, String error) {
                            manager.whenIdle(() -> callback.finished(result, error));
                        }
                    });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (batch != null) batch.setListener(null);
        backgroundExecutor.shutdown();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
}
