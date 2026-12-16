package com.fishbowl.app.importer;

import com.fishbowl.app.ui.ButtonBlock;
import com.fishbowl.app.ui.ButtonKind;
import com.fishbowl.app.ui.FieldBlock;
import com.fishbowl.app.ui.ImportEntry;
import com.fishbowl.app.ui.ImporterActions;
import com.fishbowl.app.ui.ImporterUi;
import com.fishbowl.app.ui.ImporterViews;
import com.fishbowl.app.ui.PocketfinDialog;
import com.fishbowl.app.ui.PocketfinDialogKt;
import com.fishbowl.app.ui.ProgressBlock;
import com.fishbowl.app.ui.ScanItem;
import com.fishbowl.app.ui.TextBlock;
import com.fishbowl.app.ui.Tone;
import android.app.Dialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.fishbowl.app.MediaStorageManager;
import com.fishbowl.app.StorageDriveHelper;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dedicated Media Importer Activity (Movies & TV Shows).
 * Harmonized with Fishbowl Pixel Dark UI tokens, pinned header bar,
 * real-time Season/Episode detection, MOVE (cut & delete) operations,
 * and live source-to-destination path tracking.
 */
public final class MovieImportActivity extends AppCompatActivity implements ImporterActions {

    private static final String TAG = "MovieImportActivity";


    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService backgroundExecutor = Executors.newCachedThreadPool();

    private MovieImportJournal journal;
    private MovieImportManager importManager;
    private DownloadDetectionManager detectionManager;
    private final ImporterUi ui = new ImporterUi();
    private final java.util.Map<String, ScannedVideoItem> scanned = new java.util.LinkedHashMap<>();
    private TmdbMetadataProvider metadataProvider;


    // Pickers
    private final ActivityResultLauncher<String[]> videoFilePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    handlePickedVideoUri(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        journal = MovieImportJournal.getInstance(this);
        importManager = MovieImportManager.getInstance(this);
        detectionManager = DownloadDetectionManager.getInstance(this);
        metadataProvider = new TmdbMetadataProvider();

        configureSystemBars();
        setContentView(buildRootLayout());

        // Handle incoming review intent if opened from download notification
        handleIncomingIntent(getIntent());

        // Auto scan downloads on opening
        scanDownloadsDirectory();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        Uri uri = intent.getData();
        if (uri != null) {
            handlePickedVideoUri(uri);
        }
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
        ui.setMoviesDir(MediaStorageManager.getInstance(this).getMoviesDir().getAbsolutePath());
        ui.setTvDir(MediaStorageManager.getInstance(this).getTvDir().getAbsolutePath());
        ui.setDetect(detectionManager.isDetectionEnabled());
        ui.setKeepScreenOn(detectionManager.isKeepScreenOnEnabled());
        refreshHistoryUI();
        return ImporterViews.importer(this, ui, this);
    }

    // -- Screen actions --------------------------------------------------------

    @Override
    public void close() {
        finish();
    }

    @Override
    public void chooseVideo() {
        String[] mimeTypes = {"video/*", "application/x-matroska", "application/octet-stream"};
        videoFilePickerLauncher.launch(mimeTypes);
    }

