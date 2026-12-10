package com.dframework.apps;

import java.util.List;

/**
 * An installed application and, if it's running, its processes.
 *
 * @param entry   what the desktop file says about it
 * @param own     the app's own processes: those running its program (for a
 *                Flatpak, everything in its sandbox). The first are its
 *                roots, whose parents aren't the app's.
 * @param roots   the process ids of the roots: what a polite quit signals
 * @param started processes the app started that run other programs, such
 *                as the shells in a terminal. They usually end with it.
 * @param below   every process descending from the app's, whoever owns them:
 *                a program started in a terminal belongs to its own app, but
 *                still ends when the terminal does
 */
public record App(DesktopEntry entry, List<Proc> own, List<Long> roots, List<Proc> started, java.util.Set<Long> below) {

    /** How it's doing, as far as the process table can tell. */
    public enum State {
        /** Not running. */
        NOT_RUNNING,
        /** Running normally (which includes sleeping, waiting for you). */
        RUNNING,
        /** Stopped by a signal or debugger: frozen until resumed. */
        STOPPED,
        /** On Windows: a window isn't responding. */
        NOT_RESPONDING,
        /** Waiting on the disk or a driver, which can look like a hang. */
        WAITING_ON_DEVICE,
        /** Exited, but its parent hasn't collected it. */
        ZOMBIE
    }

    public App {
        own = List.copyOf(own);
        roots = List.copyOf(roots);
        started = List.copyOf(started);
        below = java.util.Set.copyOf(below);
    }

    /** An app whose processes have no descendants beyond those it started. */
    public App(DesktopEntry entry, List<Proc> own, List<Long> roots, List<Proc> started) {
        this(entry, own, roots, started, java.util.Set.of());
    }

    public static App notRunning(DesktopEntry entry) {
        return new App(entry, List.of(), List.of(), List.of());
    }

    public String name() {
        return entry.name();
    }

    public boolean isRunning() {
        return !own.isEmpty();
    }

    /** Memory in use by its own processes, in KiB. Shared pages are counted in each, as in {@code ps}. */
    public long memoryKb() {
        return own.stream().mapToLong(Proc::rssKb).sum();
    }

    public double cpuPercent() {
        return own.stream().mapToDouble(Proc::cpuPercent).sum();
    }

    /** How long its longest-running process has run, in seconds. */
    public long uptimeSec() {
        return own.stream().mapToLong(Proc::elapsedSec).max().orElse(0);
    }

    public State state() {
        if (own.isEmpty()) {
            return State.NOT_RUNNING;
        }
        List<Proc> rootProcs = own.stream().filter(p -> roots.contains(p.pid())).toList();
        if (!rootProcs.isEmpty() && rootProcs.stream().allMatch(Proc::isZombie)) {
            return State.ZOMBIE;
        }
        if (own.stream().anyMatch(Proc::isStopped)) {
            return State.STOPPED;
        }
        if (own.stream().anyMatch(Proc::isNotResponding)) {
            return State.NOT_RESPONDING;
        }
        if (rootProcs.stream().anyMatch(Proc::isUninterruptible)) {
            return State.WAITING_ON_DEVICE;
        }
        return State.RUNNING;
    }

    /**
     * Programs the desktop itself runs on. Quitting one can end the session
     * (on Wayland, the shell <i>is</i> the display server), so App Manager
     * never quits them; Plasma's and GNOME's own restart routes, such as
     * restarting {@code plasma-plasmashell.service}, are the safe way.
     */
    private static final java.util.Set<String> SESSION_PROGRAMS = java.util.Set.of("gnome-shell", "plasmashell",
            "kwin_x11", "kwin_wayland", "ksmserver", "gnome-session-binary", "gnome-session", "Xorg", "Xwayland",
            "mutter", "systemd", "dbus-daemon", "dbus-broker", "cinnamon", "xfwm4", "xfce4-session", "sway",
            "Hyprland", "budgie-wm", "muffin", "marco", "mate-session");

    /** Whether it's part of the desktop itself, and so can't be quit from App Manager. */
    public boolean isSessionCritical() {
        return own.stream().anyMatch(p -> SESSION_PROGRAMS.contains(p.programName()));
    }

    /**
     * Whether quitting it could also end {@code pid}, such as the JVM showing
     * App Manager: one of its processes, or anything descending from them.
     */
    public boolean contains(long pid) {
        return own.stream().anyMatch(p -> p.pid() == pid) || started.stream().anyMatch(p -> p.pid() == pid)
                || below.contains(pid);
    }

    /** Every process id, its own and those it started. */
    public List<Long> allPids() {
        return java.util.stream.Stream.concat(own.stream(), started.stream()).map(Proc::pid).toList();
    }

    /** Its own process ids. */
    public List<Long> ownPids() {
        return own.stream().map(Proc::pid).toList();
    }
}
