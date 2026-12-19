package com.fishbowl.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.junit.Test;
import org.tukaani.xz.LZMA2Options;
import org.tukaani.xz.XZOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class ParallelXzInputStreamTest {

    private static ParallelXzInputStream.Piece piece(byte[] data) throws IOException {
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (XZOutputStream out = new XZOutputStream(packed, new LZMA2Options(1))) {
            out.write(data);
        }
        byte[] bytes = packed.toByteArray();
        return () -> new ByteArrayInputStream(bytes);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[1000];
        for (int read; (read = in.read(buffer)) != -1; ) out.write(buffer, 0, read);
        return out.toByteArray();
    }

    @Test
    public void givesThePiecesBackInOrder() throws Exception {
        byte[] data = new byte[100_000];
        new Random(1).nextBytes(data);
        List<ParallelXzInputStream.Piece> pieces = new ArrayList<>();
        for (int start = 0; start < data.length; start += 7_000) {
            pieces.add(piece(Arrays.copyOfRange(data, start, Math.min(data.length, start + 7_000))));
        }
        for (int threads : new int[]{1, 4, 40}) {
            try (InputStream in = new ParallelXzInputStream(pieces, threads)) {
                assertArrayEquals(data, readAll(in));
            }
        }
    }

    @Test(expected = IOException.class)
    public void reportsADamagedPiece() throws Exception {
        List<ParallelXzInputStream.Piece> pieces = new ArrayList<>();
        pieces.add(piece(new byte[100]));
        pieces.add(() -> new ByteArrayInputStream(new byte[100]));
        try (InputStream in = new ParallelXzInputStream(pieces, 2)) {
            readAll(in);
        }
    }

    @Test
    public void usesTheProcessorsThatFitInMemory() {
        assertEquals(4, ParallelXzInputStream.threads(4, 512L << 20));
        assertEquals(8, ParallelXzInputStream.threads(8, 512L << 20));
        assertEquals(5, ParallelXzInputStream.threads(8, 256L << 20));
        assertEquals(1, ParallelXzInputStream.threads(8, 32L << 20));
    }

    /** The files that are really shipped: every piece opens, and together they are one whole tar. */
    @Test
    public void theShippedBundleIsAWholeTar() throws Exception {
        File[] files = new File(System.getProperty("runtime.dir", "build/generated/runtime")).listFiles((dir, name) ->
                name.startsWith("jellyfin-bootstrap.tar.") && name.endsWith(".xz"));
        Arrays.sort(files);
        List<ParallelXzInputStream.Piece> pieces = new ArrayList<>();
        for (File file : files) pieces.add(() -> new java.io.FileInputStream(file));

        int entries = 0;
        boolean jellyfin = false;
        List<String> leftovers = new ArrayList<>();
        try (TarArchiveInputStream tar = new TarArchiveInputStream(new ParallelXzInputStream(pieces, 4))) {
            for (TarArchiveEntry entry; (entry = tar.getNextEntry()) != null; ) {
                entries++;
                jellyfin |= entry.getName().endsWith("lib/jellyfin/jellyfin.dll");
                String name = entry.getName();
                if (!entry.isDirectory() && (name.endsWith(".a") || name.contains("/9.0.") || name.contains("installed-tests/")
                        || name.contains("var/lib/dpkg/") || name.contains("var/lib/apt/")
                        || (name.contains("lib/dotnet/") && name.endsWith(".h"))
                        || name.matches(".*/jellyfin-web/.*noto-sans-(hk|jp|kr|sc|tc)-.*")
                        || name.endsWith("subtitles-octopus-worker-legacy.js")
                        || name.matches("(\\./)?bin/.+") || name.endsWith("lib/libpython3.14.so"))) {
                    leftovers.add(name);
                }
            }
        }
        assertTrue("only " + entries + " entries", entries > 2000);
        assertTrue("slimmed away, but shipped: " + leftovers, leftovers.isEmpty());
        assertTrue(jellyfin);
    }
}