    @Override
    public void scanDownloads() {
        scanDownloadsDirectory();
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
        Toast.makeText(this, on ? "Screen will stay awake during imports" : "Screen wake lock disabled", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void review(String key) {
        ScannedVideoItem item = scanned.get(key);
        if (item == null) return;
        MovieFilenameParser.ParsedMovie parsed = MovieFilenameParser.parse(item.filename);
        showConfirmationDialog(item.uri, item.filename, MovieMetadata.fromParsed(parsed), key);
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


    // -- Mode A: File Picking --------------------------------------------------

    private void handlePickedVideoUri(Uri uri) {
        String filename = resolveFilename(uri);
        MovieFilenameParser.ParsedMovie parsed = MovieFilenameParser.parse(filename);
        MovieMetadata metadata = MovieMetadata.fromParsed(parsed);

        showConfirmationDialog(uri, filename, metadata, null);
    }

    private String resolveFilename(Uri uri) {
        String name = null;
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        name = cursor.getString(nameIndex);
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (name == null) {
            String path = uri.getPath();
            if (path != null) {
                int cut = path.lastIndexOf('/');
                if (cut != -1) name = path.substring(cut + 1);
            }
        }
        return name != null && !name.isEmpty() ? name : "media.mkv";
    }

    // -- Mode B: Scan Downloads Folder -----------------------------------------

    private void scanDownloadsDirectory() {
        scanned.clear();
        ui.setFound(new ArrayList<>());
        ui.setScanMessage("Scanning Downloads folder for video files...");

        backgroundExecutor.execute(() -> {
            List<ScannedVideoItem> rawItems = new ArrayList<>();

            String moviesLibPath = MediaStorageManager.getInstance(this).getMoviesDir().getAbsolutePath();
            String tvLibPath = MediaStorageManager.getInstance(this).getTvDir().getAbsolutePath();
            String fishbowlRoot = MediaStorageManager.getInstance(this).getMediaRoot().getAbsolutePath();

            // 1. Scan /storage/emulated/0/Download directly and common download subfolders
            File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            List<File> scanFolders = new ArrayList<>();
            if (downloadDir != null && downloadDir.exists() && downloadDir.canRead()) {
                scanFolders.add(downloadDir);
                File[] subdirs = downloadDir.listFiles(File::isDirectory);
                if (subdirs != null) {
                    for (File sub : subdirs) {
                        if (!sub.getName().startsWith(".")) {
                            scanFolders.add(sub);
                        }
                    }
                }
            }
            // Also check /storage/emulated/0/Subtitles folder
            File subtitlesDir = new File(Environment.getExternalStorageDirectory(), "Subtitles");
            if (subtitlesDir.exists() && subtitlesDir.canRead()) {
                scanFolders.add(subtitlesDir);
                File[] subSubs = subtitlesDir.listFiles(File::isDirectory);
                if (subSubs != null) {
                    for (File s : subSubs) {
                        if (!s.getName().startsWith(".")) {
                            scanFolders.add(s);
                        }
                    }
                }
            }

            for (File folder : scanFolders) {
                File[] files = folder.listFiles();
                if (files == null) continue;
                for (File f : files) {
                    if (f.isFile() && StorageDriveHelper.isVideoFile(f.getName())) {
                        if (f.length() > 20 * 1024 * 1024L) { // Min 20MB
                            String absPath = f.getAbsolutePath();
                            // NEVER scan inside library folders!
                            if (absPath.startsWith(fishbowlRoot) || absPath.startsWith(moviesLibPath) || absPath.startsWith(tvLibPath) || absPath.contains("/PocketfinMedia/")) {
                                continue;
                            }
                            Uri uri = Uri.fromFile(f);
                            if (!journal.isAlreadyImported(f.getName(), uri.toString(), absPath)) {
                                rawItems.add(new ScannedVideoItem(uri, f.getName(), absPath, f.length(), f.lastModified()));
                            }
                        }
                    }
                }
            }

            // 2. Query MediaStore.Video for any other accessible downloads
            try {
                String[] proj = {
                        MediaStore.Video.Media._ID,
                        MediaStore.Video.Media.DISPLAY_NAME,
                        MediaStore.Video.Media.DATA,
                        MediaStore.Video.Media.SIZE,
                        MediaStore.Video.Media.DATE_MODIFIED
                };
                try (Cursor cursor = getContentResolver().query(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        proj, null, null,
                        MediaStore.Video.Media.DATE_MODIFIED + " DESC")) {

                    if (cursor != null && cursor.moveToFirst()) {
                        do {
                            long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID));
                            String name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME));
                            String dataPath = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA));
                            long size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE));
                            long date = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)) * 1000L;

