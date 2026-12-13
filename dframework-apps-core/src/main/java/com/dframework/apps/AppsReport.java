package com.dframework.apps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.dframework.core.exec.CommandRunner;

/**
 * What App Manager says, in one place, so the Swing and JavaFX views word
 * everything alike and audit the same details.
 */
public final class AppsReport {

    /** The caption over "Under the hood". */
    public static final String COMMAND_CAPTION = "These are the commands App Manager runs. Copy one to run it yourself:";

    public static final String NOT_SUPPORTED = "App Manager works on Linux and Windows: on Linux it needs ps,"
            + " kill and /proc."
            + " Windows support is planned.";

    public static final String NOTHING_SELECTED = "Choose an app to see what it's running and what you can do.";

    private AppsReport() {
    }

    /** Memory, as people read it: {@code 340 MB}, {@code 1.2 GB}. Binary units, like {@code ps}. */
    public static String memory(long kb) {
        if (kb < 1024) {
            return kb + " KB";
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format(Locale.ROOT, "%.0f MB", mb);
        }
        return String.format(Locale.ROOT, "%.1f GB", mb / 1024);
    }

    /** How long something has run: {@code 45 s}, {@code 12 min}, {@code 3 h 5 min}, {@code 2 days}. */
    public static String uptime(long seconds) {
        if (seconds < 60) {
            return seconds + " s";
        }
        long minutes = seconds / 60;
        if (minutes < 60) {
            return minutes + " min";
        }
        long hours = minutes / 60;
        if (hours < 48) {
            return hours + " h " + (minutes % 60) + " min";
        }
        return (hours / 24) + " days";
    }

    /** A CPU share, as {@code ps} gives it: over the process's lifetime, not this moment. */
    public static String cpu(double percent) {
        return String.format(Locale.ROOT, "%.1f%%", percent);
    }

    public static String state(App.State state) {
        return switch (state) {
            case NOT_RUNNING -> "Not running";
            case RUNNING -> "Running";
            case STOPPED -> "Stopped (frozen until resumed)";
            case NOT_RESPONDING -> "Not responding";
            case WAITING_ON_DEVICE -> "Waiting on a disk or device";
            case ZOMBIE -> "Exited, not yet collected";
        };
    }

    /** One line about a running app: its state, memory and how many processes. */
    public static String summary(App app) {
        if (!app.isRunning()) {
            return "Not running";
        }
        int count = app.own().size();
        return state(app.state()) + " · " + memory(app.memoryKb()) + " · " + count
                + (count == 1 ? " process" : " processes") + " · for " + uptime(app.uptimeSec());
    }

    /** How the app was installed, in words. */
    public static String kind(DesktopEntry entry) {
        return switch (entry.kind()) {
            case FLATPAK -> "Flatpak (" + entry.flatpakId() + ")";
            case SNAP -> "Snap (" + entry.snapName() + ")";
            case NATIVE -> "Installed with the system";
            case PACKAGED -> "Microsoft Store app (" + entry.packageFamily() + ")";
            case PROGRAM -> "Desktop program (" + entry.path() + ")";
        };
    }

    /** What the reset dialog says above the found items. */
    public static String resetIntro(App app, List<AppData.Item> items) {
        if (items.stream().anyMatch(i -> i.kind() == AppData.Kind.PACKAGE)) {
            return "Reset " + app.name() + ": Windows clears everything it has stored (settings, sign-ins"
                    + " and data), as Settings › Apps › Reset does.\nThere's no backup: this can't be undone.";
        }
        return "Reset " + app.name() + ": move these into a backup, so it starts as if new.\n"
                + "Nothing is deleted, and Restore puts them back.";
    }

    /** One found item, as the reset dialog lists it: what it is, where, and how big. */
    public static String itemLabel(AppData.Item item) {
        return switch (item.kind()) {
            case FOLDER, FILE -> item.area() + ": " + item.location() + "  (" + memory(AppData.size(item.path())
                    / 1024) + ")";
            case DCONF, PACKAGE -> item.area() + ": " + item.location();
        };
    }

    /** Why there's nothing to reset. */
    public static String nothingToReset(App app) {
        if (app.entry().kind() == DesktopEntry.Kind.PROGRAM) {
            return "Windows can only reset Store apps. " + app.name() + " is a desktop program: its own settings"
                    + " (often under Options or Preferences) may offer a reset.";
        }
        return "Nothing of " + app.name() + "'s was found to reset.";
    }

    /**
     * What to ask before quitting, or {@code Optional.empty()} if there's
     * nothing worth warning about.
     */
    public static Optional<String> quitWarning(App app, long selfPid) {
        if (app.contains(selfPid)) {
            return Optional.of("App Manager itself is running inside " + app.name()
                    + ", so it will close too.");
        }
        if (!app.started().isEmpty()) {
            return Optional.of(app.name() + " started " + app.started().size()
                    + (app.started().size() == 1 ? " other program" : " other programs")
                    + " (" + programNames(app.started()) + "), which will probably close with it.");
        }
        return Optional.empty();
    }

