package com.dframework.sig;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/** Checks a chosen path before anything runs: there, a file and not a folder, and readable. */
public final class FileCheck {

    private FileCheck() {
    }

    /**
     * What's wrong with {@code text} as the path of a file to read, plainly, or nothing.
     *
     * @param what what the file is, for the message: "the file to check", "the signature file"
     */
    public static Optional<String> problem(String text, String what) {
        if (text == null || text.isBlank()) {
            return Optional.of("Choose " + what + ".");
        }
        Path p;
        try {
            p = Path.of(text.strip());
        } catch (InvalidPathException e) {
            return Optional.of("\"" + text.strip() + "\" isn't a file name this system accepts.");
        }
        return problem(p, what);
    }

    /** What's wrong with {@code file} as a file to read, plainly, or nothing. */
    public static Optional<String> problem(Path file, String what) {
        String shown = file.toString();
        if (Files.isDirectory(file)) {
            return Optional.of(shown + " is a folder. Choose " + what + " itself.");
        }
        if (!Files.exists(file)) {
            return Optional.of("There's no file at " + shown + ".");
        }
        if (!Files.isRegularFile(file)) {
            return Optional.of(shown + " isn't an ordinary file.");
        }
        if (!Files.isReadable(file)) {
            return Optional.of(shown + " can't be read: you don't have permission.");
        }
        return Optional.empty();
    }
}
