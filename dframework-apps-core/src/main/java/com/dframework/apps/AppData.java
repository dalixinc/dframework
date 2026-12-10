package com.dframework.apps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Finds where an app keeps its settings, cache and data, for Reset.
 *
 * <p>Linux has no registry of what belongs to an app, so this looks for
 * folders and files named after it, matching names regardless of case:
 * <ul>
 * <li>folders in {@code ~/.config}, {@code ~/.cache}, {@code ~/.local/share}
 *     and {@code ~/.local/state};</li>
 * <li>KDE-style {@code ~/.config/<name>rc} files;</li>
 * <li>a Flatpak's {@code ~/.var/app/<id>}, which holds everything it keeps;</li>
 * <li>a Snap's {@code ~/snap/<name>};</li>
 * <li>GNOME's dconf settings, under {@code /org/gnome/<name>/} or the path
 *     its id gives ({@code org.gnome.TextEditor} → {@code /org/gnome/TextEditor/}).</li>
 * </ul>
 * The names tried are the app's program, its id and the last part of it,
 * its window class and Snap name; never its display name, since "Files"
 * or "Calendar" could be anything's. Shared folders ({@code gtk-3.0},
 * {@code autostart}, {@code keyrings}…) and desktop-wide dconf paths are
 * never offered, whatever an app is called. People choose from what's
 * found; nothing is reset without being shown first.
 */
public final class AppData {

    /** What a found item is. */
    public enum Kind {
        FOLDER, FILE, DCONF,
        /** A Windows Store app's package, which Windows itself resets. */
        PACKAGE
    }

    /**
     * One place an app keeps something.
     *
     * @param kind     a folder, a file, or a dconf path
     * @param location the full path, or the dconf path ({@code /org/gnome/nautilus/})
     * @param area     what it is, in words: "Settings", "Cache", "Data", "State", "Everything (Flatpak)"
     */
    public record Item(Kind kind, String location, String area) {

        public Path path() {
            if (kind == Kind.DCONF || kind == Kind.PACKAGE) {
                throw new IllegalStateException("Not a file or folder: " + location);
            }
            return Path.of(location);
        }
    }

    private static final Set<String> SHARED = Set.of("autostart", "dconf", "gtk-2.0", "gtk-3.0", "gtk-4.0", "pulse",
            "session", "gnome-session", "applications", "flatpak", "keyrings", "trash", "icons", "sounds", "fonts",
            "backgrounds", "mimeapps.list", "user-dirs.dirs", "user-dirs.locale", "systemd", "environment.d",
            "fontconfig", "gnome-shell", "thumbnails", "recently-used.xbel", "pki", "xorg", "gvfs-metadata",
            "mesa_shader_cache", "kde.org", "kde", "qtproject.conf", "menus", "desktop-directories", "mime",
            "gnupg", "ssh", "kwalletd", "plasma", "kdedefaults", "xsettingsd", "dbus-1", "nvim", "java",
            "dframework", "local", "share", "cache", "config", "state", "bin", "lib", "tmp");
    private static final Set<String> SHARED_DCONF = Set.of("desktop", "shell", "mutter", "settings-daemon",
            "session-manager", "system", "portal", "evolution-data-server", "gnome-session", "online-accounts",
            "login-screen", "power-manager");

    private AppData() {
    }

    /** The names an app's data might go by, most specific first. */
    public static List<String> names(DesktopEntry entry) {
        Set<String> names = new LinkedHashSet<>();
        String base = entry.baseId();
        names.add(base);
        int dot = base.lastIndexOf('.');
        if (dot > 0 && dot < base.length() - 1) {
            names.add(base.substring(dot + 1));
        }
        int underscore = base.indexOf('_');   // snaps: "code_code"
        if (underscore > 0) {
            names.add(base.substring(0, underscore));
        }
        String program = AppMatcher.fileName(DesktopExec.program(entry.arguments()));
        if (!program.isEmpty() && !program.equals("flatpak") && !program.equals("env")) {
            names.add(program);
        }
        if (!entry.startupWmClass().isEmpty()) {
            names.add(entry.startupWmClass());
        }
        if (!entry.snapName().isEmpty()) {
            names.add(entry.snapName());
        }
        names.removeIf(n -> n.length() < 3 || SHARED.contains(n.toLowerCase(Locale.ROOT)));
        return List.copyOf(names);
    }

