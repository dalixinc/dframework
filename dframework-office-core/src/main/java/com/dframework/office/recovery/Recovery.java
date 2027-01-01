package com.dframework.office.recovery;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

/**
 * One person's recovery copies: this program makes them while work isn't saved, and finds those that one that stopped left.
 *
 * <p>Each running program has a folder of its own in theirs, and holds a lock there for as long as it runs. The system lets go of
 * that however the program ends, so work whose lock is free is work that nobody has open. Opening a copy moves it to the folder
 * of whoever opened it.
 *
 * <p>A copy is written to a new file on a thread of its own, forced to the disk, and then put in the last one's place. Typing
 * never waits for that.
 */
public final class Recovery implements AutoCloseable {

    /** The most that all of one person's copies can take before no more work is added. */
    public static final long MOST = 2L << 30;

    private static final String ENDING = ".recovery";
    private static final String PART = ".part";
    private static final String LOCK = "in-use.lock";
    /** It's off while this is there. */
    private static final String OFF = "off";
    /** How often to try for a folder of its own. */
    private static final int TRIES = 5;
    private static final Duration LAST_COPIES = Duration.ofSeconds(20);
    /** How often, and how many times, to look again for what a program that has only just stopped left. */
    private static final Duration LOOK_AGAIN = Duration.ofSeconds(1);
    private static final int LOOKS = 30;
    /** How often to try for a copy that's held only for a moment. */
    private static final Duration MOMENT = Duration.ofMillis(50);

    /**
     * Open work that has no copy, or an old one.
     *
     * @param why in a sentence or two
     */
    public record Unprotected(String name, String why) {
    }

    private final String program;
    private final Path folder;
    private final long most;
    private final Timing timing;
    private final ScheduledThreadPoolExecutor writer;
    private final Set<Kept> all = new LinkedHashSet<>();
    private final List<Runnable> watchers = new ArrayList<>();
    /** Held while this looks in another folder, so that two threads here don't take each other for another program. */
    private final Object looking = new Object();
    private Path own;
    private FileChannel held;
    private boolean closed;

    /**
     * @param program its name, for what's said
     * @param folder  this person's, which is made when there's something to put in it
     */
    public Recovery(String program, Path folder) {
        this(program, folder, MOST, Timing.USUAL);
    }

    public Recovery(String program, Path folder, long most, Timing timing) {
        this.program = program;
        this.folder = folder;
        this.most = most;
        this.timing = timing;
        this.writer = new ScheduledThreadPoolExecutor(1, work -> {
            Thread thread = new Thread(work, "recovery copies");
            thread.setDaemon(true);
            return thread;
        });
        writer.setRemoveOnCancelPolicy(true);
    }

    public Path folder() {
        return folder;
    }

