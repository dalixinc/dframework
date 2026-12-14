package com.dframework.os;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.dframework.os.Commander.Ending;

/**
 * An operation that was run before: enough to show it and run it again, but
 * not what it printed, which can be private.
 *
 * @param operation the operation's id
 * @param title     its title at the time, in case it's gone since
 * @param command   precisely what was run
 * @param system    the system it ran on, such as "Zorin OS 18.1"
 * @param family    that system's family; only the same family can run it again
 */
public record PastRun(Instant time, String operation, String title, Choices choices, String command, String system,
        OperatingSystem.Family family, Ending ending, int exitCode, long durationMs) {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** The run that gave {@code result}. */
    public static PastRun of(Instant time, OperatingSystem os, Choices choices, Commander.Result result) {
        return new PastRun(time, result.operation().id(), result.operation().title(), choices, result.prepared().exactly(),
                os.name(), os.family(), result.ending(), result.outcome().exitCode(), result.outcome().durationMs());
    }

    /** When, by this computer's clock. */
    public String when() {
        return TIME.format(time.atZone(ZoneId.systemDefault()));
    }

    /** How it went, in a word or two. */
    public String how() {
        return switch (ending) {
            case OK -> "OK";
            case NOTHING_TO_SHOW -> "Nothing to show";
            case FAILED -> "Failed (" + exitCode + ")";
            case TIMED_OUT -> "Took too long";
            case STOPPED -> "Stopped";
        };
    }

    /** How long it took: "85 ms" or "2.2 s". */
    public String took() {
        return durationMs < 1000 ? durationMs + " ms" : String.format(Locale.ROOT, "%.1f s", durationMs / 1000.0);
    }

    /** Why it can't be run again here, in plain words, or {@code ""} if it can. Checked afresh, never remembered. */
    public String whyNot(OperationMenu menu, OperatingSystem os) {
        if (family != os.family()) {
            return "This was run on " + system + ", so it can't be run again here.";
        }
        Optional<OperationMenu.Entry> entry = menu.find(operation);
        if (entry.isEmpty()) {
            return "There's no operation called " + operation + " here any more.";
        }
        return entry.get().readiness().ready() ? entry.get().operation().problem(choices).orElse("") : entry.get().readiness().reason();
    }

    /** For the history file. */
    Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("time", time.toString());
        map.put("operation", operation);
        map.put("title", title);
        map.put("switches", choices.switches());
        map.put("values", choices.values());
        map.put("command", command);
        map.put("system", system);
        map.put("family", family.name());
        map.put("ending", ending.name());
        map.put("exitCode", exitCode);
        map.put("durationMs", durationMs);
        return map;
    }

    /** A line of the history file, or empty if it isn't one. */
    static Optional<PastRun> of(Object json) {
        try {
            Map<?, ?> map = (Map<?, ?>) json;
            Map<String, Boolean> switches = new LinkedHashMap<>();
            ((Map<?, ?>) map.get("switches")).forEach((id, on) -> switches.put((String) id, (Boolean) on));
            Map<String, String> values = new LinkedHashMap<>();
            ((Map<?, ?>) map.get("values")).forEach((id, value) -> values.put((String) id, (String) value));
            return Optional.of(new PastRun(Instant.parse((String) map.get("time")), text(map, "operation"), text(map, "title"),
                    new Choices(switches, values), text(map, "command"), text(map, "system"),
                    OperatingSystem.Family.valueOf(text(map, "family")), Ending.valueOf(text(map, "ending")),
                    ((Long) map.get("exitCode")).intValue(), (Long) map.get("durationMs")));
        } catch (RuntimeException notARun) {   // someone edited it, or a newer version wrote it
            return Optional.empty();
        }
    }

    private static String text(Map<?, ?> map, String name) {
        return Objects.requireNonNull((String) map.get(name));
    }
}
