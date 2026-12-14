package com.dframework.os;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;

/**
 * The runs OS Commander remembers between sessions, in a file of its own: one
 * JSON object to a line, as the audit log has, and readable only by its owner
 * where the system can say so. What the commands printed isn't in it.
 *
 * <p>The audit log is separate, and clearing this never touches it.
 *
 * <p>The file is read afresh each time, so the Swing and JavaFX applications
 * can share it. It's small, but it is a file: call this off the user-interface
 * thread where it might matter.
 */
public final class RunHistory {

    private final Path file;

    public RunHistory(Path file) {
        this.file = file;
    }

    /** The runs remembered, newest first. Lines that make no sense are skipped. */
    public synchronized List<PastRun> runs() throws IOException {
        List<PastRun> runs = new ArrayList<>();
        try {
            // Decoded leniently: one bad byte shouldn't lose the rest.
            for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\n")) {
                try {
                    PastRun.of(Json.parse(line)).ifPresent(run -> runs.add(0, run));
                } catch (JsonException notALine) {
                    // skipped
                }
            }
        } catch (NoSuchFileException none) {
            return List.of();
        }
        return List.copyOf(runs);
    }

    /** Remembers {@code run}, and forgets the oldest beyond {@code size}. */
    public synchronized void add(PastRun run, int size) throws IOException {
        List<PastRun> runs = new ArrayList<>(runs());
        runs.add(0, run);
        write(runs.subList(0, Math.min(size, runs.size())));
    }

    /** Forgets every run. */
    public synchronized void clear() throws IOException {
        Files.deleteIfExists(file);
    }

    /** Writes a new file beside the old one, then swaps them, so a crash never leaves half a file. */
    private void write(List<PastRun> newestFirst) throws IOException {
        if (newestFirst.isEmpty()) {
            clear();
            return;
        }
        StringBuilder text = new StringBuilder();
        newestFirst.reversed().forEach(run -> text.append(Json.write(run.toMap())).append('\n'));
        Files.createDirectories(file.getParent());
        boolean posix = file.getFileSystem().supportedFileAttributeViews().contains("posix");
        FileAttribute<?>[] mine = posix
                ? new FileAttribute<?>[] {PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))}
                : new FileAttribute<?>[0];
        Path fresh = Files.createTempFile(file.getParent(), "history", ".tmp", mine);
        try {
            Files.writeString(fresh, text);
            try {
                Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException plainMove) {
                Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(fresh);
        }
    }
}
