package com.dframework.apps;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;

/**
 * App Manager's engine on Linux: lists the user's apps and services, and
 * quits, restarts, resumes, launches, resets and restores them.
 *
 * <p>Everything it does to the system is a command, run without a shell
 * and returned as a {@link Step}, so a view can show and audit exactly what
 * ran. Its methods block: call them off the user-interface thread, one at a
 * time.
 *
 * <p>It refuses what would be unsafe, whatever a view allows:
 * <ul>
 * <li>only the user's own processes are listed, so only they can be signalled;</li>
 * <li>just before signalling, it lists processes again and only signals
 *     those that are still the same program, so a process id the system has
 *     since reused is never hit;</li>
 * <li>it won't quit the desktop itself ({@link App#isSessionCritical()}) or
 *     stop a session-critical service ({@link Service#isSessionCritical()});</li>
 * <li>Reset and Restore need the app to have quit, and never delete: Reset
 *     moves things into a {@link ResetBackup}, and Restore first moves aside
 *     whatever is there now.</li>
 * </ul>
 */
public final class AppManager {

    /** How long a polite quit gets before it's reported as not done. */
    public static final Duration QUIT_WAIT = Duration.ofSeconds(5);
    /** How long a forced quit gets: the kernel acts at once, unless a process is stuck in a driver. */
    public static final Duration FORCE_WAIT = Duration.ofSeconds(2);
    /** Programs' messages in English and numbers with a full stop, so the parsers can read them. */
    private static final Map<String, String> C_LOCALE = Map.of("LC_ALL", "C");

    /** Hears about progress, on the thread that called the engine. */
    public interface Listener {
        /** A command is about to run. */
        default void started(String purpose, String commandLine) {
        }

        /** A line it printed. */
        default void line(String line) {
        }

        /** Progress in words, such as waiting for an app to close. */
        default void note(String text) {
        }
    }

    /** A listener that ignores everything. */
    public static final Listener QUIET = new Listener() {
    };

    /**
     * One command that ran.
     *
     * @param purpose what it was for, in words
     * @param command what ran
     * @param input   the file its input came from, or {@code null}
     * @param outcome how it ended
     */
    public record Step(String purpose, List<String> command, Path input, CommandRunner.Outcome outcome) {

        /** The command as it would be typed in a terminal. */
        public String display() {
            return input == null ? CommandLines.display(command) : CommandLines.display(command, input);
        }

        public boolean succeeded() {
            return outcome.exitCode() == 0 && !outcome.cancelled();
        }
    }

    /**
     * What's running now.
     *
     * @param apps     every installed app, running or not
     * @param services the user's systemd services; empty without systemd
     * @param steps    the commands that found them out
     */
    public record Snapshot(List<App> apps, List<Service> services, Instant taken, List<Step> steps) {
    }

    /**
     * How an action went.
     *
     * @param action    the {@link AppsInfo} action it's audited as
     * @param subject   what it was done to: an app's or service's name
     * @param succeeded whether it did what was asked
     * @param summary   one sentence saying what happened
     * @param steps     the commands that ran
     * @param backup    for Reset (and Restore, which keeps what it replaces), the backup made
     */
    public record Result(String action, String subject, boolean succeeded, String summary, List<Step> steps,
            Optional<ResetBackup> backup) {

        static Result of(String action, String subject, boolean succeeded, String summary, List<Step> steps) {
            return new Result(action, subject, succeeded, summary, List.copyOf(steps), Optional.empty());
        }
    }

    /**
     * What Reset could move for an app.
     *
     * @param items what was found
     * @param steps the commands that looked (dconf's)
     */
    public record Found(List<AppData.Item> items, List<Step> steps) {
    }

    private final Path home;
    private final Map<String, String> env;
    private final long uid;
    private final long selfPid;
    private final Clock clock;
    private volatile CommandRunner current;
    private volatile boolean cancelled;

    /**
     * @param home    the user's home folder
     * @param env     the environment, for {@code PATH} and the XDG folders
     * @param uid     the user's id: only their processes are listed
     * @param selfPid this program's own process id, to warn before ending it
     */
    public AppManager(Path home, Map<String, String> env, long uid, long selfPid, Clock clock) {
        this.home = home;
        this.env = Map.copyOf(env);
        this.uid = uid;
        this.selfPid = selfPid;
        this.clock = clock;
    }