    /** The folders and files found for an app in {@code home}. */
    public static List<Item> files(DesktopEntry entry, Path home) {
        List<String> names = names(entry);
        Set<String> wanted = new LinkedHashSet<>();
        names.forEach(n -> wanted.add(n.toLowerCase(Locale.ROOT)));
        List<Item> items = new ArrayList<>();
        if (entry.kind() == DesktopEntry.Kind.FLATPAK) {
            addIfExists(items, home.resolve(".var/app").resolve(entry.flatpakId()), "Everything (Flatpak)");
        }
        if (entry.kind() == DesktopEntry.Kind.SNAP) {
            addIfExists(items, home.resolve("snap").resolve(entry.snapName()), "Everything (Snap)");
        }
        String[][] areas = {{".config", "Settings"}, {".local/share", "Data"}, {".local/state", "State"},
            {".cache", "Cache"}};
        for (String[] area : areas) {
            Path dir = home.resolve(area[0]);
            for (Path child : children(dir)) {
                String name = child.getFileName().toString().toLowerCase(Locale.ROOT);
                if (SHARED.contains(name)) {
                    continue;
                }
                boolean folderMatch = Files.isDirectory(child) && wanted.contains(name);
                boolean rcMatch = area[0].equals(".config") && Files.isRegularFile(child)
                        && (wanted.stream().anyMatch(w -> name.equals(w + "rc") || name.equals(w + ".conf")));
                if (folderMatch || rcMatch) {
                    items.add(new Item(Files.isDirectory(child) ? Kind.FOLDER : Kind.FILE, child.toString(), area[1]));
                }
            }
        }
        return List.copyOf(items);
    }

    /**
     * The dconf paths an app's settings might be under, to check with
     * {@code dconf list}: {@code /org/gnome/<name>/} for each name, and the
     * path its reverse-DNS id gives.
     */
    public static List<String> dconfCandidates(DesktopEntry entry) {
        Set<String> paths = new LinkedHashSet<>();
        String base = entry.baseId();
        if (base.chars().filter(c -> c == '.').count() >= 2) {
            paths.add("/" + base.replace('.', '/') + "/");
        }
        for (String name : names(entry)) {
            if (!name.contains(".") && !SHARED_DCONF.contains(name.toLowerCase(Locale.ROOT))) {
                paths.add("/org/gnome/" + name.toLowerCase(Locale.ROOT) + "/");
                if (name.toLowerCase(Locale.ROOT).startsWith("gnome-")) {
                    String rest = name.toLowerCase(Locale.ROOT).substring("gnome-".length());
                    if (!SHARED_DCONF.contains(rest)) {
                        paths.add("/org/gnome/" + rest + "/");
                    }
                }
            }
        }
        paths.removeIf(p -> SHARED_DCONF.contains(lastPart(p).toLowerCase(Locale.ROOT)) || p.equals("/org/gnome/"));
        return List.copyOf(paths);
    }

    /** The dconf candidates that have settings, as {@code exists} says. */
    public static List<Item> dconf(DesktopEntry entry, Predicate<String> exists) {
        List<Item> items = new ArrayList<>();
        for (String path : dconfCandidates(entry)) {
            if (exists.test(path)) {
                items.add(new Item(Kind.DCONF, path, "Settings (dconf)"));
            }
        }
        return List.copyOf(items);
    }

    private static String lastPart(String dconfPath) {
        String trimmed = dconfPath.substring(0, dconfPath.length() - 1);
        return trimmed.substring(trimmed.lastIndexOf('/') + 1);
    }

    private static void addIfExists(List<Item> items, Path path, String area) {
        if (Files.isDirectory(path)) {
            items.add(new Item(Kind.FOLDER, path.toString(), area));
        }
    }

    private static List<Path> children(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> list = Files.list(dir)) {
            return list.sorted().toList();
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    /** The size of a file or folder, in bytes, counting what can be read. */
    public static long size(Path path) {
        if (!Files.isDirectory(path)) {
            try {
                return Files.size(path);
            } catch (IOException gone) {
                return 0;
            }
        }
        try (Stream<Path> walk = Files.walk(path)) {
            return walk.filter(Files::isRegularFile).mapToLong(p -> {
                try {
                    return Files.size(p);
                } catch (IOException gone) {
                    return 0;
                }
            }).sum();
        } catch (IOException | java.io.UncheckedIOException unreadable) {
            return 0;
        }
    }
}