    /** The question before a forced quit. */
    public static String forceQuitQuestion(App app) {
        return "Force quit " + app.name() + "? It ends at once, without saving anything: unsaved work is lost.";
    }

    /** The question before a reset, listing what will be moved. */
    public static String resetQuestion(App app, List<AppData.Item> items) {
        StringBuilder text = new StringBuilder("Reset " + app.name() + "? These will be moved into a backup,"
                + " so it starts as if new:\n");
        for (AppData.Item item : items) {
            text.append("\n• ").append(item.area()).append(": ").append(item.location());
        }
        text.append("\n\nNothing is deleted: Restore puts them back.");
        return text.toString();
    }

    /** The question before a service is stopped or restarted, warning about the desktop's own. */
    public static Optional<String> serviceWarning(AppManager.ServiceAction action, Service service) {
        if (action == AppManager.ServiceAction.RESTART && service.isShellHelper()) {
            return Optional.of("Restart " + service.description() + " (" + service.unit() + ")? It's part of"
                    + " Windows itself: the taskbar or a panel may vanish for a moment while it restarts.");
        }
        if (action == AppManager.ServiceAction.RESTART && service.restartNeedsWarning()) {
            return Optional.of("Restart " + service.unit() + "? It's part of your desktop: windows may flicker"
                    + " or close while it restarts, and on some systems it ends the session.");
        }
        if (action == AppManager.ServiceAction.STOP) {
            return Optional.of("Stop " + service.unit() + "? What it does (" + service.description()
                    + ") stops until it's started again or you log in next.");
        }
        return Optional.empty();
    }

    /** A service's state, in words. */
    public static String serviceState(Service service) {
        if (service.isFailed()) {
            return "Failed";
        }
        if (!service.load().equals("loaded")) {
            return "Not found";
        }
        return switch (service.sub()) {
            case "running" -> "Running";
            case "exited" -> "Done (ran once)";
            case "dead" -> "Not running";
            case "start", "start-pre", "start-post" -> "Starting";
            case "stop", "stop-sigterm", "stop-sigkill" -> "Stopping";
            case "auto-restart" -> "Restarting after a failure";
            default -> service.active() + " (" + service.sub() + ")";
        };
    }

    /**
     * The details one command is audited with, in the fields "Under the
     * hood" shows ({@code command}, {@code outcome}, {@code exitCode},
     * {@code durationMs}), plus what it was for and what it was done to.
     * Every command an action runs is audited on its own, under the
     * action's name.
     */
    public static Map<String, Object> stepDetails(String subject, AppManager.Step step) {
        CommandRunner.Outcome outcome = step.outcome();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", step.display());
        details.put("subject", subject);
        details.put("purpose", step.purpose());
        details.put("outcome", outcome.cancelled() ? "cancelled" : outcome.exitCode() != 0 ? "failed" : "ok");
        details.put("exitCode", outcome.exitCode());
        details.put("durationMs", outcome.durationMs());
        return details;
    }

    /**
     * The details an action's result is audited with, once its commands
     * are: what it was done to, whether it worked, and any backup made.
     */
    public static Map<String, Object> resultDetails(AppManager.Result result) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("subject", result.subject());
        details.put("outcome", result.succeeded() ? "done" : "not done");
        details.put("summary", result.summary());
        details.put("commands", result.steps().size());
        result.backup().ifPresent(b -> details.put("backup", b.folder().toString()));
        return details;
    }

    /** The audit action an action's overall result is recorded as: its own, with {@code .result}. */
    public static String resultAction(AppManager.Result result) {
        return result.action() + ".result";
    }

    private static String programNames(List<Proc> procs) {
        return procs.stream().map(Proc::programName).distinct().limit(4)
                .reduce((a, b) -> a + ", " + b).orElse("")
                + (procs.stream().map(Proc::programName).distinct().count() > 4 ? ", …" : "");
    }

    /**
     * The app a process belongs to: one of its own processes, one it started,
     * or one further down its tree.
     */
    public static Optional<App> owner(List<App> apps, long pid) {
        return apps.stream()
                .filter(a -> a.own().stream().anyMatch(p -> p.pid() == pid)
                        || a.started().stream().anyMatch(p -> p.pid() == pid)
                        || a.below().contains(pid))
                .findFirst();
    }

    /** The status line after finding a process's app for another plugin. */
    public static String ownerFound(App app, long pid, String program) {
        return "Process " + pid + label(program) + " belongs to " + app.name() + ".";
    }

    /** The status line when no listed app owns the process. */
    public static String noOwner(long pid, String program) {
        return "Process " + pid + label(program) + " isn't part of an app App Manager lists."
                + " It may be a system service, or belong to another user.";
    }

    /** The process id in a request, if it has a usable one. */
    public static Optional<Long> requestedPid(Map<String, String> request) {
        try {
            long pid = Long.parseLong(request.getOrDefault(AppsInfo.PID_REQUEST, "").strip());
            return pid > 0 ? Optional.of(pid) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static String label(String program) {
        return program == null || program.isBlank() ? "" : " (" + program.strip() + ")";
    }
}
