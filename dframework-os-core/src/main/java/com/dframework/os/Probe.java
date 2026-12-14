package com.dframework.os;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import com.dframework.core.exec.CommandRunner;

/**
 * Everything OS Commander reads from the computer goes through here, so tests
 * can describe any computer at all. It only reads.
 */
public interface Probe {

    /** A Java system property, or {@code ""}. */
    String property(String name);

    /** An environment variable, or {@code ""}. */
    String env(String name);

    /** A small text file's contents, or empty if it isn't there or can't be read. */
    Optional<String> read(String path);

    /** Where {@code path} really leads, following links, or empty if it isn't there. */
    Optional<String> realPath(String path);

    /** The names in a folder, sorted, or none if it isn't there. */
    List<String> list(String folder);

    /** Whether {@code program} is on the PATH. */
    boolean has(String program);

    /** The space on the disk holding {@code path}; a total of 0 if it can't be read. */
    Space space(String path);

    /** Runs a command and waits for it, up to the usual limits. */
    default CommandRunner.Outcome run(List<String> command) throws IOException, InterruptedException {
        return run(command, Limits.USUAL);
    }

    /** Runs a command and waits for it, stopping it at either limit. */
    CommandRunner.Outcome run(List<String> command, Limits limits) throws IOException, InterruptedException;

    /** Stops the command that's running, if one is. */
    default void cancel() {
    }

    /**
     * When to stop a command.
     *
     * @param lines   after this many lines of output
     * @param seconds after this long
     */
    record Limits(int lines, int seconds) {

        /** PowerShell can take a while to start on a busy computer; little else comes near a minute. */
        public static final Limits USUAL = new Limits(CommandRunner.DEFAULT_MAX_LINES, 60);
    }

    /**
     * A disk's space, in bytes.
     *
     * @param usable what this user can still write, which can be less than {@code free}
     */
    record Space(long total, long free, long usable) {
    }

    /** This computer. */
    static Probe real() {
        return new RealProbe();
    }
}
