package com.dframework.office.recovery;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.office.recovery.Found.State;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.security.DigestInputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One copy, with what's remembered about it in the same file, so that they can't get out of step: {@value #MAGIC}, a format number,
 * the length and SHA-256 of what's remembered, that as JSON, the work, and the SHA-256 of everything before. Whoever reads one
 * trusts nothing in it.
 */
final class RecoveryFile {

    static final String MAGIC = "DFramework recovery copy\n";
    /** Give this another number when the file changes, so that a version that doesn't know it leaves it alone. */
    static final int FORMAT = 1;
    /** The most there can be to remember, in bytes. */
    static final int MOST_DETAILS = 8 << 20;
    /** The largest file that's read. */
    static final long MOST_BYTES = 600L << 20;
    private static final int DIGEST = 32;

    private RecoveryFile() {
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every Java has it
        }
    }

    /** Stops when there's no more room. */
    private static final class Room extends FilterOutputStream {
        private long left;

        Room(OutputStream out, long left) {
            super(out);
            this.left = left;
        }

        private void take(int many) throws RecoveryFull {
            left -= many;
            if (left < 0) {
                throw new RecoveryFull();
            }
        }

        @Override
        public void write(int one) throws IOException {
            take(1);
            out.write(one);
        }

        @Override
        public void write(byte[] some, int from, int length) throws IOException {
            take(length);
            out.write(some, from, length);
        }
    }

    /** @param room the most bytes it can be */
    static void write(Copy copy, Instant made, OutputStream to, long room) throws IOException {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("program", copy.program());
        all.put("name", copy.name());
        all.put("made", made.toString());
        if (copy.file() != null) {
            all.put("file", copy.file().toString());
        }
        if (copy.when() != null) {
            all.put("when", copy.when().toString());
        }
        all.put("details", copy.details().get());
        byte[] details = Json.write(all).getBytes(StandardCharsets.UTF_8);
        if (details.length > MOST_DETAILS) {
            throw new IOException("There's too much to remember about it.");
        }
        MessageDigest digest = digest();
        DigestOutputStream summed = new DigestOutputStream(new Room(to, room), digest);
        DataOutputStream out = new DataOutputStream(summed);
        out.write(MAGIC.getBytes(StandardCharsets.US_ASCII));
        out.writeInt(FORMAT);
        out.writeInt(details.length);
        out.write(digest().digest(details));
        out.write(details);
        BufferedOutputStream work = new BufferedOutputStream(new FilterOutputStream(out) {
            @Override
            public void write(byte[] some, int from, int length) throws IOException {
                out.write(some, from, length);
            }

            @Override
            public void close() throws IOException {
                flush();   // there's more to come
            }
        }, 1 << 16);
        copy.contents().to(work);
        work.flush();
        out.flush();
        summed.on(false);
        out.write(digest.digest());
        out.flush();
    }

    /** What a file says at its start. The work itself is only checked when it's opened. */
    static Found look(Path path) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            return look(path, in);
        } catch (IOException | JsonException | DateTimeException | InvalidPathException | ClassCastException | NullPointerException e) {
            return unknown(path, State.DAMAGED);
        }
    }

    private static Found unknown(Path path, State state) {
        FileTime when = Recovery.when(path);
        return new Found(path, state, "", "", null, null, when == null ? Instant.EPOCH : when.toInstant(), Map.of());
    }

    private static Found look(Path path, DataInputStream in) throws IOException, JsonException {
        byte[] magic = in.readNBytes(MAGIC.length());
        if (!Arrays.equals(magic, MAGIC.getBytes(StandardCharsets.US_ASCII))) {
            return unknown(path, State.DAMAGED);
        }
        if (in.readInt() != FORMAT) {
            return unknown(path, State.OTHER_VERSION);
        }
        int length = in.readInt();
        byte[] sum = in.readNBytes(DIGEST);
        if (length < 0 || length > MOST_DETAILS) {
            return unknown(path, State.DAMAGED);
        }
        byte[] details = in.readNBytes(length);
        if (!Arrays.equals(sum, digest().digest(details))) {
            return unknown(path, State.DAMAGED);
        }
        Map<?, ?> all = (Map<?, ?>) Json.parse(new String(details, StandardCharsets.UTF_8));
        String file = (String) all.get("file");
        String when = (String) all.get("when");
        return new Found(path, State.GOOD, (String) all.get("program"), (String) all.get("name"), file == null ? null : Path.of(file),
                when == null ? null : FileTime.from(Instant.parse(when)), Instant.parse((String) all.get("made")), (Map<?, ?>) all.get("details"));
    }

    /** The work in a file, or an exception if any of the file isn't as it was written. */
    static byte[] work(Path path) throws IOException {
        long size = Files.size(path);
        if (size > MOST_BYTES) {
            throw new IOException("This recovery copy is too large to open.");
        }
        MessageDigest digest = digest();
        try (DataInputStream in = new DataInputStream(new DigestInputStream(new BufferedInputStream(Files.newInputStream(path), 1 << 16), digest))) {
            in.readNBytes(MAGIC.length() + Integer.BYTES);   // read, not skipped, to be in the sum
            int length = in.readInt();
            long work = size - MAGIC.length() - 2 * Integer.BYTES - DIGEST - length - DIGEST;
            if (length < 0 || length > MOST_DETAILS || work < 0) {
                throw damaged();
            }
            in.readNBytes(DIGEST + length);
            byte[] all = in.readNBytes((int) work);
            byte[] sum = digest.digest();
            if (!Arrays.equals(sum, in.readNBytes(DIGEST))) {
                throw damaged();
            }
            return all;
        } catch (EOFException e) {
            throw damaged();
        }
    }

    private static IOException damaged() {
        return new IOException("This recovery copy is damaged, so it can't be opened.");
    }
}
