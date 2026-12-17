package com.fishbowl.app;

import org.tukaani.xz.XZInputStream;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Reads several .xz pieces as one stream, unpacking a few of them side by side. Pieces come out in
 * order, so whatever reads this sees the same bytes as from a single file.
 */
final class ParallelXzInputStream extends InputStream {

    interface Piece {
        InputStream open() throws IOException;
    }

    /** The unpacked size of a piece, see tools/pack-bootstrap.py. */
    private static final int PIECE = 8 * 1024 * 1024;
    /** What one piece being unpacked can take: its output, the decoder's window and some slack. */
    private static final long MEMORY_PER_THREAD = 24L * 1024 * 1024;

    private final Iterator<Piece> pieces;
    private final ExecutorService pool;
    private final ArrayDeque<Future<Buffer>> ahead = new ArrayDeque<>();
    private Buffer current;
    private int position;

    /** As many threads as the phone has processors, fewer where half the app's memory will not do. */
    static int threads(int processors, long maxMemory) {
        return (int) Math.max(1, Math.min(processors, maxMemory / 2 / MEMORY_PER_THREAD));
    }

    ParallelXzInputStream(List<Piece> pieces, int threads) {
        this.pieces = pieces.iterator();
        this.pool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) queueNext();
    }

    private void queueNext() {
        if (!pieces.hasNext()) return;
        Piece piece = pieces.next();
        ahead.add(pool.submit(() -> unpack(piece)));
    }

    private static Buffer unpack(Piece piece) throws IOException {
        Buffer out = new Buffer();
        try (InputStream in = new XZInputStream(piece.open())) {
            byte[] buffer = new byte[65536];
            for (int read; (read = in.read(buffer)) != -1; ) out.write(buffer, 0, read);
        }
        return out;
    }

    /** Whether there is a byte to read, moving on to the next piece when one is used up. */
    private boolean fill() throws IOException {
        while (current == null || position == current.size()) {
            Future<Buffer> next = ahead.poll();
            if (next == null) return false;
            current = null;
            try {
                current = next.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Unpacking was interrupted");
            } catch (ExecutionException e) {
                throw new IOException("Could not unpack a piece of the runtime", e.getCause());
            }
            position = 0;
            queueNext();
        }
        return true;
    }

    @Override
    public int read() throws IOException {
        return fill() ? current.bytes()[position++] & 0xff : -1;
    }

    @Override
    public int read(byte[] target, int offset, int length) throws IOException {
        if (length == 0) return 0;
        if (!fill()) return -1;
        int count = Math.min(length, current.size() - position);
        System.arraycopy(current.bytes(), position, target, offset, count);
        position += count;
        return count;
    }

    @Override
    public void close() {
        pool.shutdownNow();
        ahead.clear();
        current = null;
    }

    /** Gives out its array, to save copying a whole piece. */
    private static final class Buffer extends ByteArrayOutputStream {
        Buffer() {
            super(PIECE);
        }

        byte[] bytes() {
            return buf;
        }
    }
}
