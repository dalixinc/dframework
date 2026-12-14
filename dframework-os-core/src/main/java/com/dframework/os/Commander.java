package com.dframework.os;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.dframework.core.exec.CommandRunner;
import com.dframework.os.Operation.Output;
import com.dframework.os.Operation.Risk;

/**
 * Runs operations, and says beforehand whether one can run here. How far they
 * may go is up to a {@link Safety}. It checks every time rather than trusting
 * the screen to, and never asks for administrator rights.
 *
 * <p>Some have to be confirmed by a person first: every run of one that changes
 * the system, and the first run of one of the user's own. {@link #confirmation}
 * says so, and {@link #run} refuses without it.
 *
 * <p>{@link #run} blocks: call it off the user-interface thread, one at a time.
 */
public final class Commander {

    /**
     * Whether an operation can run here.
     *
     * @param reason  why not, in plain words, or {@code ""} if it can
     * @param suggest a command to type that would help, or {@code ""}
     */
    public record Readiness(boolean ready, String reason, String suggest) {

        static final Readiness YES = new Readiness(true, "", "");

        static Readiness no(String reason) {
            return new Readiness(false, reason, "");
        }
    }

    /**
     * A question for a person: may this exact command run? Pass it to {@link #run} if the answer is yes. It's good
     * for one run of that command, so nothing can be confirmed once and then repeated, or changed in between.
     */
    public static final class Confirmation {

        private final Operation operation;
        private final Operation.Prepared prepared;
        private final AtomicBoolean used = new AtomicBoolean();

        private Confirmation(Operation operation, Operation.Prepared prepared) {
            this.operation = operation;
            this.prepared = prepared;
        }

        public Operation operation() {
            return operation;
        }

        public Operation.Prepared prepared() {
            return prepared;
        }

        private boolean accept(Operation running, Operation.Prepared command) {
            return operation.equals(running) && prepared.equals(command) && used.compareAndSet(false, true);
        }
    }

    /** How a run went. */
    public enum Ending { OK, NOTHING_TO_SHOW, FAILED, TIMED_OUT, STOPPED }

    /**
     * What came back.
     *
     * @param message what happened, in plain words, with what to try if it failed
     * @param table   the output as a table, if the operation has one and the output fitted it
     * @param outcome the raw result, with every line printed
     */
    public record Result(Operation operation, Operation.Prepared prepared, Ending ending, String message,
            Optional<ResultTable> table, CommandRunner.Outcome outcome) {

        /** What the command printed, as it came. */
        public String text() {
            return String.join("\n", outcome.lines());
        }
    }

    private static final String SYSTEMD = "systemd";

    private final Probe probe;
    private final OperatingSystem os;
    private final Safety safety;
    private volatile boolean stopped;

    /** For this computer, only looking. */
    public Commander() {
        this(Probe.real());
    }

    /** For tests: for whatever computer {@code probe} describes. */
    public Commander(Probe probe) {
        this(probe, Safety.ONLY_LOOK);
    }

    /** For whatever computer {@code probe} describes, going as far as {@code safety} allows. */
    public Commander(Probe probe, Safety safety) {
        this.probe = probe;
        this.safety = safety;
        this.os = OperatingSystem.detect(probe);
    }

    /** The system it runs on. */
    public OperatingSystem os() {
        return os;
    }

    /** Whether {@code operation} can run here, and if not, why. Looks for programs, so it's quick but not instant. */
    public Readiness readiness(Operation operation) {
        if (!operation.os().contains(os.family())) {
            return Readiness.no("This is for " + operation.os().stream().sorted().map(Object::toString)
                    .collect(Collectors.joining(" and ")) + ", and this computer runs " + os.name() + ".");
        }
        if (!operation.distributions().isEmpty() && operation.distributions().stream().noneMatch(os::isLike)) {
            return Readiness.no("This is for " + String.join(" and ", operation.distributions()) + " systems, and this is "
                    + os.name() + ".");
        }
        Optional<String> refusal = refusal(operation);
        if (refusal.isPresent()) {
            return Readiness.no(refusal.get());
        }
        if (operation.needs().contains(SYSTEMD) && probe.realPath("/run/systemd/system").isEmpty()) {
            return Readiness.no("This computer doesn't use systemd to run its services.");
        }
        for (String program : programs(operation)) {
            if (!probe.has(program)) {
                String packageName = operation.install().getOrDefault(os.packaging().program(), "");
                String install = packageName.isEmpty() ? "" : os.packaging().install(packageName);
                return new Readiness(false, "Needs " + program + ", which this computer doesn't have."
                        + (install.isEmpty() ? "" : " To get it: " + install), install);
            }
        }
        return Readiness.YES;
    }

