package com.dframework.apps;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One of the user's background services: a systemd user unit, as
 * {@code systemctl --user list-units} reports it. On Linux these are what
 * keep sound (PipeWire), the keyring, portals and file-system helpers
 * going, and restarting one is often the fix when they stop working.
 *
 * @param unit        the unit's name, such as {@code pipewire.service}
 * @param load        whether systemd found its definition ({@code loaded}, {@code not-found}, …)
 * @param active      {@code active}, {@code inactive}, {@code failed}, …
 * @param sub         the detail, such as {@code running}, {@code exited} or {@code dead}
 * @param description its own one-line description
 */
public record Service(String unit, String load, String active, String sub, String description) {

    /** The command whose output {@link #parse} reads. */
    public static List<String> listCommand() {
        return List.of("systemctl", "--user", "list-units", "--type=service", "--all", "--no-legend", "--plain",
                "--no-pager");
    }

    /** The command for an action on a service: {@code restart}, {@code stop} or {@code start}. */
    public static List<String> actionCommand(String action, String unit) {
        return List.of("systemctl", "--user", action, unit);
    }

    /** {@code journalctl --user -u unit -n lines}: the service's recent log, message text only. */
    public static List<String> logCommand(String unit, int lines) {
        return List.of("journalctl", "--user", "-u", unit, "-n", Integer.toString(lines), "--no-pager", "-o", "cat");
    }

    /**
     * On Windows: one of the shell's own programs (Explorer, the clipboard
     * panel's host…), listed with the services because restarting one is
     * the usual fix. Their "unit" is the program's file name.
     */
    public boolean isShellHelper() {
        return unit.toLowerCase(Locale.ROOT).endsWith(".exe");
    }

    public boolean isRunning() {
        return active.equals("active");
    }

    public boolean isFailed() {
        return active.equals("failed");
    }

    /**
     * Whether stopping it would end the session or leave the desktop unusable:
     * the message bus, the session manager, the window manager and shell.
     * These may be restarted, with a warning, but never stopped from App
     * Manager. Restarting Plasma's shell, for example, is a common fix for
     * KDE's clipboard (Klipper runs inside it).
     */
    public boolean isSessionCritical() {
        if (isShellHelper()) {
            return true;
        }
        String u = unit.toLowerCase(Locale.ROOT);
        return u.equals("dbus.service") || u.equals("dbus-broker.service")
                || u.startsWith("gnome-session") || u.startsWith("org.gnome.shell")
                || u.startsWith("gnome-shell") || u.startsWith("plasma-ksmserver")
                || u.startsWith("plasma-kwin") || u.startsWith("plasma-plasmashell")
                || u.equals("systemd-exit.service") || u.startsWith("graphical-session");
    }

    /** Whether restarting it may close windows or log you out, so the user should be warned first. */
    public boolean restartNeedsWarning() {
        return isSessionCritical();
    }

    /**
     * Reads {@code systemctl --user list-units --type=service --all
     * --no-legend --plain}: four columns, then the description, which may
     * have spaces.
     */
    public static List<Service> parse(List<String> lines) {
        List<Service> services = new ArrayList<>();
        for (String line : lines) {
            String[] f = line.strip().split("\\s+", 5);
            if (f.length < 4 || !f[0].contains(".")) {
                continue;
            }
            services.add(new Service(f[0], f[1], f[2], f[3], f.length > 4 ? f[4] : ""));
        }
        return List.copyOf(services);
    }
}
