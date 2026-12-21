package com.dframework.sig;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.CancellationException;

/**
 * Works out a file's hashes, reading it once, a chunk at a time, so a
 * many-gigabyte download never has to fit in memory. The file is opened
 * read-only. One hasher does one run at a time; {@link #cancel} stops it
 * between chunks, from any thread.
 */
public final class FileHasher {

    /** How much is read at a time: 1 MiB. */
    public static final int CHUNK = 1 << 20;

    /** Told how far the run has got, after each chunk. */
    @FunctionalInterface
    public interface Progress {
        void read(long bytesRead, long size);
    }

    private final int chunk;
    private volatile boolean cancelled;

    public FileHasher() {
        this(CHUNK);
    }

    /** For tests: a smaller chunk, so a small file takes several. */
    FileHasher(int chunk) {
        this.chunk = chunk;
    }

    /**
     * Hashes {@code file} with every one of {@code algorithms}, reading it once.
     *
     * @return each algorithm's hash, in lower-case hex
     * @throws CancellationException if {@link #cancel} was called: there is no partial result
     * @throws IOException           if the file can't be read
     */
    public Map<HashAlgorithm, String> hash(Path file, Collection<HashAlgorithm> algorithms, Progress progress)
            throws IOException {
        cancelled = false;
        Map<HashAlgorithm, MessageDigest> digests = new EnumMap<>(HashAlgorithm.class);
        for (HashAlgorithm a : algorithms) {
            digests.put(a, digest(a));
        }
        long size = Files.size(file);
        long read = 0;
        byte[] buffer = new byte[chunk];
        progress.read(0, size);
        try (InputStream in = Files.newInputStream(file, StandardOpenOption.READ)) {
            int n;
            while ((n = in.readNBytes(buffer, 0, buffer.length)) > 0) {
                if (cancelled || Thread.currentThread().isInterrupted()) {
                    throw new CancellationException("Cancelled");
                }
                for (MessageDigest d : digests.values()) {
                    d.update(buffer, 0, n);
                }
                read += n;
                progress.read(read, Math.max(size, read));
            }
        }
        if (cancelled) {
            throw new CancellationException("Cancelled");
        }
        Map<HashAlgorithm, String> hashes = new EnumMap<>(HashAlgorithm.class);
        digests.forEach((a, d) -> hashes.put(a, HexFormat.of().formatHex(d.digest())));
        return hashes;
    }

    /** Hashes {@code file} with one algorithm. */
    public String hash(Path file, HashAlgorithm algorithm, Progress progress) throws IOException {
        return hash(file, java.util.List.of(algorithm), progress).get(algorithm);
    }

    /** Stops the run between chunks. */
    public void cancel() {
        cancelled = true;
    }

    /** Hashes some bytes, for small things such as tests and a pasted text. */
    public static String hash(byte[] bytes, HashAlgorithm algorithm) {
        return HexFormat.of().formatHex(digest(algorithm).digest(bytes));
    }

    private static MessageDigest digest(HashAlgorithm a) {
        try {
            return MessageDigest.getInstance(a.javaName());
        } catch (NoSuchAlgorithmException e) {
            // Every Java 21 has all of them (they're required, or in the default provider).
            throw new IllegalStateException(a.javaName() + " isn't available in this Java", e);
        }
    }
}
