package com.dframework.apps;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The commands App Manager runs on Linux, built here and nowhere else, so
 * what "Under the hood" shows is exactly what runs. None goes through a
 * shell.
 */
public final class AppCommands {

    /** The signals App Manager sends, by the names {@code kill} takes. */
    public enum Signal {
        /** Please quit: what closing a window or logging out sends. Apps may save first. */
        TERM,
        /** Quit now: the kernel ends the process; it can't refuse or clean up. */
        KILL,
        /** Carry on: resumes a stopped process. */
        CONT
    }

    private AppCommands() {
    }

    /** {@code kill -SIGNAL pid…}. */
    public static List<String> kill(Signal signal, List<Long> pids) {
        if (pids.isEmpty()) {
            throw new IllegalArgumentException("No processes to signal");
        }
        List<String> command = new ArrayList<>(List.of("kill", "-" + signal.name()));
        pids.forEach(pid -> command.add(Long.toString(pid)));
        return List.copyOf(command);
    }

    /** {@code flatpak kill app-id}: ends every process in a Flatpak app's sandbox. */
    public static List<String> flatpakKill(String appId) {
        return List.of("flatpak", "kill", appId);
    }

    /**
     * Starts an app as the desktop would: {@code gio launch file.desktop}
     * (GLib's launcher, on GNOME and most other desktops), else
     * {@code gtk-launch id}, else the {@code Exec} line itself, detached with
     * {@code setsid -f} so it outlives App Manager.
     *
     * @param gio       whether {@code gio} is installed
     * @param gtkLaunch whether {@code gtk-launch} is installed
     */
    public static List<String> launch(DesktopEntry entry, boolean gio, boolean gtkLaunch) {
        if (gio) {
            return List.of("gio", "launch", entry.path().toString());
        }
        if (gtkLaunch) {
            return List.of("gtk-launch", entry.baseId());
        }
        List<String> command = new ArrayList<>(List.of("setsid", "-f"));
        command.addAll(entry.arguments());
        return List.copyOf(command);
    }

    /** {@code mkdir -p dir}. */
    public static List<String> makeFolder(Path dir) {
        return List.of("mkdir", "-p", dir.toString());
    }

    /**
     * {@code mv -T from to}: moves a file or folder, treating {@code to} as
     * the new name, never as a folder to move into. With {@code -n} it
     * never replaces anything already at {@code to}.
     */
    public static List<String> move(Path from, Path to) {
        return List.of("mv", "-n", "-T", from.toString(), to.toString());
    }

    /** {@code dconf dump /path/}: prints the settings under a dconf path, in a form {@code dconf load} reads back. */
    public static List<String> dconfDump(String dconfPath) {
        return List.of("dconf", "dump", dconfPath);
    }

    /** {@code dconf reset -f /path/}: removes every setting under a path, back to the defaults. */
    public static List<String> dconfReset(String dconfPath) {
        return List.of("dconf", "reset", "-f", dconfPath);
    }

    /** {@code dconf load /path/}, with its input from a saved dump. */
    public static List<String> dconfLoad(String dconfPath) {
        return List.of("dconf", "load", dconfPath);
    }

    /** {@code dconf list /path/}: what's under a path; nothing if it has no settings. */
    public static List<String> dconfList(String dconfPath) {
        return List.of("dconf", "list", dconfPath);
    }
}