    /** Whether it may run as far as safety goes, though it may still need something this computer doesn't have. */
    public boolean allows(Operation operation) {
        return refusal(operation).isEmpty();
    }

    /** The one place that decides what's too risky: why {@code operation} won't be run, or empty if it may be. */
    private Optional<String> refusal(Operation operation) {
        if (safety.isNever(operation)) {
            return Optional.of("This is on your Never run list, in the Settings tab.");
        }
        return switch (operation.risk()) {
            case READ_ONLY -> mislabelled(operation, () -> Destructive.in(operation));
            case CHANGES_SYSTEM -> safety.level() == Safety.Level.ASK ? Optional.empty()
                    : Optional.of("This changes the system, and OS Commander is set to only look."
                            + (safety.isLevelFixed() ? "" : " The Settings tab can change that."));
            case NEEDS_ELEVATION -> Optional.of("This needs administrator rights, which OS Commander never asks for. "
                    + "Copy the command and run it yourself" + (os.isWindows() ? " as an administrator." : " with sudo."));
        };
    }

    /**
     * What to ask a person before {@code operation} may run with these choices, or empty if there's no need to.
     *
     * @throws IllegalArgumentException if a typed value isn't allowed
     */
    public Optional<Confirmation> confirmation(Operation operation, Choices choices) {
        return mustAsk(operation) ? Optional.of(new Confirmation(operation, operation.prepare(choices))) : Optional.empty();
    }

    private boolean mustAsk(Operation operation) {
        return operation.risk() != Risk.READ_ONLY || (operation.yours() && !safety.isApproved(operation));
    }

    /** Why one of the user's own that calls itself read-only won't be run, if {@code found} finds that it isn't. */
    private static Optional<String> mislabelled(Operation operation, Supplier<Optional<String>> found) {
        if (!operation.yours() || operation.risk() != Risk.READ_ONLY) {
            return Optional.empty();
        }
        return found.get().map(what -> operation.origin().file() + " says this is read-only, but it uses " + what
                + " and could change or delete things, so OS Commander won't run it. If it's meant to, say \"risk\": \""
                + Risk.CHANGES_SYSTEM.word() + "\" instead.");
    }

    private static List<String> programs(Operation operation) {
        return Stream.concat(Stream.of(operation.program()), operation.needs().stream())
                .filter(program -> !program.equals(SYSTEMD)).distinct().toList();
    }

    /**
     * Runs {@code operation} and waits for it, stopping it at either limit. A command that fails is a
     * {@link Result} like any other, not an exception.
     *
     * @throws IllegalStateException    if it can't run here ({@link #readiness} says why beforehand), or someone has
     *                                  to confirm it first
     * @throws IllegalArgumentException if a typed value isn't allowed
     */
    public Result run(Operation operation, Choices choices, Probe.Limits limits) throws InterruptedException {
        return run(operation, choices, null, limits);
    }

    /**
     * The same, once a person has said yes.
     *
     * @param confirmed what they said yes to, or {@code null} if there was nothing to ask
     */
    public Result run(Operation operation, Choices choices, Confirmation confirmed, Probe.Limits limits)
            throws InterruptedException {
        stopped = false;
        Readiness readiness = readiness(operation);
        if (!readiness.ready()) {
            throw new IllegalStateException(readiness.reason());
        }
        Operation.Prepared prepared = operation.prepare(choices);
        if (!operation.script()) {   // again, now that what was typed is in it
            Optional<String> changes = mislabelled(operation, () -> Destructive.inCommand(prepared.command()));
            if (changes.isPresent()) {
                throw new IllegalStateException(changes.get());
            }
        }
        if (mustAsk(operation)) {
            if (confirmed == null || !confirmed.accept(operation, prepared)) {
                throw new IllegalStateException("This has to be confirmed before it's run.");
            }
            if (operation.risk() == Risk.READ_ONLY) {
                safety.approve(operation);   // anything that changes the system is asked about every time instead
            }
        }
        int lines = operation.maxLines() > 0 ? Math.min(operation.maxLines(), limits.lines()) : limits.lines();
        CommandRunner.Outcome outcome;
        try {
            outcome = probe.run(prepared.command(), new Probe.Limits(lines, limits.seconds()));
        } catch (IOException e) {
            outcome = new CommandRunner.Outcome(-1, 0, false, false, List.of(String.valueOf(e.getMessage())));
            return new Result(operation, prepared, Ending.FAILED, operation.program() + " couldn't be started."
                    + advice(operation), Optional.empty(), outcome);
        }
        return result(operation, prepared, outcome, limits.seconds());
    }

