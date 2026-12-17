package com.fishbowl.app.importer;

import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BatchImportTest {

    /** Holds each file until the test says how it ended. */
    private static final class FakeEngine implements BatchImport.Engine {
        final List<String> started = new ArrayList<>();
        BatchImport.Callback current;
        boolean cancelled;

        @Override
        public void start(ImportPlanner.Item item, BatchImport.Callback callback) {
            started.add(item.name);
            current = callback;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }
    }

    private static ImportPlanner.Item item(String name) {
        return ImportPlanner.item("file:///x/" + name, name, "/x/" + name, 100, 0);
    }

    private static BatchImport batch(FakeEngine engine) {
        BatchImport batch = new BatchImport(engine, Arrays.asList(item("a.mkv"), item("b.mkv"), item("c.mkv")));
        batch.start();
        return batch;
    }

    @Test
    public void importsOneAtATimeAndAFailureDoesNotStopTheRest() {
        FakeEngine engine = new FakeEngine();
        BatchImport batch = batch(engine);
        Assert.assertEquals(1, engine.started.size());

        engine.current.progress(50);
        Assert.assertEquals(16, batch.percent());
        engine.current.finished(BatchImport.Result.FAILED, "no space");
        engine.current.finished(BatchImport.Result.SKIPPED, null);
        engine.current.finished(BatchImport.Result.DONE, null);

        Assert.assertTrue(batch.isFinished());
        Assert.assertEquals(3, engine.started.size());
        Assert.assertEquals(1, batch.imported().size());
        Assert.assertEquals(1, batch.failed());
        Assert.assertEquals(1, batch.skipped());
        Assert.assertEquals("a.mkv: no space", batch.problems().get(0));
        Assert.assertEquals(100, batch.percent());
    }

    @Test
    public void cancelStopsBeforeTheNextFile() {
        FakeEngine engine = new FakeEngine();
        BatchImport batch = batch(engine);
        engine.current.finished(BatchImport.Result.DONE, null);

        batch.cancel();
        engine.current.finished(BatchImport.Result.CANCELLED, null);

        Assert.assertTrue(engine.cancelled);
        Assert.assertTrue(batch.isFinished());
        Assert.assertEquals(2, engine.started.size());
        Assert.assertEquals(2, batch.notStarted());
    }

    @Test
    public void theWatcherStaysAndTheSummaryCountsEveryOutcome() {
        FakeEngine engine = new FakeEngine();
        BatchImport batch = new BatchImport(engine, Arrays.asList(item("a.mkv"), item("b.mkv"), item("c.mkv")));
        final int[] seen = {0};
        batch.setWatcher(current -> seen[0]++);
        batch.setListener(null);
        batch.start();
        engine.current.finished(BatchImport.Result.DONE, null);
        engine.current.finished(BatchImport.Result.FAILED, "no space");
        engine.current.finished(BatchImport.Result.CANCELLED, null);

        Assert.assertTrue(seen[0] >= 4);
        Assert.assertEquals("1 of 3 moved · 1 failed · cancelled", batch.summary(true));
    }
}
