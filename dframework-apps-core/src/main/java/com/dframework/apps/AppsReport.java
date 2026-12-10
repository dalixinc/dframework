package com.dframework.apps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * What App Manager says, in one place, so the Swing and JavaFX views word
 * everything alike and audit the same details.
 */
public final class AppsReport {

    /** The caption over "Under the hood". */
    public static final String COMMAND_CAPTION = "These are the commands App Manager runs. Copy one to run it yourself:";

    public static final String NOT_SUPPORTED = "App Manager works on Linux for now: it needs ps, kill and /proc."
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
        };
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

    /** The details an action is audited with: what it was done to, how it went, and every command. */
    public static Map<String, String> auditDetails(AppManager.Result result) {
        Map<String, String> details = new LinkedHashMap<>();
        details.put("subject", result.subject());
        details.put("result", result.succeeded() ? "done" : "not done");
        details.put("summary", result.summary());
        for (int i = 0; i < result.steps().size(); i++) {
            AppManager.Step step = result.steps().get(i);
            details.put("command." + (i + 1), step.display() + "  [exit " + step.outcome().exitCode() + "]");
        }
        result.backup().ifPresent(b -> details.put("backup", b.folder().toString()));
        return details;
    }

    /** The details a refresh is audited with: the listing commands and what they found. */
    public static Map<String, String> listDetails(AppManager.Snapshot snapshot) {
        Map<String, String> details = new LinkedHashMap<>();
        long running = snapshot.apps().stream().filter(App::isRunning).count();
        details.put("apps running", Long.toString(running));
        details.put("services", Integer.toString(snapshot.services().size()));
        for (int i = 0; i < snapshot.steps().size(); i++) {
            AppManager.Step step = snapshot.steps().get(i);
            details.put("command." + (i + 1), step.display() + "  [exit " + step.outcome().exitCode() + "]");
        }
        return details;
    }

    private static String programNames(List<Proc> procs) {
        return procs.stream().map(Proc::programName).distinct().limit(4)
                .reduce((a, b) -> a + ", " + b).orElse("")
                + (procs.stream().map(Proc::programName).distinct().count() > 4 ? ", …" : "");
    }
}
