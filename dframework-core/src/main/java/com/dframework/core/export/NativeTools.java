package com.dframework.core.export;

import java.util.Locale;

/** jlink and jpackage, from the Java this program runs on, for the Self-Contained Native Zip. */
public final class NativeTools {

    private NativeTools() {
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
