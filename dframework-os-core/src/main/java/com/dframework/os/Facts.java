package com.dframework.os;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;

/** Collects the facts for one kind of system; a subclass for each knows where they are. */
abstract class Facts {

    final Probe probe;
    final OperatingSystem os;
    private final List<Fact> facts = new ArrayList<>();
    private final List<SystemInfo.Ran> ran = new ArrayList<>();

    Facts(Probe probe, OperatingSystem os) {
        this.probe = probe;
        this.os = os;
    }

    /** Finds this system's facts, in the order to show them. */
    abstract void gather() throws InterruptedException;

    List<Fact> facts() {
        return facts;
    }

    List<SystemInfo.Ran> ran() {
        return ran;
    }

    void fact(String name, String iconId, String value, String check) {
        facts.add(new Fact(name, iconId, value.strip(), check, true));
    }

    void missing(String name, String iconId, String reason, String check) {
        facts.add(new Fact(name, iconId, reason, check, false));
    }

    /** The fact if there's a value for it, or else the reason there isn't. */
    void factOr(String name, String iconId, String value, String reason, String check) {
        if (value.isBlank()) {
            missing(name, iconId, reason, check);
        } else {
            fact(name, iconId, value, check);
        }
    }

    /** Runs a command and remembers that it ran. Empty if it failed, isn't installed or was stopped. */
    Optional<List<String>> run(List<String> command, String display) throws InterruptedException {
        CommandRunner.Outcome outcome;
        try {
            outcome = probe.run(command);
        } catch (IOException e) {
            outcome = new CommandRunner.Outcome(127, 0, false, false,
                    List.of(e.getMessage() == null ? e.toString() : e.getMessage()));
        }
        SystemInfo.Ran result = new SystemInfo.Ran(display, outcome);
        ran.add(result);
        return result.succeeded() ? Optional.of(outcome.lines()) : Optional.empty();
    }

    Optional<List<String>> run(String... command) throws InterruptedException {
        return run(List.of(command), CommandLines.display(List.of(command)));
    }

    /** "4 cores, 8 threads". */
    static String cores(long cores, long threads) {
        return cores + (cores == 1 ? " core, " : " cores, ") + threads + (threads == 1 ? " thread" : " threads");
    }

    /** "45.0 GB used of 58.5 GB (79%), 13.0 GB free", counting as {@code df} does. */
    static String usage(long used, long total, long available) {
        long percent = used + available == 0 ? 0 : Math.round(100.0 * used / (used + available));
        return SystemInfo.size(used) + " used of " + SystemInfo.size(total) + " (" + percent + "%), "
                + SystemInfo.size(available) + " free";
    }

    static long number(String text) {
        try {
            return Long.parseLong(text.strip());
        } catch (NumberFormatException notANumber) {
            return 0;
        }
    }

    void java() {
        fact("Java", "run", probe.property("java.version") + ", " + probe.property("java.vendor") + ", in "
                + probe.property("java.home"), "java -version");
    }

    void screens(String screens) {
        factOr("Screen", "display", screens, "the screens couldn't be read", os.isLinux() ? "xrandr --current"
                : os.isMac() ? "system_profiler SPDisplaysDataType" : "Get-CimInstance Win32_VideoController");
    }
}
