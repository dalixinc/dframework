package com.dframework.core.export;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/** jlink and jpackage, from the Java this program runs on, for the Self-Contained Native Zip. */
public final class NativeTools {

    private NativeTools() {
    }

    /** A tool in the running Java's bin folder: jlink or jpackage, with .exe on Windows. */
    static Path tool(String name) {
        return tool(Path.of(System.getProperty("java.home")), name);
    }

    static Path tool(Path javaHome, String name) {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        return javaHome.resolve("bin").resolve(windows ? name + ".exe" : name);
    }

    /** Why a self-contained export can't be made with this Java, if it can't: it needs jlink and jpackage. */
    public static Optional<String> missing() {
        return missing(Path.of(System.getProperty("java.home")));
    }

    /** Why a self-contained export can't be made with the Java in {@code javaHome}, if it can't. */
    static Optional<String> missing(Path javaHome) {
        boolean jlink = Files.isRegularFile(tool(javaHome, "jlink"));
        boolean jpackage = Files.isRegularFile(tool(javaHome, "jpackage"));
        if (jlink && jpackage) {
            return Optional.empty();
        }
        String lacks = !jlink && !jpackage ? "jlink or jpackage" : jlink ? "jpackage" : "jlink";
        return Optional.of("Self-contained export needs a full JDK 21, with jlink and jpackage. This Java, in "
                + javaHome + ", hasn't got " + lacks + ".");
    }

    /** This system, as an export's name has it: linux-x64, windows-x64, macos-aarch64. */
    public static String systemName() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String name = os.contains("win") ? "windows" : os.contains("mac") ? "macos" : "linux";
        String arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        return name + "-" + (arch.equals("amd64") || arch.equals("x86_64") ? "x64" : arch);
    }

    /** This system in words: Linux (x64). */
    public static String systemLabel() {
        String[] parts = systemName().split("-", 2);
        String os = switch (parts[0]) {
            case "windows" -> "Windows";
            case "macos" -> "macOS";
            default -> "Linux";
        };
        return os + " (" + parts[1] + ")";
    }
}
