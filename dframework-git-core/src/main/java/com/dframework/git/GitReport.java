package com.dframework.git;

import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.graph.GraphCommit;

/**
 * What the Git Browser says and records, shared by its Swing and JavaFX
 * views so they read and audit alike: status lines, the object header, the
 * audit details of each command, and the graph described for an AI
 * explanation. Colours are left to each toolkit; a {@link Status} carries
 * only its {@link Tone}.
 */
public final class GitReport {

    /** How a status line should look. Each toolkit picks its own colours. */
    public enum Tone {
        /** Neither good nor bad, such as "Running…". */
        NEUTRAL,
        GOOD,
        BAD
    }

    /** A line for a status bar, with its tone. */
    public record Status(Tone tone, String text) {
    }

    /** Files larger than this aren't shown in the Objects tab. */
    public static final long LARGEST_BLOB_SHOWN = 2_000_000;

    /** Shown in the Objects tab before anything is inspected. */
    public static final String OBJECTS_INTRO = "Inspect an object to see how git stores it. Commits point to a tree"
            + " and their parents; trees list files (blobs) and folders (trees). Try HEAD, then follow the links.";

    /** Shown when the default folder isn't in a repository. */
    public static final String CHOOSE_REPOSITORY = "Choose a folder inside a git repository, then press Open.";

    /** Typing hints for the fields. */
    public static final String REPOSITORY_PROMPT = "a folder inside a git repository";
    public static final String OBJECT_PROMPT = "HEAD, HEAD~3, HEAD:README.md, main^{tree} or an object id";

    /** Captions for "Under the hood", by tab. */
    public static final String RUN_CAPTION = "This is the command that runs when you press Run:";
    public static final String GRAPH_CAPTION = "This is the command that draws the graph:";
    public static final String INSPECT_CAPTION = "This is the command that shows an object's content"
            + " (Inspect also runs rev-parse and cat-file -t and -s first):";

    /** Shown when git isn't installed, as plain text. */
    public static final String MISSING_GIT = missingGit(UnaryOperator.identity(), UnaryOperator.identity());

    private GitReport() {
    }

    /**
     * Shown when git isn't installed, with its headline passed through
     * {@code strong} and the install command through {@code code}, so a
     * toolkit can style them.
     */
    public static String missingGit(UnaryOperator<String> strong, UnaryOperator<String> code) {
        return strong.apply("git was not found on this computer's PATH.") + " Install it ("
                + code.apply("sudo apt install git") + " on Debian and Ubuntu), then reopen this tool.";
    }

    /** A command as shown to the user and recorded in the audit log. */
    public static String display(List<String> command) {
        return CommandLines.display(GitCommands.ENVIRONMENT, command);
    }

    /** The last line of a command's output, or "no output". */
    public static String lastLine(CommandRunner.Outcome outcome) {
        return outcome.lines().isEmpty() ? "no output" : outcome.lines().get(outcome.lines().size() - 1).strip();
    }

    /** "1 line", "1,234 lines". */
    public static String count(long n, String noun) {
        return NumberFormat.getIntegerInstance().format(n) + " " + noun + (n == 1 ? "" : "s");
    }

    /** The header line after opening a repository. */
    public static String opened(Path root, Optional<String> branch) {
        return "Open: " + root + "   ·   branch " + branch.orElse("?");
    }

    /** Why a folder couldn't be opened. */
    public static String notARepository(CommandRunner.Outcome topLevel) {
        return "Not a git repository: " + lastLine(topLevel);
    }

    /**
     * The command a preset would run as the form stands, for the preview:
     * placeholders stand in for a missing repository or value.
     */
    public static String preview(GitPreset preset, Path repository, String value, int limit) {
        try {
            return display(preset.command(repository, value.strip(), limit));
        } catch (IllegalArgumentException incomplete) {
            return display(preset.command(repository, preset.input() == GitPreset.Input.PATH ? "PATH" : "HEAD", limit));
        }
    }

    /** The repository for previews: the open one, else what's typed, else a placeholder. */
    public static Path previewRepository(Path open, String typed) {
        return open != null ? open : Path.of(typed.isBlank() ? "REPOSITORY" : typed.strip());
    }

    /**
     * The status line after running a preset, and any note to add to the
     * output (such as "nothing to commit").
     */
    public static Status presetFinished(GitPreset preset, CommandRunner.Outcome outcome) {
        if (outcome.cancelled()) {
            return new Status(Tone.BAD, "Stopped after " + outcome.durationMs() + " ms.");
        }
        if (outcome.exitCode() != 0) {
            return failed(outcome);
        }
        Optional<String> note = preset.note(outcome.lines());
        return new Status(Tone.GOOD, preset.label() + "  ·  " + note.orElse(count(outcome.lines().size(), "line"))
                + "  ·  " + outcome.durationMs() + " ms"
                + (outcome.truncated() ? "  ·  output stopped at " + count(outcome.lines().size(), "line") : ""));
    }

