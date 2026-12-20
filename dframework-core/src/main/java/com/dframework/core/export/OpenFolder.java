package com.dframework.core.export;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Opens a folder in the system's file manager, for the export dialogs' Open folder button: Explorer on Windows,
 * Finder on macOS, and whatever xdg-open chooses on Linux. It's started with an argument list, never through a shell,
 * so a folder's name can't be taken as a command. JavaFX has no way of its own without an Application.
 */
public final class OpenFolder {

    private OpenFolder() {
    }

    /** The command that opens {@code folder} on this system. */
    static List<String> command(Path folder) {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String opener = os.contains("win") ? "explorer.exe" : os.contains("mac") ? "open" : "xdg-open";
        return List.of(opener, folder.toAbsolutePath().toString());
    }

    /** Starts the file manager on {@code folder}, and returns at once. */
    public static void open(Path folder) throws IOException {
        new ProcessBuilder(command(folder)).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }
}
