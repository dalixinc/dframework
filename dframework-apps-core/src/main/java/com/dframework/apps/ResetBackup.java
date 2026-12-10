package com.dframework.apps;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * What one Reset moved aside, so Restore can put it back. Reset never
 * deletes: it moves an app's folders and files into a backup folder, and
 * saves its dconf settings to a file there, with this manifest beside them.
 *
 * <p>Backups live in {@code ~/.local/share/dframework/app-manager/backups/<app id>/<time>/}.
 * They're never removed automatically; they're ordinary folders, so they
 * can be inspected or deleted by hand.
 *
 * @param folder  the backup folder
 * @param appId   the desktop file id it was taken from
 * @param appName what the app was called
 * @param taken   when
 * @param items   what was moved or saved, each with where it went
 */
public record ResetBackup(Path folder, String appId, String appName, Instant taken, List<Saved> items) {

    private static final String MANIFEST = "backup.properties";
    private static final DateTimeFormatter FOLDER_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS", Locale.ROOT)
            .withZone(ZoneId.systemDefault());

    /**
     * One thing a Reset took away.
     *
     * @param item  where it was
     * @param saved its name in the backup folder: the moved folder or file, or a dconf dump
     */
    public record Saved(AppData.Item item, String saved) {
    }

    public ResetBackup {
        items = List.copyOf(items);
    }

    /** Where every app's backups go. */
    public static Path root(Path home) {
        return home.resolve(".local/share/dframework/app-manager/backups");
    }

    /** A new, empty backup's folder for an app, named by the time. */
    public static Path newFolder(Path home, DesktopEntry entry, Instant now) {
        return root(home).resolve(safe(entry.baseId())).resolve(FOLDER_TIME.format(now));
    }

    /**
     * The name an item gets in the backup folder: its area and its own
     * name, numbered so two never clash ({@code 1-config-Code},
     * {@code 2-dconf-org-gnome-nautilus.ini}).
     */
    public static String savedName(int number, AppData.Item item) {
        String name = switch (item.kind()) {
            case DCONF -> "dconf" + item.location().replace('/', '-').replaceAll("-+$", "") + ".ini";
            case PACKAGE -> throw new IllegalArgumentException("Windows resets a package itself: " + item);
            case FOLDER, FILE -> {
                Path path = item.path();
                String parent = path.getParent() == null ? "" : path.getParent().getFileName().toString();
                yield parent.replaceFirst("^\\.", "") + "-" + path.getFileName();
            }
        };
        return number + "-" + safe(name);
    }

    private static String safe(String name) {
        return name.replaceAll("[^A-Za-z0-9._@+-]", "_");
    }

    /** Writes the manifest into the backup folder. */
    public void save() throws IOException {
        Properties p = new Properties();
        p.setProperty("app.id", appId);
        p.setProperty("app.name", appName);
        p.setProperty("taken", taken.toString());
        for (int i = 0; i < items.size(); i++) {
            Saved s = items.get(i);
            p.setProperty("item." + i + ".kind", s.item().kind().name());
            p.setProperty("item." + i + ".location", s.item().location());
            p.setProperty("item." + i + ".area", s.item().area());
            p.setProperty("item." + i + ".saved", s.saved());
        }
        Files.createDirectories(folder);
        try (Writer out = Files.newBufferedWriter(folder.resolve(MANIFEST), StandardCharsets.UTF_8)) {
            p.store(out, "App Manager reset backup: Restore puts these back");
        }
    }

    /** Reads a backup folder's manifest. */
    public static ResetBackup load(Path folder) throws IOException {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(folder.resolve(MANIFEST), StandardCharsets.UTF_8)) {
            p.load(in);
        }
        List<Saved> items = new ArrayList<>();
        for (int i = 0; p.containsKey("item." + i + ".kind"); i++) {
            items.add(new Saved(new AppData.Item(AppData.Kind.valueOf(p.getProperty("item." + i + ".kind")),
                    p.getProperty("item." + i + ".location"), p.getProperty("item." + i + ".area")),
                    p.getProperty("item." + i + ".saved")));
        }
        return new ResetBackup(folder, p.getProperty("app.id", ""), p.getProperty("app.name", ""),
                Instant.parse(p.getProperty("taken", Instant.EPOCH.toString())), items);
    }

    /** An app's backups, newest first; those without a readable manifest are left out. */
    public static List<ResetBackup> list(Path home, DesktopEntry entry) {
        Path dir = root(home).resolve(safe(entry.baseId()));
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<ResetBackup> backups = new ArrayList<>();
        try (Stream<Path> folders = Files.list(dir)) {
            for (Path folder : folders.filter(Files::isDirectory).toList()) {
                try {
                    backups.add(load(folder));
                } catch (IOException | IllegalArgumentException | java.time.format.DateTimeParseException broken) {
                    // not one of ours, or damaged: leave it alone
                }
            }
        } catch (IOException unreadable) {
            return List.of();
        }
        backups.sort(Comparator.comparing(ResetBackup::taken).reversed());
        return List.copyOf(backups);
    }
}
