package com.fishbowl.app;

import com.fishbowl.app.ui.ButtonKind;
import com.fishbowl.app.ui.FieldBlock;
import com.fishbowl.app.ui.FolderChip;
import com.fishbowl.app.ui.PocketfinDialog;
import com.fishbowl.app.ui.PocketfinDialogKt;
import com.fishbowl.app.ui.SavedPath;
import com.fishbowl.app.ui.StorageActions;
import com.fishbowl.app.ui.StorageDrive;
import com.fishbowl.app.ui.StorageUi;
import com.fishbowl.app.ui.StorageViews;
import com.fishbowl.app.ui.Tone;
import com.termux.R;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class JellyfinStorageActivity extends AppCompatActivity implements StorageActions {


    private SharedPreferences prefs;
    private final StorageUi ui = new StorageUi();
    private String activeSelectedPath = "/storage/emulated/0/PocketfinMedia/Movies";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<Intent> folderPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri treeUri = result.getData().getData();
                    if (treeUri != null) {
                        try {
                            getContentResolver().takePersistableUriPermission(
                                    treeUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            );
                        } catch (Throwable ignored) {}

                        String resolved = StorageDriveHelper.resolveTreeUriToPath(this, treeUri);
                        if (resolved != null && !resolved.trim().isEmpty()) {
                            resolved = StorageDriveHelper.normalizeStoragePath(resolved);
                            setActivePath(resolved, true);
                            refreshUI();
                            StorageDriveHelper.PathVerification ver = StorageDriveHelper.verifyPath(this, resolved);
                            if (ver.isUsbStorage && !ver.posixAccessible) {
                                PocketfinDialog d = new PocketfinDialog(this).title("External USB Storage Notice");
                                d.text("Storage Access Framework (SAF) permission granted for:\n\n" + resolved +
                                                "\n\nImportant: On standard Android 11+ devices, Android's security sandbox (SELinux/Scoped Storage) allows Java apps to view external USB drives via SAF, but blocks native Linux processes like Jellyfin and FFmpeg from accessing USB paths directly via POSIX.\n\nRecommended: For seamless playback, store media in Internal Storage (/storage/emulated/0/PocketfinMedia/Movies).");
                                d.button("Keep USB path");
                                d.button("Switch to internal", ButtonKind.PRIMARY, () -> {
                                            String internalPath = "/storage/emulated/0/PocketfinMedia/Movies";
                                            setActivePath(internalPath, true);
                                            refreshUI();
                                        });
                                d.show();
                            } else {
                                Toast.makeText(this, "SAF Granted: " + resolved, Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            PocketfinDialog d = new PocketfinDialog(this).title("Virtual Cloud Storage (On Hold)");
                            d.text("The selected location (" + treeUri.getLastPathSegment() + ") is hosted by a virtual DocumentProvider (e.g. Google Drive, Nextcloud, or RSAF). Jellyfin requires direct POSIX filesystem paths. Cloud and drive root mapping are currently in beta testing mode and on hold.");
                            d.button("OK", ButtonKind.PRIMARY);
                            d.show();
                        }
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);
        setupSystemBars();

        prefs = getSharedPreferences("fishbowl_storage", MODE_PRIVATE);
        String savedLast = prefs.getString("last_selected_path", null);
        if (savedLast != null && !savedLast.trim().isEmpty()) {
            activeSelectedPath = StorageDriveHelper.normalizeStoragePath(savedLast);
            if (!activeSelectedPath.equals(savedLast)) {
                prefs.edit().putString("last_selected_path", activeSelectedPath).apply();
            }
        } else {
            activeSelectedPath = "/storage/emulated/0/PocketfinMedia/Movies";
        }

        setContentView(buildView());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUI();
    }

    private void setupSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controllerCompat = new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        boolean light = !PocketfinDialogKt.systemIsDark();
        controllerCompat.setAppearanceLightStatusBars(light);
        controllerCompat.setAppearanceLightNavigationBars(light);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
    }

    private View buildView() {
        return StorageViews.storage(this, ui, this);
    }

    @Override
    public void close() {
        finish();
    }

    @Override
    public void grantAccess() {
        requestStoragePermission();
    }

    @Override
    public void enterPath() {
        showCustomPathDialog(activeSelectedPath);
    }

    @Override
    public void copyActivePath() {
        copyPathToClipboard(activeSelectedPath);
    }

    @Override
    public void openWebUi() {
        startActivity(new Intent(this, JellyfinWebActivity.class));
    }

    @Override
    public void purgeOrphans() {
        Toast.makeText(this, "Scanning and purging orphan folders...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            MediaStorageManager.OrphanFolderReport rep = MediaStorageManager.getInstance(this).cleanupOrphanMediaFolders();
            runOnUiThread(() -> {
                String msg = "Purged " + rep.foldersDeleted + " empty folder(s) (" + rep.filesDeleted + " orphan metadata files removed)";
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                refreshUI();
            });
        }).start();
    }

    @Override
    public void selectPath(String path) {
        setActivePath(path, true);
    }

    @Override
    public void browseFolder() {
        openFolderPicker();
    }

    @Override
    public void removeSaved(String path) {
        removeSavedFolder(path);
    }





    private void refreshUI() {
        ui.setHasPermission(checkStoragePermission());
        updateActivePathVerification();
        renderDrives();
        renderSavedFolders();
    }

    private void updateActivePathVerification() {
        ui.setActivePath(activeSelectedPath);

        {
            StorageDriveHelper.PathVerification ver = StorageDriveHelper.verifyPath(this, activeSelectedPath);
            if (ver.isSafVerified && !ver.posixAccessible) {
                ui.setActiveStatus("SAF GRANTED BUT POSIX BLOCKED (" + ver.mediaFileCount + " media files detected via SAF)\n" +
                        "Warning: Android Scoped Storage blocks native Jellyfin from reading external USB paths directly. Media library will fail to scan.");
                ui.setActiveTone(Tone.BAD);
            } else if (ver.isAppSpecific && ver.posixAccessible) {
                ui.setActiveStatus("VERIFIED APP DATA STORAGE (" + ver.mediaFileCount + " media files, " + ver.itemCount + " items) - 100% Native Jellyfin Access");
                ui.setActiveTone(Tone.GOOD);
            } else if (!ver.exists) {
                ui.setActiveStatus("FOLDER NOT DETECTED (Directory not found on disk. Grant access via BROWSE SAF or use Internal Storage)");
                ui.setActiveTone(Tone.WARNING);
            } else if (ver.hasPermissionError || !ver.canRead || !ver.posixAccessible) {
                ui.setActiveStatus("SELINUX PERMISSION BLOCKED (Android blocks native Jellyfin from reading this path. Use Internal Storage /storage/emulated/0/PocketfinMedia/)");
                ui.setActiveTone(Tone.BAD);
            } else if (ver.mediaFileCount == 0 && ver.itemCount == 0) {
                ui.setActiveStatus("EMPTY FOLDER DETECTED (0 media files found - Jellyfin library will be empty)");
                ui.setActiveTone(Tone.WARNING);
            } else if (ver.mediaFileCount == 0) {
                ui.setActiveStatus("NO MEDIA FILES DETECTED (" + ver.itemCount + " items inside, but no video/audio files found)");
                ui.setActiveTone(Tone.WARNING);
            } else {
                ui.setActiveStatus("VERIFIED FOR JELLYFIN (" + ver.mediaFileCount + " media files detected, " + ver.itemCount + " items - Native POSIX Ready)");
                ui.setActiveTone(Tone.GOOD);
            }
        }
    }

    private void renderDrives() {
        List<StorageDrive> out = new ArrayList<>();
        for (StorageDriveHelper.DriveInfo drive : StorageDriveHelper.getMountedDrives(this)) {
            String typeStr = drive.isPrimary ? "Internal" : (drive.isRemovable ? "USB / OTG" : "Storage");
            boolean isInUse = activeSelectedPath != null && activeSelectedPath.startsWith(drive.rootPath);
            String capacity = null;
            float used = 0f;
            if (drive.totalBytes > 0) {
                capacity = StorageDriveHelper.formatCapacity(drive.freeBytes, drive.totalBytes);
                used = (float) Math.max(0, drive.totalBytes - drive.freeBytes) / drive.totalBytes;
                used = Math.max(0.02f, Math.min(1.0f, used));
            }
            List<FolderChip> chips = new ArrayList<>();
            for (String folder : drive.mediaFolders) {
                String fullFolder = drive.rootPath + "/" + folder;
                    String displayLabel;
                    if ("PocketfinMedia".equalsIgnoreCase(folder)) {
                        displayLabel = "All Media";
                    } else if (folder.startsWith("PocketfinMedia/")) {
                        displayLabel = folder.substring("PocketfinMedia/".length());
                    } else if (folder.contains("dev.waadarsh.pocketfin/files")) {
                        displayLabel = "App Data";
                    } else {
                        displayLabel = folder;
                    }
                    chips.add(new FolderChip(displayLabel, fullFolder, fullFolder.equalsIgnoreCase(activeSelectedPath)));
            }
            out.add(new StorageDrive(drive.name, typeStr, drive.rootPath, isInUse, capacity, used, chips));
        }
        ui.setDrives(out);
    }

    private void renderSavedFolders() {
        Set<String> rawSavedSet = prefs.getStringSet("saved_folders", new HashSet<>());
        Set<String> normalizedSet = new LinkedHashSet<>();
        boolean migrationNeeded = false;
        for (String s : rawSavedSet) {
            String norm = StorageDriveHelper.normalizeStoragePath(s);
            normalizedSet.add(norm);
            if (!norm.equals(s)) migrationNeeded = true;
        }
        if (migrationNeeded) {
            prefs.edit().putStringSet("saved_folders", normalizedSet).apply();
        }

        List<String> list = new ArrayList<>(normalizedSet);
        Collections.sort(list);

        List<SavedPath> out = new ArrayList<>();
        for (String path : list) {
            StorageDriveHelper.PathVerification vCheck = StorageDriveHelper.verifyPath(this, path);
            String status;
            Tone tone;
            if (vCheck.isSafVerified && !vCheck.posixAccessible) {
                status = vCheck.mediaFileCount + " media files (SAF only - POSIX blocked for Jellyfin)";
                tone = Tone.WARNING;
            } else if (vCheck.isAppSpecific && vCheck.posixAccessible) {
                status = vCheck.mediaFileCount + " media files (App Data - Native Access)";
                tone = Tone.GOOD;
            } else if (!vCheck.exists) {
                status = "Not detected on disk (Grant SAF or verify path)";
                tone = Tone.WARNING;
            } else if (vCheck.hasPermissionError || !vCheck.canRead || !vCheck.posixAccessible) {
                status = "Permission blocked by SELinux / Scoped Storage";
                tone = Tone.BAD;
            } else if (vCheck.mediaFileCount == 0) {
                status = "0 media files detected";
                tone = Tone.WARNING;
            } else {
                status = vCheck.mediaFileCount + " media files verified (" + vCheck.itemCount + " items)";
                tone = Tone.GOOD;
            }
            out.add(new SavedPath(path, status, tone));
        }
        ui.setSaved(out);
    }

    private void setActivePath(String path, boolean saveHistory) {
        if (path == null || path.trim().isEmpty()) return;
        activeSelectedPath = StorageDriveHelper.normalizeStoragePath(path.trim());
        prefs.edit().putString("last_selected_path", activeSelectedPath).apply();

        if (saveHistory) {
            Set<String> rawSet = prefs.getStringSet("saved_folders", new HashSet<>());
            Set<String> set = new LinkedHashSet<>();
            for (String s : rawSet) {
                set.add(StorageDriveHelper.normalizeStoragePath(s));
            }
            set.add(activeSelectedPath);
            prefs.edit().putStringSet("saved_folders", set).apply();
        }

        updateActivePathVerification();
        renderDrives();
        renderSavedFolders();
        Toast.makeText(this, "Active path updated", Toast.LENGTH_SHORT).show();
    }

    private void removeSavedFolder(String path) {
        String normPath = StorageDriveHelper.normalizeStoragePath(path);
        Set<String> rawSet = prefs.getStringSet("saved_folders", new HashSet<>());
        Set<String> set = new LinkedHashSet<>();
        for (String s : rawSet) {
            String norm = StorageDriveHelper.normalizeStoragePath(s);
            if (!norm.equalsIgnoreCase(normPath)) {
                set.add(norm);
            }
        }
        prefs.edit().putStringSet("saved_folders", set).apply();
        renderSavedFolders();
    }

    private void copyPathToClipboard(String path) {
        final String normalizedPath = StorageDriveHelper.normalizeStoragePath(path);
        StorageDriveHelper.PathVerification ver = StorageDriveHelper.verifyPath(this, normalizedPath);

        if (!ver.exists) {
            PocketfinDialog d = new PocketfinDialog(this).title("Folder Not Found");
            d.text("The directory:\n" + normalizedPath + "\ndoes not exist on disk. If you add this path to Jellyfin, library indexing will fail.\n\nDo you still want to copy this path?");
            d.button("Cancel");
            d.button("Copy anyway", ButtonKind.PRIMARY, () -> doCopy(normalizedPath));
            d.show();
            return;
        }

        if (ver.isSafVerified && !ver.posixAccessible) {
            PocketfinDialog d = new PocketfinDialog(this).title("External USB Storage - POSIX Blocked");
            d.text("This folder is verified via Android Storage Access Framework (SAF), but Android Scoped Storage blocks native Linux processes like Jellyfin from reading files directly at:\n\n" + normalizedPath +
                            "\n\nIf you paste this path into Jellyfin, Jellyfin will report:\n'Could not find a part of the path'.\n\nRecommended: Use Internal Storage (/storage/emulated/0/PocketfinMedia/Movies) for full native POSIX compatibility.");
            d.button("Cancel");
            d.button("Switch to internal", ButtonKind.PLAIN, () -> {
                        String internalPath = "/storage/emulated/0/PocketfinMedia/Movies";
                        setActivePath(internalPath, true);
                        doCopy(internalPath);
                        refreshUI();
            });
            d.button("Copy anyway", ButtonKind.PRIMARY, () -> doCopy(normalizedPath));
            d.show();
            return;
        }

        if (ver.hasPermissionError || !ver.canRead || !ver.posixAccessible) {
            PocketfinDialog d = new PocketfinDialog(this).title("SELinux Permission Warning");
            d.text("Android security (SELinux / Scoped Storage) blocks native processes like Jellyfin from reading files at this path:\n\n" + normalizedPath + "\n\nIf you add this path to Jellyfin, your library will be EMPTY.\n\nRecommended: Use Internal Storage (/storage/emulated/0/PocketfinMedia/Movies).");
            d.button("Cancel");
            d.button("Switch to internal", ButtonKind.PLAIN, () -> {
                        String internalPath = "/storage/emulated/0/PocketfinMedia/Movies";
                        setActivePath(internalPath, true);
                        doCopy(internalPath);
                        refreshUI();
            });
            d.button("Copy anyway", ButtonKind.PRIMARY, () -> doCopy(normalizedPath));
            d.show();
            return;
        }

        if (ver.mediaFileCount == 0) {
            PocketfinDialog d = new PocketfinDialog(this).title("Empty Folder Warning");
            d.text("No video or audio files (.mp4, .mkv, .mp3, etc.) were detected in:\n\n" + normalizedPath + "\n\nIf you add this folder to Jellyfin now, the library will be EMPTY.\n\nPlease place your media files inside this folder before scanning in Jellyfin.\n\nDo you want to copy the path anyway?");
            d.button("Cancel");
            d.button("Copy anyway", ButtonKind.PRIMARY, () -> doCopy(normalizedPath));
            d.show();
            return;
        }

        doCopy(normalizedPath);
    }

    private void doCopy(String path) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Media Path", path);
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
        }

        ui.setCopied(true);
        mainHandler.removeCallbacksAndMessages(null);
        mainHandler.postDelayed(() -> ui.setCopied(false), 2000);
        Toast.makeText(this, "Copied for Jellyfin: " + path, Toast.LENGTH_SHORT).show();
    }

    private void showCustomPathDialog(String initialPath) {
        PocketfinDialog d = new PocketfinDialog(this).title("Enter media path");
        d.text("Enter or paste any internal or external folder path for Jellyfin.");
        String prefilled = initialPath != null ? StorageDriveHelper.normalizeStoragePath(initialPath) : "/storage/emulated/0/";
        FieldBlock input = d.field("Folder path", prefilled);
        d.text("Example: /storage/emulated/0/PocketfinMedia/Movies");
        d.button("Cancel");
        d.button("Select path", ButtonKind.PRIMARY, () -> {
            String entered = input.getValue().trim();
            if (!entered.isEmpty()) {
                String path = StorageDriveHelper.normalizeStoragePath(entered);
                if (path.contains("..") || path.contains("\0") || !path.startsWith("/")) {
                    Toast.makeText(this, "Invalid storage path. Must be an absolute path under /storage/ without '..'", Toast.LENGTH_SHORT).show();
                    return;
                }
                File rawDir = new File(path);
                File dir;
                String canonicalPath;
                try {
                    dir = rawDir.getCanonicalFile();
                    canonicalPath = dir.getCanonicalPath();
                } catch (Throwable t) {
                    Toast.makeText(this, "Invalid storage path resolution", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean isAllowedCanonical = canonicalPath.startsWith("/storage/") ||
                        canonicalPath.startsWith("/sdcard") ||
                        canonicalPath.startsWith("/data/data/dev.waadarsh.pocketfin") ||
                        canonicalPath.startsWith("/data/user/0/dev.waadarsh.pocketfin");
                if (!isAllowedCanonical || canonicalPath.contains("\0") || path.contains("..")) {
                    Toast.makeText(this, "Invalid storage path. Must be an absolute path under /storage/ without '..'", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!dir.exists()) {
                    try {
                        dir.mkdirs();
                    } catch (Throwable ignored) {}
                }
                setActivePath(canonicalPath, true);
                refreshUI();
                StorageDriveHelper.PathVerification ver = StorageDriveHelper.verifyPath(this, canonicalPath);
                if (!ver.exists) {
                    Toast.makeText(this, "Notice: Directory does not exist on disk.", Toast.LENGTH_SHORT).show();
                } else if (ver.isSafVerified && !ver.posixAccessible) {
                    Toast.makeText(this, "Notice: SAF granted, but Android Scoped Storage blocks native Jellyfin from reading external USB paths.", Toast.LENGTH_LONG).show();
                } else if (ver.hasPermissionError || !ver.canRead || !ver.posixAccessible) {
                    Toast.makeText(this, "Notice: Android SELinux blocks native Jellyfin from reading this path.", Toast.LENGTH_LONG).show();
                } else if (ver.mediaFileCount == 0) {
                    Toast.makeText(this, "Path selected: 0 media files detected in this folder.", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Path selected (" + ver.mediaFileCount + " media files detected - Native POSIX Ready)", Toast.LENGTH_SHORT).show();
                }
            }
        });
        d.show();
    }

    private void openFolderPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        folderPickerLauncher.launch(intent);
    }

    private boolean checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Throwable e) {
                try {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    startActivity(intent);
                } catch (Throwable ignored) {}
            }
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, 101);
        }
    }










}