    /** The note a preset adds below its output, in brackets, if any. */
    public static Optional<String> presetNote(GitPreset preset, CommandRunner.Outcome outcome) {
        if (outcome.cancelled() || outcome.exitCode() != 0) {
            return Optional.empty();
        }
        return preset.note(outcome.lines()).map(text -> (outcome.lines().isEmpty() ? "" : "\n") + "(" + text + ")\n");
    }

    /** The graph's status line once git log has finished. */
    public static Status graphFinished(CommandRunner.Outcome outcome, List<GraphCommit> commits, int limit) {
        if (outcome.cancelled()) {
            return new Status(Tone.BAD, "Stopped after " + outcome.durationMs() + " ms.");
        }
        if (outcome.exitCode() != 0) {
            boolean empty = outcome.lines().stream().anyMatch(l -> l.contains("does not have any commits"));
            return empty ? new Status(Tone.NEUTRAL, "No commits yet.") : failed(outcome);
        }
        long merges = commits.stream().filter(GraphCommit::isMerge).count();
        return new Status(Tone.GOOD, count(commits.size(), "commit") + "  ·  " + count(merges, "merge")
                + "  ·  " + outcome.durationMs() + " ms"
                + (commits.size() >= limit ? "  ·  limit reached: raise Limit to see older commits" : "")
                + "  ·  double-click a commit to inspect it");
    }

    /**
     * The outcomes of a run of {@code steps} commands, one per step. Stop
     * ends a run early, leaving fewer outcomes than steps; the missing ones
     * are filled in as cancelled, so a view can read every step's outcome.
     */
    public static List<CommandRunner.Outcome> everyStep(List<CommandRunner.Outcome> outcomes, int steps) {
        List<CommandRunner.Outcome> all = new ArrayList<>(outcomes);
        while (all.size() < steps) {
            all.add(new CommandRunner.Outcome(-1, 0, true, false, List.of()));
        }
        return List.copyOf(all);
    }

    /** Whether any of {@code outcomes} was stopped. */
    public static boolean anyCancelled(List<CommandRunner.Outcome> outcomes) {
        return outcomes.stream().anyMatch(CommandRunner.Outcome::cancelled);
    }

    /** "git reported an error (exit code 128): …". */
    public static Status failed(CommandRunner.Outcome outcome) {
        return new Status(Tone.BAD, "git reported an error (exit code " + outcome.exitCode() + "): " + lastLine(outcome));
    }

    /** The Objects tab's header: kind, id and size. */
    public static String objectHeader(String kind, String id, long bytes) {
        return kind + "   " + id + "   ·   " + NumberFormat.getIntegerInstance().format(bytes) + " bytes";
    }

    /** Shown instead of a file too large to display. */
    public static String tooLarge(String id, long bytes) {
        return "This file is " + NumberFormat.getIntegerInstance().format(bytes) + " bytes, too large to show here."
                + " Its id is " + id + ".";
    }

    /** Shown instead of a binary file. */
    public static String binary(String id) {
        return "This is a binary file, so it isn't shown as text. Its id is " + id + ".";
    }

    /** A commit or tree id shortened to {@code length} characters. */
    public static String shortId(String id, int length) {
        return id.substring(0, Math.min(length, id.length()));
    }

    /** What one command did, for the audit log. */
    public static Map<String, Object> auditDetails(List<String> command, String preset, CommandRunner.Outcome outcome) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display(command));
        if (preset != null) {
            details.put("preset", preset);
        }
        details.put("outcome", outcome.cancelled() ? "cancelled" : outcome.exitCode() == 0 ? "ok" : "failed");
        details.put("exitCode", outcome.exitCode());
        details.put("durationMs", outcome.durationMs());
        details.put("outputLines", outcome.lines().size());
        if (outcome.truncated()) {
            details.put("truncated", true);
        }
        return details;
    }

    /** The graph as readable lines, for the AI explanation (not git's separator-delimited output). */
    public static List<String> describe(List<GraphCommit> commits) {
        List<String> lines = new ArrayList<>();
        for (GraphCommit c : commits) {
            String refs = c.refs().isEmpty() ? ""
                    : " (" + String.join(", ", c.refs().stream().map(r -> r.kind() == GraphCommit.Kind.TAG ? "tag: " + r.name()
                            : r.kind() == GraphCommit.Kind.HEAD ? "HEAD -> " + r.name() : r.name()).toList()) + ")";
            String parents = c.parents().stream().map(id -> shortId(id, 7)).reduce((a, b) -> a + " " + b).orElse("none");
            lines.add(shortId(c.id(), 7) + refs + " " + c.subject() + "  [parents: " + parents + "; " + c.author() + "]");
        }
        return lines;
    }
}