                            if (name != null && size > 20 * 1024 * 1024L && StorageDriveHelper.isVideoFile(name)) {
                                // CRITICAL: Skip if dataPath is inside PocketfinMedia / Movies / TV library
                                if (dataPath != null && !dataPath.isEmpty()) {
                                    if (dataPath.startsWith(fishbowlRoot) || dataPath.startsWith(moviesLibPath) || dataPath.startsWith(tvLibPath) || dataPath.contains("/PocketfinMedia/")) {
                                        continue;
                                    }
                                    File checkFile = new File(dataPath);
                                    if (!checkFile.exists() || checkFile.length() < 20 * 1024 * 1024L) {
                                        continue; // File was moved or deleted
                                    }
                                }

                                boolean exists = false;
                                for (ScannedVideoItem existing : rawItems) {
                                    if (name.equalsIgnoreCase(existing.filename) || (dataPath != null && dataPath.equalsIgnoreCase(existing.directPath))) {
                                        exists = true;
                                        break;
                                    }
                                }
                                if (!exists) {
                                    Uri uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, String.valueOf(id));
                                    if (!journal.isAlreadyImported(name, uri.toString(), dataPath)) {
                                        rawItems.add(new ScannedVideoItem(uri, name, dataPath != null ? dataPath : "", size, date));
                                    }
                                }
                            }
                        } while (cursor.moveToNext() && rawItems.size() < 40);
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "MediaStore scan error: " + t.getMessage());
            }

            // 3. Final safety filter: remove any items where source destination is already inside library or identical
            List<ScannedVideoItem> filtered = new ArrayList<>();
            for (ScannedVideoItem item : rawItems) {
                if (item.directPath != null && !item.directPath.isEmpty()) {
                    String normPath = item.directPath.toLowerCase(Locale.ROOT);
                    if (normPath.startsWith(fishbowlRoot.toLowerCase(Locale.ROOT)) ||
                        normPath.startsWith(moviesLibPath.toLowerCase(Locale.ROOT)) ||
                        normPath.startsWith(tvLibPath.toLowerCase(Locale.ROOT)) ||
                        normPath.contains("/fishbowlmedia")) {
                        continue;
                    }
                }
                MovieFilenameParser.ParsedMovie p = MovieFilenameParser.parse(item.filename);
                String rootDest = p.mediaType == MovieFilenameParser.MediaType.TV_SHOW ? tvLibPath : moviesLibPath;
                String destPath = rootDest + "/" + p.proposedRelativePath;
                if (destPath.equalsIgnoreCase(item.directPath)) {
                    continue; // Already at destination!
                }
                if (journal.isAlreadyImported(item.filename, item.uri.toString(), item.directPath)) {
                    continue; // Already imported according to journal!
                }
                // Check if target file already exists in library on disk
                File rootDir = new File(rootDest);
                File destFile = new File(destPath);
                boolean isDestContained = false;
                try {
                    String canonicalBase = rootDir.getCanonicalPath();
                    if (!canonicalBase.endsWith(File.separator)) canonicalBase += File.separator;
                    isDestContained = destFile.getCanonicalPath().startsWith(canonicalBase);
                } catch (IOException ignored) {}
                if (!isDestContained) {
                    continue;
                }
                if (destFile.exists() && destFile.length() > 0) {
                    continue; // Already imported and present in Jellyfin library!
                }
                // Check if movie directory already exists in library with valid video
                if (p.mediaType == MovieFilenameParser.MediaType.MOVIE && p.title != null && !p.title.isEmpty()) {
                    File moviesRoot = new File(moviesLibPath);
                    File movieFolder = new File(moviesLibPath, p.proposedFolderName);
                    boolean isFolderContained = false;
                    try {
                        String canonicalBase = moviesRoot.getCanonicalPath();
                        if (!canonicalBase.endsWith(File.separator)) canonicalBase += File.separator;
                        isFolderContained = movieFolder.getCanonicalPath().startsWith(canonicalBase);
                    } catch (IOException ignored) {}
                    if (isFolderContained && movieFolder.exists() && movieFolder.isDirectory()) {
                        File[] existingVideos = movieFolder.listFiles((dir, name) -> StorageDriveHelper.isVideoFile(name));
                        if (existingVideos != null && existingVideos.length > 0) {
                            continue; // Movie already exists in library!
                        }
                    }
                }
                filtered.add(item);
            }

            mainHandler.post(() -> renderScannedItems(filtered));
        });
    }

    private static final class ScannedVideoItem {
        final Uri uri;
        final String filename;
        final String directPath;
        final long lengthBytes;
        final long lastModifiedMs;

        ScannedVideoItem(Uri uri, String filename, String directPath, long lengthBytes, long lastModifiedMs) {
            this.uri = uri;
            this.filename = filename;
            this.directPath = directPath;
            this.lengthBytes = lengthBytes;
            this.lastModifiedMs = lastModifiedMs;
        }
    }

    private void renderScannedItems(List<ScannedVideoItem> items) {
        scanned.clear();
        for (ScannedVideoItem item : items) {
            scanned.put(item.uri.toString(), item);
        }
        showScanned();
    }

    private void showScanned() {
        List<ScanItem> out = new ArrayList<>();
        for (java.util.Map.Entry<String, ScannedVideoItem> entry : scanned.entrySet()) {
            ScannedVideoItem item = entry.getValue();
            MovieFilenameParser.ParsedMovie parsed = MovieFilenameParser.parse(item.filename);
            boolean isTv = parsed.mediaType == MovieFilenameParser.MediaType.TV_SHOW;
        String sizeStr = MediaStorageManager.formatBytes(item.lengthBytes);
            String dateStr = item.lastModifiedMs > 0
                    ? new SimpleDateFormat("MMM dd, yyyy", Locale.ROOT).format(new Date(item.lastModifiedMs))
                    : "";
            String titleInfo = isTv
                    ? parsed.title + String.format(Locale.ROOT, " (S%02dE%02d)", parsed.seasonNumber > 0 ? parsed.seasonNumber : 1, parsed.episodeNumber > 0 ? parsed.episodeNumber : 1)
                    : parsed.title + (parsed.year > 0 ? " (" + parsed.year + ")" : "");

        // PATHS: From -> To
            String sourceDisplay = item.directPath != null && !item.directPath.isEmpty()
                    ? item.directPath
                    : "/storage/emulated/0/Download/" + item.filename;

            String rootDest = isTv
                    ? MediaStorageManager.getInstance(this).getTvDir().getAbsolutePath()
                    : MediaStorageManager.getInstance(this).getMoviesDir().getAbsolutePath();

            String destDisplay = rootDest + "/" + parsed.proposedRelativePath;


            out.add(new ScanItem(entry.getKey(), item.filename, isTv, sizeStr + (dateStr.isEmpty() ? "" : " | " + dateStr) + " | " + titleInfo, sourceDisplay, destDisplay));
        }
        ui.setFound(out);
        if (out.isEmpty()) ui.setScanMessage("All downloaded video files have already been imported!");
    }


    // -- Confirmation & Review Dialog ------------------------------------------

    private void showConfirmationDialog(Uri sourceUri,
                                        String sourceFilename,
                                        MovieMetadata initialMetadata,
                                        String scannedKeyToRemoveOnSuccess) {
        PocketfinDialog dialog = new PocketfinDialog(this).title("Confirm import").subtitle("Source: " + sourceFilename);
        final boolean[] isTvShow = {initialMetadata.mediaType == MovieFilenameParser.MediaType.TV_SHOW};
        Runnable[] update = new Runnable[1];
        FieldBlock[] seasonAndEpisode = new FieldBlock[2];
        dialog.choice(new String[]{"Movie", "TV series"}, isTvShow[0] ? 1 : 0, index -> {
            isTvShow[0] = index == 1;
            for (FieldBlock field : seasonAndEpisode) field.setVisible(isTvShow[0]);
            update[0].run();
        });
        FieldBlock editTitle = dialog.field("Title or series name", initialMetadata.title);
        FieldBlock editYear = dialog.field("Release year (optional)",
                initialMetadata.year > 0 ? String.valueOf(initialMetadata.year) : "");
        FieldBlock editSeason = dialog.field("Season",
                String.valueOf(initialMetadata.seasonNumber > 0 ? initialMetadata.seasonNumber : 1));
        FieldBlock editEpisode = dialog.field("Episode",
                String.valueOf(initialMetadata.episodeNumber > 0 ? initialMetadata.episodeNumber : 1));
        seasonAndEpisode[0] = editSeason;
        seasonAndEpisode[1] = editEpisode;
        String resolvedSrc = sourceUri.getPath() != null && sourceUri.getPath().startsWith("/")
                ? sourceUri.getPath()
                : "/storage/emulated/0/Download/" + sourceFilename;
        dialog.text("From:\n" + resolvedSrc);
        TextBlock lblTo = dialog.text("", Tone.ACCENT);
        TextBlock lblExistsWarning = dialog.text("", Tone.WARNING);
        lblExistsWarning.setVisible(false);

        Runnable updateDestLabel = () -> {
            String t = editTitle.getValue().trim();
            if (t.contains("..") || t.contains("/") || t.contains("\\")) {
                t = t.replace("..", "").replace("/", " ").replace("\\", " ").trim();
            }
            if (t.isEmpty()) t = "Untitled";
            int y = 0;
            try { y = Integer.parseInt(editYear.getValue().trim()); } catch (Throwable ignored) {}

            String ext = getFileExtension(sourceFilename);
            if (!MovieFilenameParser.isSupportedMediaExtension(ext)) {
                lblExistsWarning.setVisible(false);
                lblTo.setTone(Tone.ACCENT);
                return;
            }

            File baseDir = isTvShow[0] ? MediaStorageManager.getInstance(this).getTvDir() : MediaStorageManager.getInstance(this).getMoviesDir();
            String folder;
            String file;
            if (isTvShow[0]) {
                int s = 1;
                int e = 1;
                try { s = Integer.parseInt(editSeason.getValue().trim()); } catch (Throwable ignored) {}
                try { e = Integer.parseInt(editEpisode.getValue().trim()); } catch (Throwable ignored) {}
                folder = MovieFilenameParser.buildSanitizedTvFolder(t, y, s);
                file = MovieFilenameParser.buildSanitizedTvFile(t, s, e, -1, ext);
                lblTo.setText("TO (Pocketfin TV Shows):\n" + baseDir.getAbsolutePath() + "/" + folder + "/" + file);
            } else {
                folder = MovieFilenameParser.buildSanitizedName(t, y, "");
                file = MovieFilenameParser.buildSanitizedName(t, y, ext);
                lblTo.setText("TO (Pocketfin Movies):\n" + baseDir.getAbsolutePath() + "/" + folder + "/" + file);
            }

            File destFolder = new File(baseDir, folder);
            File destFileCheck = new File(destFolder, file);

            boolean isContained = false;
            try {
                String canonicalBase = baseDir.getCanonicalPath();
                if (!canonicalBase.endsWith(File.separator)) {
                    canonicalBase += File.separator;
                }
                String canonicalDest = destFileCheck.getCanonicalPath();
                if (canonicalDest.startsWith(canonicalBase) && MovieImportManager.isPathContained(baseDir, destFileCheck)) {
                    isContained = true;
                }
            } catch (IOException ignored) {}

            if (isContained && destFileCheck.exists()) {
                lblExistsWarning.setVisible(true);
                lblExistsWarning.setText("⚠️ ALREADY IN LIBRARY: File exists (" + MediaStorageManager.formatBytes(destFileCheck.length()) + ")! Handled per conflict setting.");
                lblTo.setTone(Tone.WARNING);
            } else {
                lblExistsWarning.setVisible(false);
                lblTo.setTone(Tone.ACCENT);
            }
        };

        update[0] = updateDestLabel;
        for (FieldBlock field : new FieldBlock[]{editTitle, editYear, editSeason, editEpisode}) {
            field.setOnChange(updateDestLabel);
        }
        editYear.setNumeric(true);
        editSeason.setNumeric(true);
        editEpisode.setNumeric(true);
        editSeason.setVisible(isTvShow[0]);
        editEpisode.setVisible(isTvShow[0]);
        updateDestLabel.run();

        // Move is the default
        final boolean[] isMoveSelected = {true};
        dialog.choice(new String[]{"Move", "Copy"}, 0, index -> isMoveSelected[0] = index == 0);

        dialog.text("Move deletes the original after copying it.", Tone.MUTED);
        dialog.text("If the destination file already exists:");
        String[] conflictOptions = {"Keep Both (append number)", "Skip if exists", "Replace destination"};
        final int[] selectedConflict = {0};
        ButtonBlock[] conflict = new ButtonBlock[1];
        conflict[0] = dialog.action(conflictOptions[0], () -> {
            selectedConflict[0] = (selectedConflict[0] + 1) % conflictOptions.length;
            conflict[0].setLabel(conflictOptions[selectedConflict[0]]);
        });
        dialog.toggle("Keep screen awake", "Stops the screen sleeping while files are copied or moved",
                detectionManager.isKeepScreenOnEnabled(), on -> {
                    detectionManager.setKeepScreenOnEnabled(on);
                    ui.setKeepScreenOn(on);
                });

        dialog.button("Cancel");
        dialog.button("Confirm and import", ButtonKind.PRIMARY, () -> {
            String finalTitle = editTitle.getValue().trim();
            if (finalTitle.contains("..") || finalTitle.contains("/") || finalTitle.contains("\\")) {
                finalTitle = finalTitle.replace("..", "").replace("/", " ").replace("\\", " ").trim();
            }
            if (finalTitle.isEmpty()) finalTitle = "Untitled";
            int finalYear = 0;
            try { finalYear = Integer.parseInt(editYear.getValue().trim()); } catch (Throwable ignored) {}

            int finalSeason = -1;
            int finalEpisode = -1;
            if (isTvShow[0]) {
                try { finalSeason = Integer.parseInt(editSeason.getValue().trim()); } catch (Throwable ignored) {}
                try { finalEpisode = Integer.parseInt(editEpisode.getValue().trim()); } catch (Throwable ignored) {}
                if (finalSeason <= 0) finalSeason = 1;
                if (finalEpisode <= 0) finalEpisode = 1;
            }

            MovieMetadata finalMeta = new MovieMetadata(
                    isTvShow[0] ? MovieFilenameParser.MediaType.TV_SHOW : MovieFilenameParser.MediaType.MOVIE,
                    finalTitle,
                    finalYear,
                    finalSeason,
                    finalEpisode,
                    -1,
                    finalTitle,
                    "",
                    "",
                    0,
                    1.0,
                    "User Confirmed"
            );

            MovieImportManager.ConflictStrategy strategy;
            if (selectedConflict[0] == 1) strategy = MovieImportManager.ConflictStrategy.SKIP;
            else if (selectedConflict[0] == 2) strategy = MovieImportManager.ConflictStrategy.REPLACE;
            else strategy = MovieImportManager.ConflictStrategy.KEEP_BOTH;

            executeImportTransfer(sourceUri, sourceFilename, finalMeta, isMoveSelected[0], strategy, scannedKeyToRemoveOnSuccess);
        });
        dialog.show();
    }

    // -- Live Transfer & Progress Dialog ---------------------------------------

    private void executeImportTransfer(Uri sourceUri,
                                       String sourceFilename,
                                       MovieMetadata metadata,
                                       boolean isMove,
                                       MovieImportManager.ConflictStrategy strategy,
                                       String keyToRemoveOnSuccess) {

        String ext = MovieImportManager.getFileExtension(sourceFilename);
        if (!MovieFilenameParser.isSupportedMediaExtension(ext)) {
            Toast.makeText(this, "Rejected: Unsupported or unsafe media format: '" + ext + "'", Toast.LENGTH_LONG).show();
            return;
        }

        String opName = isMove ? "Moving to Pocketfin" : "Copying to Pocketfin";
        PocketfinDialog progressDialog = new PocketfinDialog(this).title(opName).subtitle(sourceFilename).cancelable(false);
        ProgressBlock bar = progressDialog.progress();
        TextBlock statsText = progressDialog.text("Preparing transfer...");
        ButtonBlock[] cancel = new ButtonBlock[1];
        cancel[0] = progressDialog.action("Cancel", ButtonKind.DANGER, () -> {
            importManager.cancelCurrentImport();
            statsText.setText("Cancelling and safely reverting...");
            cancel[0].setEnabled(false);
        });
        progressDialog.onDismiss(() -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        if (detectionManager != null && detectionManager.isKeepScreenOnEnabled()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            progressDialog.keepScreenOn();
        }
        progressDialog.show();

        String rootDest = metadata.mediaType == MovieFilenameParser.MediaType.TV_SHOW
                ? MediaStorageManager.getInstance(this).getTvDir().getAbsolutePath()
                : MediaStorageManager.getInstance(this).getMoviesDir().getAbsolutePath();

        importManager.startImport(sourceUri, sourceFilename, rootDest, metadata, isMove, strategy, new MovieImportManager.ImportListener() {
            @Override
            public void onProgress(MovieImportJournal.ImportRecord record, long bytesWritten, long totalBytes, int percent) {
                bar.setPercent(percent);
                String stat = String.format(Locale.ROOT, "%s / %s (%d%%)",
                        MediaStorageManager.formatBytes(bytesWritten),
                        MediaStorageManager.formatBytes(totalBytes),
                        percent);
                statsText.setText(stat);
            }

            @Override
            public void onSuccess(MovieImportJournal.ImportRecord record, boolean jellyfinRefreshed) {
                progressDialog.dismiss();

                // 1. Remove from scanned downloads list immediately
                if (keyToRemoveOnSuccess != null && scanned.remove(keyToRemoveOnSuccess) != null) {
                    showScanned();
                }

                // 2. Refresh Recent Imports list
                refreshHistoryUI();

                String msg = (isMove ? "Moved to Pocketfin:\n" : "Copied to Pocketfin:\n") + record.destinationPath;
                if (jellyfinRefreshed) msg += "\n(Pocketfin library scan dispatched)";
                Toast.makeText(MovieImportActivity.this, msg, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(MovieImportJournal.ImportRecord record, String errorMessage) {
                progressDialog.dismiss();
                refreshHistoryUI();
                PocketfinDialog failed = new PocketfinDialog(MovieImportActivity.this).title("Import failed");
                failed.text(errorMessage);
                failed.button("OK", ButtonKind.PRIMARY).show();
            }

            @Override
            public void onCancelled(MovieImportJournal.ImportRecord record) {
                progressDialog.dismiss();
                refreshHistoryUI();
                Toast.makeText(MovieImportActivity.this, "Import cancelled.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String getFileExtension(String filename) {
        if (filename == null) return "mkv";
        int dot = filename.lastIndexOf('.');
        if (dot > 0 && dot < filename.length() - 1) {
            return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        return "mkv";
    }








    @Override
    protected void onDestroy() {
        super.onDestroy();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
}
