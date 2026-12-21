package com.dframework.sig;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.dframework.core.exec.CommandRunner;

/**
 * Runs gpg with a time limit and a Stop, around {@link CommandRunner} (which
 * has neither a time limit nor a way to start again once cancelled, so each
 * run gets a fresh one). Used by one thread at a time; {@link #cancel} may be
 * called from any thread.
 */
public final class GpgRunner {

    /** How long gpg may take before it's stopped. */
    public static final Duration TIME_LIMIT = Duration.ofSeconds(60);

    /** gpg's output beyond this many lines isn't kept. */
    public static final int MAX_LINES = 5_000;

    /**
     * How a run ended.
     *
     * @param timedOut whether it was stopped for taking longer than the time limit
     */
    public record Run(List<String> command, CommandRunner.Outcome outcome, boolean timedOut) {
        public boolean cancelled() {
            return outcome.cancelled() && !timedOut;
        }
    }

    private final Duration limit;
    private final Map<String, String> environment;
    private volatile CommandRunner current;
    private volatile boolean cancelled;

    /** @param environment extra environment for gpg; tests set {@code GNUPGHOME} to a throwaway keyring */
    public GpgRunner(Map<String, String> environment) {
        this(environment, TIME_LIMIT);
    }

    GpgRunner(Map<String, String> environment, Duration limit) {
        this.environment = Map.copyOf(environment);
        this.limit = limit;
    }

    /** Runs {@code command}, passing on each line, and stops it after the time limit. */
    public Run run(List<String> command, Consumer<String> onLine) throws IOException, InterruptedException {
        CommandRunner runner = new CommandRunner(MAX_LINES);
        current = runner;
        if (cancelled) {
            runner.cancel();
        }
        boolean[] timedOut = {false};
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dframework-sig-time-limit");
            t.setDaemon(true);
            return t;
        });
        ScheduledFuture<?> alarm = timer.schedule(() -> {
            timedOut[0] = true;
            runner.cancel();
        }, limit.toMillis(), TimeUnit.MILLISECONDS);
        try {
            CommandRunner.Outcome outcome = runner.run(command, environment, onLine);
            alarm.cancel(false);
            return new Run(command, outcome, timedOut[0]);
        } finally {
            timer.shutdownNow();
            current = null;
        }
    }

    /** Stops the run in progress, and any later one this check starts. */
    public void cancel() {
        cancelled = true;
        CommandRunner r = current;
        if (r != null) {
            r.cancel();
        }
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** The time limit, for messages. */
    public Duration limit() {
        return limit;
    }
}
