package com.dframework.sig;

import java.util.List;

import com.dframework.core.exec.CommandRunner;

/** Told what a gpg check is doing as it happens, for the screen's output and Under the hood. */
public interface GpgListener {

    /** A sentence about what's happening, such as "Importing the key file into a temporary keyring…". */
    default void note(String text) {
    }

    /** A gpg command is starting. */
    default void started(List<String> command) {
    }

    /** gpg printed a line. */
    default void line(String line) {
    }

    /** A gpg command has finished. */
    default void finished(List<String> command, CommandRunner.Outcome outcome, boolean timedOut) {
    }

    /** Listens to nothing. */
    GpgListener NONE = new GpgListener() {
    };
}
