package com.dframework.os;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import com.dframework.core.exec.CommandRunner;

/**
 * Gathers the facts about a computer: its system, processor, memory, disks and
 * the rest. It only reads, and never asks for administrator rights.
 *
 * <p>A fact that can't be found is still listed, with the reason, so nothing
 * goes missing silently.
 *
 * <p>{@link #gather} blocks while commands run: call it off the user-interface
 * thread, one at a time.
 */
public final class SystemInfo {

    /**
     * A command that was run to find something out.
     *
     * @param display the command as it would be typed in a terminal
     */
    public record Ran(String display, CommandRunner.Outcome outcome) {

        public boolean succeeded() {
            return outcome.exitCode() == 0 && !outcome.cancelled();
        }
    }

    /** One look at the computer. */
    public record Report(OperatingSystem os, List<Fact> facts, List<Ran> ran, Instant taken) {

        public Report {
            facts = List.copyOf(facts);
            ran = List.copyOf(ran);
        }
    }

    private final Probe probe;
    private final Clock clock;

    /** For this computer. */
    public SystemInfo() {
        this(Probe.real(), Clock.systemUTC());
    }

    /** For tests: for whatever computer {@code probe} describes. */
    public SystemInfo(Probe probe, Clock clock) {
        this.probe = probe;
        this.clock = clock;
    }

    /**
     * Looks at the computer.
     *
     * @param screens what the user-interface toolkit says about the screens, which
     *                the engine can't see, or {@code ""} if it doesn't know
     */
    public Report gather(String screens) throws InterruptedException {
        OperatingSystem os = OperatingSystem.detect(probe);
        Facts facts = switch (os.family()) {
            case WINDOWS -> new WindowsFacts(probe, os);
            case LINUX -> new LinuxFacts(probe, os);
            case MACOS -> new MacFacts(probe, os);
            case OTHER -> new Facts(probe, os) {
                @Override
                void gather() {
                    fact("Operating system", "system-info", os.name() + " " + os.version(), "");
                }
            };
        };
        facts.gather();
        facts.java();
        facts.screens(screens);
        return new Report(os, facts.facts(), facts.ran(), clock.instant());
    }

    /** Stops the look that's running, if one is. */
    public void cancel() {
        probe.cancel();
    }

    /** Bytes in words, counting 1,024 to the KB as Windows does: "15.6 GB". */
    static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " bytes";
        }
        String[] units = {"KB", "MB", "GB", "TB", "PB"};
        double value = bytes;
        int unit = -1;
        do {
            value /= 1024;
            unit++;
        } while (value >= 1023.95 && unit < units.length - 1);
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit]);
    }

    /** A length of time in words, to the minute: "2 days, 3 hours, 5 minutes". */
    static String duration(long seconds) {
        long minutes = seconds / 60;
        long[] amounts = {minutes / 1440, minutes / 60 % 24, minutes % 60};
        String[] units = {"day", "hour", "minute"};
        StringBuilder words = new StringBuilder();
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] > 0) {
                words.append(words.isEmpty() ? "" : ", ").append(amounts[i]).append(' ').append(units[i])
                        .append(amounts[i] == 1 ? "" : "s");
            }
        }
        return words.isEmpty() ? "Less than a minute" : words.toString();
    }
}