    private Result result(Operation operation, Operation.Prepared prepared, CommandRunner.Outcome outcome, int seconds) {
        boolean blank = outcome.lines().stream().allMatch(String::isBlank);
        boolean finished = outcome.exitCode() == 0 || outcome.truncated() || outcome.cancelled()
                || operation.okExitCodes().contains(outcome.exitCode());
        // A failed command's error isn't a table, though it might be mistaken for one.
        Optional<ResultTable> table = finished && operation.output() instanceof Output.Table format
                ? Optional.of(ResultTable.read(format, outcome.lines())).filter(read -> !read.rows().isEmpty())
                : Optional.empty();
        Ending ending;
        String message;
        if (stopped) {
            ending = Ending.STOPPED;
            message = "Stopped." + (blank ? "" : " This is what it had printed by then.");
        } else if (outcome.cancelled()) {
            ending = Ending.TIMED_OUT;
            message = "It was still going after " + seconds + " seconds, so it was stopped."
                    + (blank ? "" : " This is what it had printed by then.");
        } else if (table.isEmpty() && nothing(operation.nothing(), outcome, blank)) {
            return new Result(operation, prepared, Ending.NOTHING_TO_SHOW, operation.nothing().text(), Optional.empty(), outcome);
        } else if (!finished) {
            return new Result(operation, prepared, Ending.FAILED, failure(operation, outcome), Optional.empty(), outcome);
        } else if (blank) {
            return new Result(operation, prepared, Ending.NOTHING_TO_SHOW, operation.nothing() == null
                    ? "It ran, and had nothing to show." : operation.nothing().text(), Optional.empty(), outcome);
        } else {
            ending = Ending.OK;
            message = "";
        }
        if (operation.output() instanceof Output.Table) {
            if (message.isEmpty()) {
                message = table.map(Commander::count).orElse("This didn't come back as the table expected, so here it is as text.");
            }
        } else if (message.isEmpty()) {
            message = outcome.lines().size() + (outcome.lines().size() == 1 ? " line." : " lines.");
        }
        if (outcome.truncated()) {
            message += " Only the first " + String.format(Locale.ROOT, "%,d", outcome.lines().size()) + " lines are shown.";
        }
        return new Result(operation, prepared, ending, message, table, outcome);
    }

    private static String count(ResultTable table) {
        int rows = table.rows().size();
        int over = table.leftOver().size();
        return rows + (rows == 1 ? " row." : " rows.")
                + (over == 0 ? "" : " " + over + (over == 1 ? " line doesn't" : " lines don't") + " fit the table: see the text.");
    }

    private static boolean nothing(Operation.Nothing nothing, CommandRunner.Outcome outcome, boolean blank) {
        if (nothing == null) {
            return false;
        }
        if (nothing.says().isEmpty()) {
            return blank && nothing.exitCodes().contains(outcome.exitCode());
        }
        // PowerShell wraps its errors wherever the line happens to end, so spaces can't be relied on.
        String all = String.join("", outcome.lines()).replaceAll("\\s", "");
        return (nothing.exitCodes().isEmpty() || nothing.exitCodes().contains(outcome.exitCode()))
                && nothing.says().stream().anyMatch(words -> all.contains(words.replaceAll("\\s", "")));
    }

    private String failure(Operation operation, CommandRunner.Outcome outcome) {
        String all = String.join(" ", outcome.lines()).toLowerCase(Locale.ROOT);
        boolean refused = List.of("permission denied", "operation not permitted", "access is denied", "access denied",
                "requires elevation", "unauthorizedaccess", "must be root", "superuser").stream().anyMatch(all::contains);
        return (refused ? "The system refused: this account isn't allowed to. OS Commander never asks for more rights; "
                + "you can copy the command and run it yourself" + (os.isWindows() ? " as an administrator." : " with sudo.")
                : "It didn't work (exit code " + outcome.exitCode() + "). What it said is below.") + advice(operation);
    }

    private static String advice(Operation operation) {
        return operation.tryThis().isEmpty() ? "" : " " + operation.tryThis();
    }

    /** Stops the operation that's running, if one is. */
    public void stop() {
        stopped = true;
        probe.cancel();
    }
}
