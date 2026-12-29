package com.dframework.core.host;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * An App Deck's own folder in the storage that the host provides: users, and whatever else it keeps. It's held until it's
 * closed, so that a second copy of the App Deck, such as a new version started before the old one stops, can't use the same
 * database or notes. That one doesn't start.
 */
public final class HostedFolder implements AutoCloseable {

    /** Locked while it's in use. Nothing is in it. DScribbler has an in-use.lock of its own beside it. */
    static final String LOCK = "hosted.lock";

    private final Path folder;
    private final FileChannel held;

    private HostedFolder(Path folder, FileChannel held) {
        this.folder = folder;
        this.held = held;
    }

    /**
     * @throws HostingException if the storage isn't there, can't be written to, or is in use
     */
    public static HostedFolder open(Hosting hosting) throws HostingException {
        Path data = hosting.data();
        String name = hosting.program().name();
        if (!Files.isDirectory(data)) {
            throw new HostingException(Hosting.DATA + " names " + data + ", which isn't a folder here. Attach lasting storage there: "
                    + "without it, " + name + "'s users and work would be lost at the next restart.");
        }
        Path folder = data.resolve(hosting.program().id());
        FileChannel lock = null;
        try {
            Files.createDirectories(folder);
            // Some storage lets a file be made, and then has no room for what's in it.
            Path trial = Files.createTempFile(folder, "trial", null);
            try (FileChannel file = FileChannel.open(trial, StandardOpenOption.WRITE)) {
                file.write(ByteBuffer.wrap(new byte[4096]));
                file.force(true);
            } finally {
                Files.deleteIfExists(trial);
            }
            lock = FileChannel.open(folder.resolve(LOCK), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            if (lock.tryLock() != null) {
                return new HostedFolder(folder, lock);
            }
        } catch (OverlappingFileLockException e) {
            // Another in this program, which only a test has.
        } catch (IOException e) {
            close(lock);
            throw new HostingException(folder + " can't be written to, so " + name + " can't keep its users or work: "
                    + e.getClass().getSimpleName() + ", " + e.getMessage() + ". The storage must belong to the user "
                    + name + " runs as, and have room.", e);
        }
        close(lock);
        throw new HostingException("Another copy of " + name + " is using " + folder + ". Run one copy only, and stop the old "
                + "one before the new one starts.");
    }

    private static void close(FileChannel channel) {
        try {
            if (channel != null) {
                channel.close();
            }
        } catch (IOException e) {
            // Nothing was written to it.
        }
    }

    public Path folder() {
        return folder;
    }

    @Override
    public void close() {
        close(held);
    }
}
