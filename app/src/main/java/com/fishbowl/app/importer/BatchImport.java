package com.fishbowl.app.importer;

import java.util.ArrayList;
import java.util.List;

/**
 * Imports a list of files one after another and keeps count. A file that fails does not stop the
 * rest. Every method is called on the main thread.
 */
public final class BatchImport {

    public enum Result { DONE, SKIPPED, FAILED, CANCELLED }

    /** Imports one file and reports to {@link Callback}. */
    public interface Engine {
        void start(ImportPlanner.Item item, Callback callback);
        void cancel();
    }

    public interface Callback {
        void progress(long bytes);
        void finished(Result result, String error);
    }

    public interface Listener {
        void changed(BatchImport batch);
    }

    private final Engine engine;
    private final List<ImportPlanner.Item> items;
    private final long totalBytes;
    private final List<ImportPlanner.Item> imported = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();
    private Listener listener;
    private Listener watcher;
    private int index;
    private long finishedBytes;
    private long currentBytes;
    private int skipped;
    private int failed;
    private boolean cancelled;
    private boolean finished;

    public BatchImport(Engine engine, List<ImportPlanner.Item> items) {
        this.engine = engine;
        this.items = new ArrayList<>(items);
        this.totalBytes = ImportPlanner.bytes(items);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** A second listener that stays when the screen goes away, for the notification. */
    public void setWatcher(Listener watcher) {
        this.watcher = watcher;
    }

    public void start() {
        next();
    }

    public void cancel() {
        if (finished || cancelled) return;
        cancelled = true;
        engine.cancel();
        changed();
    }

    private void next() {
        if (cancelled || index >= items.size()) {
            finished = true;
            changed();
            return;
        }
        final ImportPlanner.Item item = items.get(index);
        currentBytes = 0;
        changed();
        engine.start(item, new Callback() {
            @Override
            public void progress(long bytes) {
                currentBytes = bytes;
                changed();
            }

            @Override
            public void finished(Result result, String error) {
                if (result == Result.DONE) {
                    imported.add(item);
                } else if (result == Result.SKIPPED) {
                    skipped++;
                    problems.add(item.name + ": already in the library, skipped");
                } else if (result == Result.FAILED) {
                    failed++;
                    problems.add(item.name + ": " + error);
                } else {
                    cancelled = true;
                }
                finishedBytes += item.size;
                currentBytes = 0;
                index++;
                next();
            }
        });
    }

    private void changed() {
        if (listener != null) listener.changed(this);
        if (watcher != null) watcher.changed(this);
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public int total() {
        return items.size();
    }

    /** The file being imported, counting from 1. */
    public int position() {
        return Math.min(index + 1, items.size());
    }

    public String currentName() {
        return index < items.size() ? items.get(index).name : "";
    }

    public int percent() {
        if (totalBytes <= 0) return 0;
        return (int) Math.min(100, (finishedBytes + currentBytes) * 100 / totalBytes);
    }

    public List<ImportPlanner.Item> imported() {
        return imported;
    }

    public int skipped() {
        return skipped;
    }

    public int failed() {
        return failed;
    }

    /** Files never started because the import was cancelled. */
    public int notStarted() {
        return items.size() - imported.size() - skipped - failed;
    }

    public List<String> problems() {
        return problems;
    }

    /** One line for a finished import: "3 of 4 copied · 1 failed". */
    public String summary(boolean move) {
        String text = imported.size() + " of " + total() + (move ? " moved" : " copied");
        if (skipped > 0) text += " · " + skipped + " skipped";
        if (failed > 0) text += " · " + failed + " failed";
        if (cancelled) text += " · cancelled";
        return text;
    }
}
