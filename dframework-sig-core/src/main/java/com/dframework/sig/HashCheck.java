package com.dframework.sig;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/**
 * One hash check: works out a file's hash and compares it with the expected
 * one, if there is one, ignoring upper or lower case.
 */
public final class HashCheck {

    /** How a check ended. */
    public enum Outcome {
        /** The hash matches. */
        PASS,
        /** The hash doesn't match. */
        MISMATCH,
        /** Nothing to compare with: the hash was only worked out. */
        COMPUTED,
        /** Stopped before the end: there is no hash. */
        CANCELLED,
        /** The file couldn't be read. */
        UNREADABLE
    }

    /**
     * What a check found.
     *
     * @param computed   the file's hash in lower case, or "" if there isn't one
     * @param expected   the hash it was compared with, or "" if none was given
     * @param problem    why the file couldn't be read, or ""
     * @param bytes      how much was read
     */
    public record Result(Path file, HashAlgorithm algorithm, Outcome outcome, String computed, String expected,
            String problem, long bytes, long durationMs) {
    }

    private HashCheck() {
    }

    /** Runs a check on this thread. Cancel it with {@code hasher.cancel()}. */
    public static Result run(FileHasher hasher, Path file, HashAlgorithm algorithm, Optional<String> expected,
            FileHasher.Progress progress) {
        long start = System.nanoTime();
        long[] read = {0};
        String want = expected.map(String::strip).map(s -> s.toLowerCase(java.util.Locale.ROOT)).orElse("");
        FileHasher.Progress counting = (done, size) -> {
            read[0] = done;
            progress.read(done, size);
        };
        Optional<String> problem = FileCheck.problem(file, "the file to check");
        if (problem.isPresent()) {
            return new Result(file, algorithm, Outcome.UNREADABLE, "", want, problem.get(), 0, 0);
        }
        try {
            String hash = hasher.hash(file, algorithm, counting);
            Outcome o = want.isEmpty() ? Outcome.COMPUTED : hash.equalsIgnoreCase(want) ? Outcome.PASS : Outcome.MISMATCH;
            return new Result(file, algorithm, o, hash, want, "", read[0], millis(start));
        } catch (CancellationException e) {
            return new Result(file, algorithm, Outcome.CANCELLED, "", want, "", read[0], millis(start));
        } catch (NoSuchFileException e) {
            return new Result(file, algorithm, Outcome.UNREADABLE, "", want, "There's no file at " + file + ".",
                    read[0], millis(start));
        } catch (AccessDeniedException e) {
            return new Result(file, algorithm, Outcome.UNREADABLE, "", want,
                    file + " can't be read: you don't have permission.", read[0], millis(start));
        } catch (IOException e) {
            return new Result(file, algorithm, Outcome.UNREADABLE, "", want, file + " couldn't be read: "
                    + e.getMessage(), read[0], millis(start));
        }
    }

    private static long millis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