    /** An engine for whoever is running this program. */
    public static AppManager forThisUser() {
        return new AppManager(Path.of(System.getProperty("user.home")), System.getenv(), currentUid(),
                ProcessHandle.current().pid(), Clock.systemUTC());
    }

    /**
     * Whether App Manager works here: on Windows, or on Linux, which has
     * {@code /proc} and {@code ps}.
     */
    public static boolean isSupported() {
        return isWindows() || System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux")
                && CommandRunner.locate("ps").isPresent() && CommandRunner.locate("kill").isPresent();
    }

    /** Whether this is Windows, where {@link WindowsApps} does the listing and the commands are Windows'. */
    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }

    private String systemRoot() {
        return env.getOrDefault("SystemRoot", env.getOrDefault("SYSTEMROOT", "C:\\Windows"));
    }

    // ---- previews: what the views show under the hood --------------------------------------------

    /** The command that lists processes, as shown before anything is chosen. */
    public String previewListing() {
        return isWindows() ? CommandLines.display(WindowsApps.processCommand())
                : CommandLines.display(Proc.listCommand(0)).replace("-U 0", "-U $(id -u)");
    }

    /** The command Quit would run first for a running app. */
    public String previewQuit(App app) {
        return CommandLines.display(isWindows() ? WindowsApps.close(quitTargets(app, app.own()))
                : AppCommands.kill(AppCommands.Signal.TERM, quitTargets(app, app.own())));
    }

    /** The command Start would run. */
    public String previewLaunch(DesktopEntry entry) {
        return CommandLines.display(launchCommand(entry));
    }

    /** The command a service's main action (restart if it's running, start if not) would run. */
    public String previewService(Service service) {
        ServiceAction action = service.isRunning() ? ServiceAction.RESTART : ServiceAction.START;
        if (!isWindows()) {
            return CommandLines.display(Service.actionCommand(action.command(), service.unit()));
        }
        if (service.isShellHelper()) {
            WindowsApps.Helper helper = WindowsApps.helper(service.unit());
            return action == ServiceAction.RESTART ? CommandLines.display(WindowsApps.forceKillByName(helper.exe()))
                    : helper.start().isEmpty() ? previewListing()
                    : CommandLines.display(WindowsApps.start(helper.start()));
        }
        return CommandLines.display(WindowsApps.serviceCommand(action, service.unit()));
    }

    private static long currentUid() {
        try {
            return ((Number) Files.getAttribute(Path.of("/proc/self"), "unix:uid")).longValue();
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException notLinux) {
            return -1;
        }
    }

    public Path home() {
        return home;
    }

    /** This program's own process id. */
    public long selfPid() {
        return selfPid;
    }

    /** Stops the command running now, and any waiting for an app to close. */
    public void cancel() {
        cancelled = true;
        CommandRunner runner = current;
        if (runner != null) {
            runner.cancel();
        }
    }

    // ---- listing --------------------------------------------------------------------------------

    /** Lists the installed apps, the user's processes, and their services. */
    public Snapshot snapshot(Listener listener) {
        cancelled = false;
        if (isWindows()) {
            Step list = run("List your apps, processes and services", WindowsApps.listCommand(), null, listener);
            WindowsApps.Listing found = WindowsApps.parse(list.outcome().lines(), systemRoot());
            return new Snapshot(found.apps(), found.services(), clock.instant(), List.of(list));
        }
        List<Step> steps = new ArrayList<>();
        List<DesktopEntry> entries = DesktopEntries.scan(DesktopEntries.dataDirs(env, home));
        Step ps = run("List your processes", Proc.listCommand(uid), null, listener);
        steps.add(ps);
        Map<Long, String> flatpaks = Map.of();
        if (has("flatpak")) {
            Step fp = run("List Flatpak apps' sandboxes", FlatpakInstances.listCommand(), null, listener);
            steps.add(fp);
            flatpaks = fp.succeeded() ? FlatpakInstances.parse(fp.outcome().lines()) : Map.of();
        }
        List<Service> services = List.of();
        if (has("systemctl")) {
            Step sc = run("List your background services", Service.listCommand(), null, listener);
            steps.add(sc);
            services = sc.succeeded() ? Service.parse(sc.outcome().lines()) : List.of();
        }
        List<Proc> procs = ps.succeeded() ? Proc.parse(ps.outcome().lines()) : List.of();
        List<App> apps = new AppMatcher(AppMatcher.onPath(env.getOrDefault("PATH", ""))).match(entries, procs, flatpaks);
        return new Snapshot(apps, services, clock.instant(), List.copyOf(steps));
    }

    // ---- quitting -------------------------------------------------------------------------------

    /**
     * Asks an app to quit, as closing it would: SIGTERM to its main
     * processes (and SIGCONT to any that are stopped, so they can act on
     * it), then waits up to {@link #QUIT_WAIT} for them all to go.
     */
    public Result quit(App app, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        Optional<Result> refused = refuseIfDesktop(AppsInfo.QUIT_ACTION, app);
        if (refused.isPresent()) {
            return refused.get();
        }
        List<Proc> live = stillRunning(app, steps, listener);
        if (live.isEmpty()) {
            return Result.of(AppsInfo.QUIT_ACTION, app.name(), true, app.name() + " had already closed.", steps);
        }
        boolean closed = politeQuit(app, live, steps, listener);
        return Result.of(AppsInfo.QUIT_ACTION, app.name(), closed, closed ? app.name() + " quit."
                : app.name() + " is still running after " + QUIT_WAIT.toSeconds() + " seconds. It may be asking"
                        + " to save something, or not responding: Force quit ends it at once.", steps);
    }

    /** Ends an app at once: SIGKILL to all its processes ({@code flatpak kill} for a Flatpak). */
    public Result forceQuit(App app, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        Optional<Result> refused = refuseIfDesktop(AppsInfo.FORCE_QUIT_ACTION, app);
        if (refused.isPresent()) {
            return refused.get();
        }
        List<Proc> live = stillRunning(app, steps, listener);
        if (live.isEmpty()) {
            return Result.of(AppsInfo.FORCE_QUIT_ACTION, app.name(), true, app.name() + " had already closed.", steps);
        }
        boolean gone = forced(app, live, steps, listener);
        return Result.of(AppsInfo.FORCE_QUIT_ACTION, app.name(), gone, gone ? app.name() + " was ended."
                : app.name() + " is still there. A process waiting on a disk or device can't be ended until"
                        + " it returns; " + stuckNote(live), steps);
    }

    /** Resumes an app's stopped processes with SIGCONT. */
    public Result resume(App app, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        List<Proc> stopped = stillRunning(app, steps, listener).stream().filter(Proc::isStopped).toList();
        if (stopped.isEmpty()) {
            return Result.of(AppsInfo.RESUME_ACTION, app.name(), true, app.name() + " wasn't stopped.", steps);
        }
        Step cont = run("Resume its stopped processes", AppCommands.kill(AppCommands.Signal.CONT,
                pids(stopped)), null, listener);
        steps.add(cont);
        return Result.of(AppsInfo.RESUME_ACTION, app.name(), cont.succeeded(),
                cont.succeeded() ? app.name() + " was resumed." : "Couldn't resume " + app.name() + ".", steps);
    }

    /** Quits an app (forcing it if it won't go) and starts it again. */
    public Result restart(App app, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        Optional<Result> refused = refuseIfDesktop(AppsInfo.RESTART_ACTION, app);
        if (refused.isPresent()) {
            return refused.get();
        }
        boolean forced = false;
        List<Proc> live = stillRunning(app, steps, listener);
        if (!live.isEmpty() && !politeQuit(app, live, steps, listener)) {
            if (cancelled) {
                return Result.of(AppsInfo.RESTART_ACTION, app.name(), false, "Stopped.", steps);
            }
            listener.note(app.name() + " didn't quit in time, so it's being ended.");
            forced = true;
            if (!forced(app, stillRunning(app, steps, listener), steps, listener)) {
                return Result.of(AppsInfo.RESTART_ACTION, app.name(), false, app.name()
                        + " couldn't be ended, so it wasn't started again.", steps);
            }
        }
        Step launch = launchStep(app.entry(), listener);
        steps.add(launch);
        String how = forced ? " It had to be forced to quit." : "";
        return Result.of(AppsInfo.RESTART_ACTION, app.name(), launch.succeeded(), launch.succeeded()
                ? app.name() + " was restarted." + how : app.name() + " quit, but didn't start again." + how, steps);
    }

    /** Starts an app that isn't running. */
    public Result launch(DesktopEntry entry, Listener listener) {
        cancelled = false;
        Step launch = launchStep(entry, listener);
        return Result.of(AppsInfo.LAUNCH_ACTION, entry.name(), launch.succeeded(), launch.succeeded()
                ? entry.name() + " was started." : entry.name() + " didn't start.", List.of(launch));
    }

    private Optional<Result> refuseIfDesktop(String action, App app) {
        if (app.isSessionCritical()) {
            return Optional.of(Result.of(action, app.name(), false, app.name() + " is part of the desktop itself:"
                    + " quitting it could end your session, so App Manager won't.", List.of()));
        }
        return Optional.empty();
    }

    private boolean politeQuit(App app, List<Proc> live, List<Step> steps, Listener listener) {
        List<Long> targets = quitTargets(app, live);
        if (isWindows()) {
            steps.add(run("Ask it to close its windows", WindowsApps.close(targets), null, listener));
            listener.note("Waiting up to " + QUIT_WAIT.toSeconds() + " seconds for " + app.name() + " to close…");
            return waitForExit(pids(live), QUIT_WAIT);
        }
        steps.add(run("Ask it to quit", AppCommands.kill(AppCommands.Signal.TERM, targets), null, listener));
        List<Proc> stopped = live.stream().filter(Proc::isStopped).toList();
        if (!stopped.isEmpty()) {
            steps.add(run("Wake its stopped processes, so they can quit", AppCommands.kill(AppCommands.Signal.CONT,
                    pids(stopped)), null, listener));
        }
        listener.note("Waiting up to " + QUIT_WAIT.toSeconds() + " seconds for " + app.name() + " to close…");
        return waitForExit(pids(live), QUIT_WAIT);
    }

    private boolean forced(App app, List<Proc> live, List<Step> steps, Listener listener) {
        if (live.isEmpty()) {
            return true;
        }
        if (isWindows()) {
            steps.add(run("End all its processes", WindowsApps.forceKill(pids(live)), null, listener));
        } else if (app.entry().kind() == DesktopEntry.Kind.FLATPAK && has("flatpak")) {
            steps.add(run("End everything in its sandbox", AppCommands.flatpakKill(app.entry().flatpakId()), null,
                    listener));
        } else {
            steps.add(run("End all its processes", AppCommands.kill(AppCommands.Signal.KILL, pids(live)), null,
                    listener));
        }
        return waitForExit(pids(live), FORCE_WAIT);
    }

    /**
     * Whom a polite quit asks: the app's roots. In a Flatpak, the sandbox
     * ({@code bwrap}) isn't the app, so it's the first process inside.
     */
    static List<Long> quitTargets(App app, List<Proc> live) {
        Set<Long> livePids = new LinkedHashSet<>(pids(live));
        // On Windows, closing politely means closing windows: ask the processes that have them.
        List<Long> windowed = isWindows() ? live.stream().filter(Proc::hasWindow).map(Proc::pid).toList() : List.of();
        if (!windowed.isEmpty()) {
            return windowed;
        }
        if (app.entry().kind() == DesktopEntry.Kind.FLATPAK) {
            Map<Long, Proc> byPid = new HashMap<>();
            live.forEach(p -> byPid.put(p.pid(), p));
            List<Long> inside = live.stream()
                    .filter(p -> !p.programName().equals("bwrap"))
                    .filter(p -> byPid.containsKey(p.ppid()) && byPid.get(p.ppid()).programName().equals("bwrap"))
                    .map(Proc::pid).toList();
            if (!inside.isEmpty()) {
                return inside;
            }
        }
        List<Long> roots = app.roots().stream().filter(livePids::contains).toList();
        return roots.isEmpty() ? List.copyOf(livePids) : roots;
    }

    private static String stuckNote(List<Proc> live) {
        return live.stream().anyMatch(Proc::isUninterruptible)
                ? "one of its processes is waiting on one now." : "try again in a moment.";
    }

    /**
     * Lists processes again and keeps those of the app's that are still the
     * same program: same command line, and running at least as long as
     * before. A process id reused since the last list is left alone.
     */
    private List<Proc> stillRunning(App app, List<Step> steps, Listener listener) {
        if (!app.isRunning()) {
            return List.of();
        }
        Step ps = run("Check it's still running", isWindows() ? WindowsApps.processCommand() : Proc.listCommand(uid),
                null, listener);
        steps.add(ps);
        if (!ps.succeeded()) {
            return List.of();
        }
        Map<Long, Proc> now = new HashMap<>();
        (isWindows() ? WindowsApps.processes(ps.outcome().lines()).stream().map(WindowsApps.WinProc::proc).toList()
                : Proc.parse(ps.outcome().lines())).forEach(p -> now.put(p.pid(), p));
        List<Proc> live = new ArrayList<>();
        for (Proc before : app.own()) {
            Proc after = now.get(before.pid());
            if (after != null && after.args().equals(before.args()) && after.elapsedSec() >= before.elapsedSec()
                    && !after.isZombie()) {
                live.add(after);
            }
        }
        return List.copyOf(live);
    }

    /** Polls until every process has gone (or is a zombie, which has exited), or time runs out. */
    private boolean waitForExit(List<Long> pids, Duration wait) {
        long deadline = System.nanoTime() + wait.toNanos();
        while (true) {
            if (pids.stream().allMatch(AppManager::gone)) {
                return true;
            }
            if (cancelled || System.nanoTime() > deadline) {
                return false;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    static boolean gone(long pid) {
        Optional<ProcessHandle> handle = ProcessHandle.of(pid);
        if (handle.isEmpty() || !handle.get().isAlive()) {
            return true;
        }
        if (!Files.isDirectory(Path.of("/proc"))) {
            return false;   // no /proc (Windows): alive is alive
        }
        try {
            String stat = Files.readString(Path.of("/proc", Long.toString(pid), "stat"));
            int close = stat.lastIndexOf(')');
            return close >= 0 && close + 2 < stat.length() && stat.charAt(close + 2) == 'Z';
        } catch (IOException vanished) {
            return true;
        }
    }

    private static List<Long> pids(List<Proc> procs) {
        return procs.stream().map(Proc::pid).toList();
    }

    // ---- launching ------------------------------------------------------------------------------

    /**
     * Runs the launcher with its output discarded: an app inherits its
     * launcher's output, and reading it would wait until the app quit.
     */
    private Step launchStep(DesktopEntry entry, Listener listener) {
        List<String> command = launchCommand(entry);
        String purpose = "Start " + entry.name();
        listener.started(purpose, CommandLines.display(command));
        long start = System.nanoTime();
        int exit;
        List<String> lines = new ArrayList<>();
        try {
            Process p = new ProcessBuilder(command).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD)
                    .redirectInput(Redirect.from(new java.io.File(isWindows() ? "NUL" : "/dev/null"))).start();
            if (p.waitFor(10, TimeUnit.SECONDS)) {
                exit = p.exitValue();
            } else {
                exit = 0;   // a launcher that stays is the app itself (setsid's child): it started
                lines.add("(still running after 10 seconds: it's the app itself)");
            }
        } catch (IOException e) {
            exit = 127;
            lines.add(command.get(0) + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            exit = 130;
        }
        if (exit != 0 && lines.isEmpty()) {
            lines.add("The launcher exited with code " + exit + ".");
        }
        lines.forEach(listener::line);
        return new Step(purpose, command, null, new CommandRunner.Outcome(exit,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), false, false, List.copyOf(lines)));
    }

    private List<String> launchCommand(DesktopEntry entry) {
        return isWindows() ? WindowsApps.launch(entry) : AppCommands.launch(entry, has("gio"), has("gtk-launch"));
    }

    // ---- reset and restore ----------------------------------------------------------------------

    /** Finds what Reset could move for an app: its folders and files, and its dconf settings. */
    public Found findData(DesktopEntry entry, Listener listener) {
        if (isWindows()) {
            // Windows resets a Store app itself; it can't reset a desktop program.
            return new Found(entry.kind() == DesktopEntry.Kind.PACKAGED ? List.of(new AppData.Item(
                    AppData.Kind.PACKAGE, entry.packageName(), "Everything it stores")) : List.of(), List.of());
        }
        List<AppData.Item> items = new ArrayList<>(AppData.files(entry, home));
        List<Step> steps = new ArrayList<>();
        if (has("dconf")) {
            Map<String, Set<String>> listings = new HashMap<>();
            for (String path : AppData.dconfCandidates(entry)) {
                String parent = parentOf(path);
                if (!listings.containsKey(parent)) {
                    Step list = run("Look for its settings in dconf", AppCommands.dconfList(parent), null, listener);
                    steps.add(list);
                    listings.put(parent, list.succeeded() ? Set.copyOf(list.outcome().lines()) : Set.of());
                }
            }
            items.addAll(AppData.dconf(entry, path -> listings.getOrDefault(parentOf(path), Set.of())
                    .contains(lastPart(path) + "/")));
        }
        return new Found(List.copyOf(items), List.copyOf(steps));
    }

    private static String parentOf(String dconfPath) {
        String trimmed = dconfPath.substring(0, dconfPath.length() - 1);
        return trimmed.substring(0, trimmed.lastIndexOf('/') + 1);
    }

    private static String lastPart(String dconfPath) {
        String trimmed = dconfPath.substring(0, dconfPath.length() - 1);
        return trimmed.substring(trimmed.lastIndexOf('/') + 1);
    }

    /**
     * Resets an app by moving the chosen items into a new backup: folders
     * and files are moved; dconf settings are saved to a file, then reset.
     * The app must have quit, or it would write its settings straight back.
     */
    public Result reset(App app, List<AppData.Item> items, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        if (!stillRunning(app, steps, listener).isEmpty()) {
            return Result.of(AppsInfo.RESET_ACTION, app.name(), false, "Quit " + app.name()
                    + " first: while it runs, it would write its settings straight back.", steps);
        }
        if (items.isEmpty()) {
            return Result.of(AppsInfo.RESET_ACTION, app.name(), false, "Nothing was chosen to reset.", steps);
        }
        Optional<AppData.Item> pkg = items.stream().filter(i -> i.kind() == AppData.Kind.PACKAGE).findFirst();
        if (pkg.isPresent()) {
            Step reset = run("Have Windows reset it", WindowsApps.resetPackage(pkg.get().location()), null, listener);
            steps.add(reset);
            return Result.of(AppsInfo.RESET_ACTION, app.name(), reset.succeeded(), reset.succeeded()
                    ? app.name() + " was reset: Windows cleared its data. It starts as if new."
                    : reset.outcome().exitCode() == 2 ? app.name() + "'s package wasn't found, so it wasn't reset."
                    : "Windows couldn't reset " + app.name() + ". Settings › Apps › Installed apps › "
                            + app.name() + " › Advanced options has the same Reset.", steps);
        }
        Optional<ResetBackup> backup = moveAside(app.entry(), items, steps, listener);
        int moved = backup.map(b -> b.items().size()).orElse(0);
        boolean all = moved == items.size();
        String summary = moved == 0 ? "Nothing could be moved, so " + app.name() + " wasn't reset."
                : all ? app.name() + " was reset. What it had is kept in " + backup.get().folder()
                        + ", and Restore puts it back."
                : app.name() + " was partly reset: " + moved + " of " + items.size()
                        + " items were moved. Restore puts them back.";
        return new Result(AppsInfo.RESET_ACTION, app.name(), all, summary, List.copyOf(steps),
                moved == 0 ? Optional.empty() : backup);
    }

    /** Moves items into a new backup folder and writes its manifest; stops at the first failure. */
    private Optional<ResetBackup> moveAside(DesktopEntry entry, List<AppData.Item> items, List<Step> steps,
            Listener listener) {
        Path folder = ResetBackup.newFolder(home, entry, clock.instant());
        Step mkdir = run("Make the backup folder", AppCommands.makeFolder(folder), null, listener);
        steps.add(mkdir);
        if (!mkdir.succeeded()) {
            return Optional.empty();
        }
        List<ResetBackup.Saved> saved = new ArrayList<>();
        for (AppData.Item item : items) {
            String name = ResetBackup.savedName(saved.size() + 1, item);
            Path target = folder.resolve(name);
            boolean ok = switch (item.kind()) {
                case FOLDER, FILE -> {
                    if (!Files.exists(item.path(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                        yield false;
                    }
                    Step mv = run("Move " + item.area().toLowerCase(java.util.Locale.ROOT) + " aside",
                            AppCommands.move(item.path(), target), null, listener);
                    steps.add(mv);
                    yield mv.succeeded() && Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                            && !Files.exists(item.path(), java.nio.file.LinkOption.NOFOLLOW_LINKS);
                }
                case DCONF -> {
                    Step dump = run("Save its dconf settings", AppCommands.dconfDump(item.location()), null, listener);
                    steps.add(dump);
                    if (!dump.succeeded()) {
                        yield false;
                    }
                    try {
                        Files.write(target, dump.outcome().lines(), StandardCharsets.UTF_8);
                    } catch (IOException e) {
                        listener.note("Couldn't save " + target + ": " + e.getMessage());
                        yield false;
                    }
                    Step reset = run("Reset its dconf settings", AppCommands.dconfReset(item.location()), null,
                            listener);
                    steps.add(reset);
                    yield reset.succeeded();
                }
                case PACKAGE -> false;   // Windows resets a package itself: reset() handles it before this
            };
            if (!ok) {
                break;
            }
            saved.add(new ResetBackup.Saved(item, name));
        }
        if (saved.isEmpty()) {
            return Optional.empty();
        }
        ResetBackup backup = new ResetBackup(folder, entry.id(), entry.name(), clock.instant(), saved);
        try {
            backup.save();
        } catch (IOException e) {
            listener.note("Couldn't write the backup's list of contents: " + e.getMessage());
        }
        return Optional.of(backup);
    }

    /** An app's backups, newest first. */
    public List<ResetBackup> backups(DesktopEntry entry) {
        if (isWindows()) {
            return List.of();   // Windows' own reset keeps no backup
        }
        return ResetBackup.list(home, entry);
    }

    /**
     * Puts a backup back. Whatever the app has made since the reset is
     * moved into a new backup first, so a restore can be undone too. The
     * restored backup's manifest is renamed, so it's no longer offered.
     */
    public Result restore(App app, ResetBackup backup, Listener listener) {
        cancelled = false;
        List<Step> steps = new ArrayList<>();
        if (!stillRunning(app, steps, listener).isEmpty()) {
            return Result.of(AppsInfo.RESTORE_ACTION, app.name(), false, "Quit " + app.name()
                    + " first: while it runs, it would overwrite what's restored.", steps);
        }
        List<AppData.Item> present = new ArrayList<>();
        for (ResetBackup.Saved s : backup.items()) {
            AppData.Item item = s.item();
            if (item.kind() == AppData.Kind.DCONF
                    || Files.exists(item.path(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                present.add(item);
            }
        }
        Optional<ResetBackup> kept = Optional.empty();
        if (!present.isEmpty()) {
            listener.note("Keeping what " + app.name() + " has now, in case you want it back…");
            kept = moveAside(app.entry(), present, steps, listener);
            if (kept.map(k -> k.items().size()).orElse(0) != present.size()) {
                return new Result(AppsInfo.RESTORE_ACTION, app.name(), false, "What " + app.name()
                        + " has now couldn't all be moved aside, so nothing was restored.", List.copyOf(steps), kept);
            }
        }
        int restored = 0;
        for (ResetBackup.Saved s : backup.items()) {
            Path from = backup.folder().resolve(s.saved());
            AppData.Item item = s.item();
            boolean ok;
            if (item.kind() == AppData.Kind.DCONF) {
                Step load = run("Put its dconf settings back", AppCommands.dconfLoad(item.location()), from, listener);
                steps.add(load);
                ok = load.succeeded();
            } else {
                Path parent = item.path().getParent();
                if (parent != null && !Files.isDirectory(parent)) {
                    steps.add(run("Make the folder it goes in", AppCommands.makeFolder(parent), null, listener));
                }
                Step mv = run("Put it back", AppCommands.move(from, item.path()), null, listener);
                steps.add(mv);
                ok = mv.succeeded() && Files.exists(item.path(), java.nio.file.LinkOption.NOFOLLOW_LINKS);
            }
            if (ok) {
                restored++;
            }
        }
        boolean all = restored == backup.items().size();
        if (all) {
            try {
                Files.move(backup.folder().resolve("backup.properties"),
                        backup.folder().resolve("backup.restored.properties"));
            } catch (IOException e) {
                listener.note("Restored, but couldn't mark the backup as used: " + e.getMessage());
            }
        }
        String summary = all ? app.name() + "'s backup from " + backup.taken() + " was restored."
                + kept.map(k -> " What it had since is kept in " + k.folder() + ".").orElse("")
                : restored + " of " + backup.items().size() + " items were restored.";
        return new Result(AppsInfo.RESTORE_ACTION, app.name(), all, summary, List.copyOf(steps), kept);
    }

    // ---- services -------------------------------------------------------------------------------

    /** The actions a service can take. */
    public enum ServiceAction {
        RESTART, STOP, START;

        String command() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Restarts, stops or starts one of the user's services. Session-critical ones can't be stopped. */
    public Result service(ServiceAction action, Service service, Listener listener) {
        cancelled = false;
        if (action == ServiceAction.STOP && service.isSessionCritical()) {
            return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), false, service.unit() + " keeps your session"
                    + " running: stopping it could log you out, so App Manager won't.", List.of());
        }
        if (isWindows()) {
            return windowsService(action, service, listener);
        }
        Step step = run(switch (action) {
            case RESTART -> "Restart the service";
            case STOP -> "Stop the service";
            case START -> "Start the service";
        }, Service.actionCommand(action.command(), service.unit()), null, listener);
        String done = switch (action) {
            case RESTART -> " was restarted.";
            case STOP -> " was stopped.";
            case START -> " was started.";
        };
        return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), step.succeeded(), step.succeeded()
                ? service.unit() + done : "systemctl couldn't " + action.command() + " " + service.unit() + ".",
                List.of(step));
    }

    private Result windowsService(ServiceAction action, Service service, Listener listener) {
        if (service.isShellHelper()) {
            WindowsApps.Helper helper = WindowsApps.helper(service.unit());
            List<Step> steps = new ArrayList<>();
            if (action == ServiceAction.RESTART) {
                steps.add(run("End it", WindowsApps.forceKillByName(helper.exe()), null, listener));
                listener.note("Waiting for Windows to start " + helper.exe() + " again…");
                if (waitForProgram(helper.exe(), Duration.ofSeconds(4)) || helper.start().isEmpty()) {
                    return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), true, helper.description()
                            + " was restarted." + (helper.start().isEmpty() ? " Windows starts it again when it's"
                            + " next needed." : ""), steps);
                }
            }
            if (helper.start().isEmpty()) {
                // Not on the PATH, and Windows starts it on demand: nothing to run.
                return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), true, "Windows starts " + helper.exe()
                        + " when it's next needed (" + helper.description() + ").", steps);
            }
            Step start = run("Start it", WindowsApps.start(helper.start()), null, listener);
            steps.add(start);
            return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), start.succeeded(), start.succeeded()
                    ? helper.description() + (action == ServiceAction.RESTART ? " was restarted." : " was started.")
                    : "Couldn't start " + helper.exe() + ".", steps);
        }
        Step step = run(switch (action) {
            case RESTART -> "Restart the service";
            case STOP -> "Stop the service";
            case START -> "Start the service";
        }, WindowsApps.serviceCommand(action, service.unit()), null, listener);
        String denied = step.outcome().lines().stream().anyMatch(l -> l.contains("Cannot open")
                || l.contains("denied") || l.contains("PermissionDenied"))
                ? " Changing most services needs an administrator: run App Manager as administrator, or use"
                        + " the Services app (services.msc)." : "";
        return Result.of(AppsInfo.SERVICE_ACTION, service.unit(), step.succeeded(), step.succeeded()
                ? service.description() + " was " + switch (action) {
                    case RESTART -> "restarted.";
                    case STOP -> "stopped.";
                    case START -> "started.";
                } : "Windows couldn't " + action.command() + " " + service.description() + "." + denied,
                List.of(step));
    }

    /** Waits until a program (by file name) is running, or time runs out. */
    private boolean waitForProgram(String exe, Duration wait) {
        long deadline = System.nanoTime() + wait.toNanos();
        while (!cancelled && System.nanoTime() < deadline) {
            boolean running = ProcessHandle.allProcesses().anyMatch(p -> p.info().command()
                    .map(c -> Path.of(c).getFileName().toString().equalsIgnoreCase(exe)).orElse(false));
            if (running) {
                return true;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    /** A service's last 60 log lines, for an explanation; empty without journalctl (and on Windows). */
    public Optional<Step> serviceLog(Service service, Listener listener) {
        if (isWindows() || !has("journalctl")) {
            return Optional.empty();
        }
        return Optional.of(run("Read the service's recent log", Service.logCommand(service.unit(), 60), null,
                listener));
    }

    // ---- running commands -----------------------------------------------------------------------

    private boolean has(String program) {
        return AppMatcher.onPath(env.getOrDefault("PATH", "")).apply(program).isPresent();
    }

    private Step run(String purpose, List<String> command, Path input, Listener listener) {
        String display = input == null ? CommandLines.display(command) : CommandLines.display(command, input);
        listener.started(purpose, display);
        CommandRunner runner = new CommandRunner();
        current = runner;
        long start = System.nanoTime();
        CommandRunner.Outcome outcome;
        try {
            outcome = runner.run(command, C_LOCALE, input, listener::line);
        } catch (IOException e) {
            String message = command.get(0) + ": " + e.getMessage();
            listener.line(message);
            outcome = new CommandRunner.Outcome(127, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                    false, false, List.of(message));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            outcome = new CommandRunner.Outcome(130, 0, true, false, List.of());
        } finally {
            current = null;
        }
        return new Step(purpose, command, input, outcome);
    }
}
