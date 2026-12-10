package com.dframework.apps;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Finds the installed applications: every {@code .desktop} file in the
 * {@code applications} folder of each XDG data directory.
 *
 * <p>The folders are searched in the spec's order, {@code $XDG_DATA_HOME}
 * (by default {@code ~/.local/share}) first, then each of
 * {@code $XDG_DATA_DIRS} (by default {@code /usr/local/share:/usr/share}).
 * When two folders have a file with the same id, the first wins, so a copy
 * in your home folder overrides the system's. A file's id is its path below
 * {@code applications}, with {@code /} turned into {@code -}.
 *
 * <p>Flatpak's and Snap's folders are added when the environment lacks
 * them, since an application started from a desktop launcher, or an IDE,
 * may have a shorter {@code XDG_DATA_DIRS} than a login shell.
 */
public final class DesktopEntries {

    private DesktopEntries() {
    }

    /** The data directories to search, in order. */
    public static List<Path> dataDirs(Map<String, String> env, Path home) {
        Set<Path> dirs = new LinkedHashSet<>();
        String dataHome = env.getOrDefault("XDG_DATA_HOME", "");
        dirs.add(dataHome.isBlank() ? home.resolve(".local/share") : Path.of(dataHome));
        String dataDirs = env.getOrDefault("XDG_DATA_DIRS", "");
        for (String dir : (dataDirs.isBlank() ? "/usr/local/share:/usr/share" : dataDirs).split(":")) {
            if (!dir.isBlank()) {
                dirs.add(Path.of(dir));
            }
        }
        dirs.add(home.resolve(".local/share/flatpak/exports/share"));
        dirs.add(Path.of("/var/lib/flatpak/exports/share"));
        dirs.add(Path.of("/var/lib/snapd/desktop"));
        List<Path> normalised = new ArrayList<>();
        for (Path dir : dirs) {
            Path n = dir.normalize();
            if (!normalised.contains(n)) {
                normalised.add(n);
            }
        }
        return normalised;
    }

    /** Every application found, by id, in the order the folders were searched. */
    public static List<DesktopEntry> scan(List<Path> dataDirs) {
        Map<String, Optional<DesktopEntry>> byId = new LinkedHashMap<>();
        for (Path dataDir : dataDirs) {
            Path apps = dataDir.resolve("applications");
            if (!Files.isDirectory(apps)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(apps, 4)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".desktop")).sorted().toList()) {
                    String id = apps.relativize(file).toString().replace('/', '-');
                    // The first file with an id wins, even if it isn't an app: that's how one hides another.
                    byId.computeIfAbsent(id, i -> read(i, file));
                }
            } catch (IOException | UncheckedIOException unreadable) {
                // A folder we can't read has no apps for us.
            }
        }
        List<DesktopEntry> entries = new ArrayList<>();
        byId.values().forEach(e -> e.ifPresent(entries::add));
        return List.copyOf(entries);
    }

    private static Optional<DesktopEntry> read(String id, Path file) {
        try {
            return DesktopEntry.parse(id, file, Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (IOException | UncheckedIOException unreadable) {
            return Optional.empty();
        }
    }
}