    static FileTime when(Path file) {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    // ---- making them ------------------------------------------------------------------------

    /** One open document's copy. It's told of each change, and does the rest. */
    public final class Kept {
        private Copy latest;
        private Copy written;
        private volatile Path file;
        private ScheduledFuture<?> coming;
        /** When the first and the latest change were that aren't in a copy. */
        private long first;
        private long last;
        private long ended;
        private long took = -1;
        private boolean waiting;
        private boolean mayGo;
        private boolean done;
        private String problem;

        private Kept(Path file) {
            this.file = file;
        }

        /**
         * It's like this now.
         *
         * @param now the work, or null if it's all saved, so that no copy is needed
         */
        public void changed(Copy now) {
            synchronized (all) {
                if (done || closed || now != null && now.same(latest)) {
                    return;
                }
                mayGo = false;
                if (now == null) {
                    if (latest != null || file != null) {
                        latest = null;
                        waiting = false;
                        problem = null;
                        soon(this::remove);
                    }
                } else {
                    long time = System.nanoTime();
                    latest = now;
                    last = time;
                    if (problem != null && coming != null) {   // it was going to try again much later
                        coming.cancel(false);
                        coming = null;
                        waiting = false;
                    }
                    if (!waiting) {
                        waiting = true;
                        first = time;
                    }
                    schedule();
                }
            }
            tell();
        }

        /** The work is closed, and whoever closed it doesn't want it or has saved it. */
        public void discard() {
            changed(null);
            synchronized (all) {
                done = true;
                all.remove(this);
            }
            tell();
        }

        private void schedule() {
            if (coming == null) {
                coming = writer.schedule(this::copy, Math.max(0, timing.next(first, last, ended, took) - System.nanoTime()), TimeUnit.NANOSECONDS);
            }
        }

        private void copy() {
            synchronized (all) {
                coming = null;
                if (!waiting || closed) {
                    return;
                }
                if (timing.next(first, last, ended, took) > System.nanoTime()) {   // there's been more since
                    schedule();
                    return;
                }
            }
            now();
        }

        /** Writes it, on the writer's thread. */
        private void now() {
            Copy copy;
            synchronized (all) {
                copy = latest;
                waiting = false;
            }
            if (copy == null || !on()) {
                return;
            }
            if (copy.same(written) && file != null) {   // it was undone back to that
                synchronized (all) {
                    problem = null;
                }
                tell();
                return;
            }
            long start = System.nanoTime();
            String why = null;
            try {
                write(copy);
            } catch (RecoveryFull e) {
                why = "The recovery copies have reached their limit of " + size(most) + ". Save your work, or delete some copies in File > Recover Documents.";
            } catch (IOException e) {
                why = "Its recovery copy can't be written: " + reason(e) + " Save your work.";
            } catch (RuntimeException | OutOfMemoryError e) {
                why = program + " couldn't make a recovery copy of it. Save your work.";
            }
            synchronized (all) {
                ended = System.nanoTime();
                took = ended - start;
                if (latest != null) {   // or else it's been saved since, and the copy is about to go
                    problem = why;
                    if (why != null && !waiting) {
                        again();
                    }
                }
            }
            tell();
        }

        /** Tries again later, though nothing has changed. */
        private void again() {
            waiting = true;
            first = ended + timing.most().toNanos();
            last = first;
            if (!closed) {
                schedule();
            }
        }

        private void write(Copy copy) throws IOException {
            Path in = own();
            if (file != null && !Files.isDirectory(file.getParent())) {   // someone has deleted the folder
                file = null;
            }
            // What has a copy already keeps it up to date. Only new work has to fit within the limit.
            long room = file != null ? Long.MAX_VALUE : most - total();
            if (room <= 0) {
                throw new RecoveryFull();
            }
            Path to = file != null ? file : in.resolve(UUID.randomUUID() + ENDING);
            Path part = in.resolve(UUID.randomUUID() + PART);
            try {
                if (Files.getFileStore(in).supportsFileAttributeView("posix")) {
                    Files.createFile(part, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
                }
                try (OutputStream out = Files.newOutputStream(part, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                    RecoveryFile.write(copy, Instant.now(), out, room);
                }
                try (FileChannel file = FileChannel.open(part, StandardOpenOption.WRITE)) {
                    file.force(true);
                }
                move(part, to);
            } finally {
                Files.deleteIfExists(part);
            }
            force(in);
            file = to;
            written = copy;
        }

        private void remove() {
            if (file == null) {
                return;
            }
            try {
                Files.deleteIfExists(file);
                force(file.getParent());
                file = null;
                written = null;
            } catch (IOException e) {
                // It's offered next time, which is better than nothing.
            }
        }

        private void closing() {
            if (mayGo) {
                remove();
            } else if (latest != null) {
                now();
            }
        }
    }

    /** A copy for work that's just been opened or started. Nothing is written until it changes. */
    public Kept keep() {
        return keep(null);
    }

    private Kept keep(Path file) {
        Kept kept = new Kept(file);
        synchronized (all) {
            all.add(kept);
        }
        return kept;
    }

    private void soon(Runnable work) {
        try {
            writer.execute(work);
        } catch (RejectedExecutionException e) {
            // It's closed.
        }
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Has the disk remember a folder's names too, so that a power cut doesn't lose a new one. Windows does so by itself. */
    private static void force(Path in) {
        try (FileChannel names = FileChannel.open(in, StandardOpenOption.READ)) {
            names.force(true);
        } catch (IOException e) {
            // Windows can't open a folder.
        }
    }

    private static String size(long bytes) {
        return bytes >= 1 << 30 ? (bytes >> 30) + " GB" : bytes >= 1 << 20 ? (bytes >> 20) + " MB" : bytes + " bytes";
    }

    private String reason(IOException e) {
        return switch (e) {
            case AccessDeniedException denied -> program + " doesn't have permission to write in " + folder + ".";
            case FileSystemException system when system.getReason() != null -> system.getReason() + ".";
            default -> e.getMessage() == null ? "the disk can't be written to." : e.getMessage() + (e.getMessage().endsWith(".") ? "" : ".");
        };
    }

    /** Runs this when there may be more or less in {@link #unprotected}. It can be on any thread. */
    public void onChange(Runnable watcher) {
        synchronized (all) {
            watchers.add(watcher);
        }
    }

    /** What was unprotected when the watchers were last told. */
    private String told = List.of().toString();

    private void tell() {
        List<Runnable> now;
        synchronized (all) {
            String said = unprotected().toString();
            if (said.equals(told)) {
                return;
            }
            told = said;
            now = List.copyOf(watchers);
        }
        now.forEach(Runnable::run);
    }

    /** The open work that has no copy, or whose copy is out of date because the last one couldn't be made. */
    public List<Unprotected> unprotected() {
        synchronized (all) {
            return all.stream().filter(each -> each.latest != null && each.problem != null)
                    .map(each -> new Unprotected(each.latest.name(), each.problem)).toList();
        }
    }

    // ---- this program's folder --------------------------------------------------------------

    /** This program's own folder, which nobody else touches while it runs. */
    private synchronized Path own() throws IOException {
        if (own != null && Files.exists(own.resolve(LOCK))) {
            return own;
        }
        if (held != null) {   // someone has deleted the folder
            held.close();
            held = null;
        }
        own = null;
        privately(folder);
        for (int i = 0; own == null; i++) {
            if (i == TRIES) {
                throw new IOException("the folder " + folder + " can't be locked.");
            }
            Path mine = folder.resolve(UUID.randomUUID().toString());
            FileChannel channel = null;
            try {
                privately(mine);
                channel = FileChannel.open(mine.resolve(LOCK), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                // Another program that's tidying up can have it for a moment, and take it away.
                if (lock(channel) && Files.exists(mine.resolve(LOCK))) {
                    own = mine;
                    held = channel;
                }
            } finally {
                if (own == null) {
                    if (channel != null) {
                        channel.close();
                        Files.deleteIfExists(mine.resolve(LOCK));
                    }
                    deleteIfEmpty(mine);
                }
            }
        }
        return own;
    }

    /** A folder that only this user can read, where the system has such a thing. */
    private static void privately(Path in) throws IOException {
        if (Files.isDirectory(in)) {
            return;
        }
        Files.createDirectories(in.getParent());
        if (Files.getFileStore(in.getParent()).supportsFileAttributeView("posix")) {
            Files.createDirectories(in, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectories(in);   // in the person's own home folder, which others can't read
        }
    }

    private static boolean lock(FileChannel channel) throws IOException {
        try {
            FileLock lock = channel.tryLock();
            return lock != null;
        } catch (OverlappingFileLockException e) {
            return false;   // another in this program
        }
    }

    private static List<Path> in(Path folder, String ending) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(each -> each.getFileName().toString().endsWith(ending)).toList();
        }
    }

    private List<Path> folders() {
        try (Stream<Path> folders = Files.list(folder)) {
            return folders.filter(Files::isDirectory).toList();
        } catch (IOException e) {
            return List.of();   // there isn't one yet
        }
    }

    private long total() {
        long total = 0;
        for (Path each : folders()) {
            try {
                for (Path file : in(each, ENDING)) {
                    total += Files.size(file);
                }
            } catch (IOException e) {
                // Another program has just tidied it away.
            }
        }
        return total;
    }

    // ---- finding them -----------------------------------------------------------------------

    /** What's done with a folder while nobody else can touch it. */
    private interface Alone<T> {
        T run() throws IOException;
    }

    /** Runs this if no program has that folder, or answers null. */
    private <T> T alone(Path in, Alone<T> work) throws IOException {
        synchronized (looking) {
            return aloneNow(in, work);
        }
    }

    private <T> T aloneNow(Path in, Alone<T> work) throws IOException {
        synchronized (this) {
            if (in.equals(own)) {
                return null;
            }
        }
        if (!Files.isDirectory(in)) {
            return null;
        }
        Path lock = in.resolve(LOCK);
        try (FileChannel channel = FileChannel.open(lock, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            if (!lock(channel) || !Files.exists(lock)) {
                return null;
            }
            for (Path part : in(in, PART)) {   // it was being written when the program stopped
                try {
                    Files.deleteIfExists(part);
                } catch (IOException e) {
                    // Windows can have hold of it still. The copies beside it are what matters, and it's tried again next time.
                }
            }
            T answer = work.run();
            if (in(in, ENDING).isEmpty() && in(in, PART).isEmpty()) {
                tidy(in);
            }
            return answer;
        } finally {
            deleteIfEmpty(in);   // Windows can only do it once the lock is let go
        }
    }

    private static void deleteIfEmpty(Path in) {
        try {
            Files.deleteIfExists(in);
        } catch (IOException e) {
            // There are copies in it.
        }
    }

    private static void tidy(Path in) throws IOException {
        Files.deleteIfExists(in.resolve(LOCK));
    }

    /** The copies that no program has open, the newest first. One that can't be read is there too. */
    public List<Found> found() {
        List<Found> found = new ArrayList<>();
        for (Path each : folders()) {
            try {
                List<Found> here = alone(each, () -> in(each, ENDING).stream().map(RecoveryFile::look).toList());
                if (here != null) {
                    found.addAll(here);
                }
            } catch (IOException e) {
                // One that can't be looked at doesn't hide the others.
            }
        }
        found.sort(Comparator.comparing(Found::made).reversed());
        return found;
    }

    /**
     * Runs this if there's something to offer, and again if there's more within half a minute. It's on another thread.
     *
     * <p>Windows can take a moment to let go of what a program that was ended had locked, so someone who starts this again at
     * once might otherwise not be offered their work.
     */
    public void offer(Runnable more) {
        offer(LOOK_AGAIN, LOOKS, more);
    }

    void offer(Duration every, int looks, Runnable more) {
        soon(() -> look(new HashSet<>(), every, looks, more));
    }

    private void look(Set<Path> offered, Duration every, int looks, Runnable more) {
        List<Path> now = found().stream().map(Found::path).toList();
        if (offered.addAll(now)) {
            more.run();
        }
        boolean others;
        synchronized (this) {
            others = folders().stream().anyMatch(each -> !each.equals(own));
        }
        if (others && looks > 1) {   // it's another that's running, or one that has just stopped
            try {
                writer.schedule(() -> look(offered, every, looks - 1, more), every.toMillis(), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException e) {
                // It's closed.
            }
        }
    }

    private <T> T taking(Found found, Alone<T> work) throws IOException {
        for (int i = 1; i < TRIES; i++) {   // another program that's only looking has it for a moment
            T answer = takingNow(found, work);
            if (answer != null) {
                return answer;
            }
            if (!Files.exists(found.path())) {
                break;
            }
            try {
                Thread.sleep(MOMENT);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        T answer = takingNow(found, work);
        if (answer == null) {
            throw new IOException(Files.exists(found.path()) ? "Another copy of " + program + " has it open." : "It isn't there any more. Another copy of " + program + " may have opened it.");
        }
        return answer;
    }

    private <T> T takingNow(Found found, Alone<T> work) throws IOException {
        return alone(found.path().getParent(), () -> {
            if (!Files.exists(found.path())) {
                throw new NoSuchFileException(found.path().toString());
            }
            return work.run();
        });
    }

    /** The work in it. If it can't be opened, nothing has changed. */
    public byte[] read(Found found) throws IOException {
        return taking(found, () -> RecoveryFile.work(found.path()));
    }

    /**
     * It's open here now, so no other program offers it. It's kept until the work is saved, or closed without saving.
     *
     * @throws IOException if another program was quicker
     */
    public Kept take(Found found) throws IOException {
        Path mine;
        try {
            mine = own();
        } catch (IOException e) {
            return keep();   // such as when the disk is full. The old one stays where it is
        }
        Path to = mine.resolve(found.path().getFileName());
        taking(found, () -> {
            move(found.path(), to);
            return true;
        });
        force(mine);
        return keep(to);
    }

    public void delete(Found found) throws IOException {
        taking(found, () -> {
            Files.delete(found.path());
            return true;
        });
        retry();
    }

    /** Tries again what couldn't be copied, now that there may be room. */
    private void retry() {
        synchronized (all) {
            for (Kept each : all) {
                if (each.latest != null && each.problem != null) {
                    soon(each::now);
                }
            }
        }
    }

    // ---- turning it off, and closing --------------------------------------------------------

    public boolean on() {
        return !Files.exists(folder.resolve(OFF));
    }

    /** Whether to make copies, in every program this person runs. Those there are already stay. */
    public void on(boolean now) throws IOException {
        if (now) {
            Files.deleteIfExists(folder.resolve(OFF));
            synchronized (all) {
                all.stream().filter(each -> each.latest != null).forEach(each -> soon(each::now));
            }
        } else {
            privately(folder);
            if (on()) {
                Files.createFile(folder.resolve(OFF));
            }
            synchronized (all) {
                all.forEach(each -> each.problem = null);
            }
            tell();
        }
    }

    /** Deletes the copies of what's open here. If it's on, they're made again when the work next changes. */
    public void forgetOpen() {
        synchronized (all) {
            all.forEach(each -> soon(each::remove));
        }
    }

    /** How many of what's open here have a copy. */
    public int openCopies() {
        synchronized (all) {
            return (int) all.stream().filter(each -> each.file != null).count();
        }
    }

    /**
     * Whoever is leaving has been asked about everything that isn't saved. If the program ends now, its copies go. If something
     * is changed instead, they stay.
     */
    public void mayGo() {
        synchronized (all) {
            all.forEach(each -> each.mayGo = true);
        }
    }

    /** Whether anything is still being looked for or copied, for the tests. */
    boolean isLooking() {
        return !writer.isTerminated();
    }

    /** Makes a last copy of what isn't saved, as when the computer is shut down, and lets go of this program's folder. */
    @Override
    public void close() {
        synchronized (all) {
            if (closed) {
                return;
            }
            closed = true;
            all.forEach(each -> soon(each::closing));
        }
        try {
            writer.submit(() -> { }).get(LAST_COPIES.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException | TimeoutException e) {
            return;   // the lock goes when the program does
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        writer.shutdownNow();
        try {
            // A search that had just begun could otherwise still be at work in a folder after this.
            writer.awaitTermination(LAST_COPIES.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        synchronized (this) {
            if (held == null) {
                return;
            }
            try {
                if (in(own, ENDING).isEmpty()) {
                    tidy(own);
                }
                held.close();
                deleteIfEmpty(own);
            } catch (IOException e) {
                // The next one to look tidies it.
            }
            held = null;
        }
    }
}
