package com.dframework.serve;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import com.dframework.core.field.InputFilter;
import com.dframework.core.field.Validator;

/** The D Server form's input rules, shared by both toolkits. */
public final class ServeInput {

    /** Ports below this need administrator rights on Linux and macOS. */
    public static final int FIRST_UNPRIVILEGED_PORT = 1024;

    private ServeInput() {
    }

    /** The folder as a path: {@code ~} at the start stands for the home folder. Relative paths are from the home folder too. */
    public static Path resolve(String folder) {
        String text = folder.strip();
        Path home = Path.of(System.getProperty("user.home"));
        if (text.equals("~")) {
            return home;
        }
        if (text.startsWith("~/") || text.startsWith("~\\")) {
            return home.resolve(text.substring(2)).normalize();
        }
        Path path = Path.of(text);
        return (path.isAbsolute() ? path : home.resolve(path)).normalize();
    }

    /** The folder must be typed, exist, be a folder and be readable. */
    public static Validator folderValidator() {
        return Validator.required().and(text -> {
            Path path;
            try {
                path = resolve(text);
            } catch (java.nio.file.InvalidPathException e) {
                return Optional.of("That isn't a valid folder name.");
            }
            if (!Files.exists(path)) {
                return Optional.of("There's no folder " + path + ".");
            }
            if (!Files.isDirectory(path)) {
                return Optional.of(path + " is a file. Choose the folder it's in.");
            }
            if (!Files.isReadable(path)) {
                return Optional.of("You don't have permission to read " + path + ".");
            }
            return Optional.empty();
        });
    }

    /** Digits only, at most five. */
    public static InputFilter portFilter() {
        return InputFilter.digits().and(InputFilter.maxLength(5));
    }

    /** A port from 1 to 65535. */
    public static Validator portValidator() {
        return Validator.required().and(Validator.integer(1, 65_535));
    }
}
