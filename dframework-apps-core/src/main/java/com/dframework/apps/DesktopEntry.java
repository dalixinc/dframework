package com.dframework.apps;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * An installed application, as a freedesktop {@code .desktop} file describes
 * it: what it's called, its icon, and the command that starts it.
 *
 * <p>Only the {@code [Desktop Entry]} group is read, and only entries of
 * {@code Type=Application}. Localised keys ({@code Name[fr]}) are ignored:
 * the plain key is the fallback every entry must have.
 *
 * @param id             the desktop file id, such as {@code org.gnome.Nautilus.desktop}
 * @param path           where the file is
 * @param name           what the app is called
 * @param comment        a one-line description, or empty
 * @param icon           an icon name or path, or empty
 * @param exec           the {@code Exec} line, unparsed
 * @param tryExec        a program that must exist for the entry to count, or empty
 * @param noDisplay      whether it's hidden from menus (helpers, handlers)
 * @param terminal       whether it runs in a terminal
 * @param startupWmClass the window class its windows have, or empty
 * @param flatpakId      the Flatpak application id ({@code X-Flatpak}), or empty
 * @param snapName       the Snap it comes from ({@code X-SnapInstanceName}), or empty
 */
public record DesktopEntry(String id, Path path, String name, String comment, String icon, String exec,
        String tryExec, boolean noDisplay, boolean terminal, String startupWmClass, String flatpakId,
        String snapName) {

    /**
     * How the app was installed, which decides how its processes are found
     * and where its data is. {@code PACKAGED} and {@code PROGRAM} are
     * Windows': a Store (MSIX) app, and a desktop program found by its window.
     */
    public enum Kind {
        NATIVE, FLATPAK, SNAP, PACKAGED, PROGRAM
    }

    /** The id prefix of a Windows Store app; the rest is its AUMID ({@code Family!App}). */
    static final String PACKAGE_PREFIX = "package:";
    /** The id prefix of a Windows desktop program; the rest is its executable's path. */
    static final String PROGRAM_PREFIX = "program:";

    /**
     * A Windows Store (MSIX) app, as {@code Get-StartApps} and
     * {@code Get-AppxPackage} describe it.
     *
     * @param aumid           its application user model id, {@code PackageFamilyName!AppId}
     * @param installLocation the package's folder, which its processes run from
     */
    public static DesktopEntry windowsPackage(String aumid, String name, String installLocation) {
        return new DesktopEntry(PACKAGE_PREFIX + aumid, Path.of(installLocation), name, "", "",
                "shell:AppsFolder\\" + aumid, "", false, false, "", "", "");
    }

    /**
     * A Windows desktop program, found running with a window.
     *
     * @param exe     its executable's full path
     * @param comment what its window says, or empty
     */
    public static DesktopEntry windowsProgram(String exe, String name, String comment) {
        return new DesktopEntry(PROGRAM_PREFIX + exe, Path.of(exe), name, comment, "", exe, "", false, false, "",
                "", "");
    }

    /** A Store app's AUMID ({@code Microsoft.ScreenSketch_8wekyb3d8bbwe!App}), or empty. */
    public String aumid() {
        return id.startsWith(PACKAGE_PREFIX) ? id.substring(PACKAGE_PREFIX.length()) : "";
    }

    /** A Store app's package family name ({@code Microsoft.ScreenSketch_8wekyb3d8bbwe}), or empty. */
    public String packageFamily() {
        String aumid = aumid();
        int bang = aumid.indexOf('!');
        return bang < 0 ? aumid : aumid.substring(0, bang);
    }

    /** A Store app's package name ({@code Microsoft.ScreenSketch}), as {@code Get-AppxPackage -Name} takes it. */
    public String packageName() {
        String family = packageFamily();
        int underscore = family.lastIndexOf('_');
        return underscore < 0 ? family : family.substring(0, underscore);
    }

    public Kind kind() {
        if (id.startsWith(PACKAGE_PREFIX)) {
            return Kind.PACKAGED;
        }
        if (id.startsWith(PROGRAM_PREFIX)) {
            return Kind.PROGRAM;
        }
        if (!flatpakId.isEmpty()) {
            return Kind.FLATPAK;
        }
        if (!snapName.isEmpty()) {
            return Kind.SNAP;
        }
        return Kind.NATIVE;
    }

    /** The command line, split as the spec says, with field codes such as {@code %U} removed. */
    public List<String> arguments() {
        return DesktopExec.arguments(exec);
    }

    /** The id without {@code .desktop}, as {@code gtk-launch} takes it. */
    public String baseId() {
        return id.endsWith(".desktop") ? id.substring(0, id.length() - ".desktop".length()) : id;
    }

    /**
     * Reads a desktop file's text.
     *
     * @return the entry, or empty if it isn't an application, is {@code Hidden}
     *         (deleted, in the spec's terms) or has no name or command
     */
    public static Optional<DesktopEntry> parse(String id, Path path, List<String> lines) {
        Map<String, String> keys = new HashMap<>();
        boolean inEntry = false;
        for (String raw : lines) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("[")) {
                inEntry = line.equals("[Desktop Entry]");
                continue;
            }
            int eq = line.indexOf('=');
            if (!inEntry || eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).strip();
            if (key.contains("[")) {
                continue;   // a translation
            }
            keys.putIfAbsent(key, unescape(line.substring(eq + 1).strip()));
        }
        if (!"Application".equals(keys.get("Type")) || isTrue(keys.get("Hidden"))) {
            return Optional.empty();
        }
        String name = keys.getOrDefault("Name", "");
        String exec = keys.getOrDefault("Exec", "");
        if (name.isEmpty() || exec.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new DesktopEntry(id, path, name, keys.getOrDefault("Comment", ""),
                keys.getOrDefault("Icon", ""), exec, keys.getOrDefault("TryExec", ""),
                isTrue(keys.get("NoDisplay")), isTrue(keys.get("Terminal")),
                keys.getOrDefault("StartupWMClass", ""), keys.getOrDefault("X-Flatpak", ""),
                keys.getOrDefault("X-SnapInstanceName", snapFromId(id, exec))));
    }

    private static boolean isTrue(String value) {
        return value != null && value.strip().toLowerCase(Locale.ROOT).equals("true");
    }

    /**
     * Snaps' desktop files are named {@code snap_app.desktop} and run
     * {@code /snap/bin/...}; older ones lack {@code X-SnapInstanceName}.
     */
    private static String snapFromId(String id, String exec) {
        int bin = exec.indexOf("/snap/bin/");
        if (bin < 0) {
            return "";
        }
        int underscore = id.indexOf('_');
        return underscore > 0 ? id.substring(0, underscore) : "";
    }

    /** The spec's escapes in string values: {@code \s \n \t \r \\}. */
    static String unescape(String value) {
        if (value.indexOf('\\') < 0) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                switch (next) {
                    case 's' -> out.append(' ');
                    case 'n' -> out.append('\n');
                    case 't' -> out.append('\t');
                    case 'r' -> out.append('\r');
                    case '\\' -> out.append('\\');
                    default -> out.append('\\').append(next);   // left for Exec's own quoting rules
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
