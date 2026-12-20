package com.dframework.dig;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.prefs.Preferences;

import com.dframework.core.exec.CommandRunner;

/**
 * Everything DNS Dig says about a lookup apart from drawing it: the status
 * line and its tone, the audit record, and the form's remembered settings.
 * Both the Swing and the JavaFX view use it, so they report the same things
 * in the same words.
 */
public final class DigReport {

    /** How a status line should look. Each toolkit picks its own colours. */
    public enum Tone {
        /** Neither good nor bad, such as "Running…". */
        NEUTRAL,
        GOOD,
        WARNING,
        BAD
    }

    /** A line for the status bar, with its tone. */
    public record Status(Tone tone, String text) {
    }

    /** The public DNS servers offered in the form's server menu: label, then address ("" = system resolver). */
    public static final List<Map.Entry<String, String>> SERVERS = List.of(
            Map.entry("System resolver", ""),
            Map.entry("Cloudflare  1.1.1.1", "1.1.1.1"),
            Map.entry("Google  8.8.8.8", "8.8.8.8"),
            Map.entry("Quad9  9.9.9.9", "9.9.9.9"),
            Map.entry("OpenDNS  208.67.222.222", "208.67.222.222"));

    /** Shown when dig isn't installed, as plain text. */
    public static final String MISSING_DIG = missingDig(UnaryOperator.identity(), UnaryOperator.identity());

    /**
     * Shown when dig isn't installed, with its headline passed through
     * {@code strong} and each install command through {@code code}, so a
     * toolkit can style them: for example, wrapping them in {@code <b>} and
     * {@code <code>} for a Swing HTML label.
     */
    public static String missingDig(UnaryOperator<String> strong, UnaryOperator<String> code) {
        return strong.apply("dig was not found on this computer's PATH.") + " Install it, then reopen this tool: "
                + code.apply("sudo apt install bind9-dnsutils") + " (Debian, Ubuntu), "
                + code.apply("sudo dnf install bind-utils") + " (Fedora), "
                + code.apply("brew install bind") + " (macOS), or "
                // ISC's BIND 9 for Windows: puts dig.exe on the PATH, without installing a DNS server service.
                + code.apply("winget install ISC.Bind") + " (Windows). You can still build commands below.";
    }

    private DigReport() {
    }

    /** The command as the form stands, for the preview. "NAME" stands in until a name is typed. */
    public static String preview(DigOptions options) {
        if (options.name().isEmpty()) {
            options = new DigOptions("NAME", options.type(), options.server(), options.flags(), options.timeoutSeconds());
        }
        return DigCommand.display(DigCommand.arguments(options));
    }

    /** The status line while dig runs. */
    public static Status running(String display) {
        return new Status(Tone.NEUTRAL, "Running…  " + display);
    }

    /** The status line once dig has finished, cancelled or failed with an exit code. */
    public static Status finished(CommandRunner.Outcome outcome, DigOutput.Summary s) {
        if (outcome.cancelled()) {
            return new Status(Tone.WARNING, "Cancelled after " + outcome.durationMs() + " ms.");
        }
        if (outcome.exitCode() != 0) {
            return new Status(Tone.BAD, "dig failed (exit code " + outcome.exitCode() + "): " + failureReason(s));
        }
        return new Status(toneFor(s.status()), summaryText(s, outcome));
    }

    /** Why dig failed, in a few words: its last warning, or a pointer to the raw output. */
    public static String failureReason(DigOutput.Summary s) {
        return s.problems().isEmpty() ? "see Raw output" : s.problems().get(s.problems().size() - 1);
    }

    /** The status line, and the toast text, when dig couldn't be run at all. */
    public static String couldNotRun(Throwable error) {
        return "Could not run dig: " + errorText(error);
    }

    /** An error as the user should see it: an I/O error's own message, otherwise the whole exception. */
    public static String errorText(Throwable error) {
        return error instanceof IOException ? error.getMessage() : String.valueOf(error);
    }

    /** NOERROR is good, NXDOMAIN (no such name) a warning, anything else bad. */
    public static Tone toneFor(String dnsStatus) {
        if (dnsStatus == null || dnsStatus.equals("NOERROR")) {
            return Tone.GOOD;
        }
        return dnsStatus.equals("NXDOMAIN") ? Tone.WARNING : Tone.BAD;
    }

    /** "NOERROR · 2 answers · 14 ms · asked 1.1.1.1 over UDP · 87 bytes". */
    public static String summaryText(DigOutput.Summary s, CommandRunner.Outcome outcome) {
        List<String> parts = new ArrayList<>();
        if (s.status() != null) {
            parts.add(s.status());
        }
        if (s.hops() > 0) {
            parts.add("traced through " + s.hops() + " server" + (s.hops() == 1 ? "" : "s"));
        }
        parts.add(s.answers() + (s.answers() == 1 ? " answer" : " answers"));
        parts.add((s.queryTimeMs() != null ? s.queryTimeMs() : outcome.durationMs()) + " ms");
        if (s.server() != null) {
            parts.add("asked " + s.server() + (s.protocol() != null ? " over " + s.protocol() : ""));
        }
        if (s.messageSize() != null) {
            parts.add(s.messageSize() + " bytes");
        }
        if (!s.problems().isEmpty()) {
            parts.add(s.problems().size() + (s.problems().size() == 1 ? " warning" : " warnings") + " (see Raw output)");
        }
        return String.join("  ·  ", parts);
    }

    /** The audit details for a lookup that ran (successfully, cancelled or failing). */
    public static Map<String, Object> auditDetails(DigOptions options, String display, CommandRunner.Outcome outcome,
            DigOutput.Result result) {
        String outcomeText = outcome.cancelled() ? "cancelled" : outcome.exitCode() != 0 ? "failed" : "ok";
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display);
        details.put("name", options.name());
        details.put("type", options.has(DigOptions.Flag.REVERSE) ? "PTR" : options.type());
        details.put("server", options.server().isEmpty() ? "system resolver" : options.server());
        details.put("outcome", outcomeText);
        details.put("exitCode", outcome.exitCode());
        details.put("durationMs", outcome.durationMs());
        details.put("status", result.summary().status());
        details.put("records", result.records().size());
        details.put("outputLines", outcome.lines().size());
        return details;
    }

    /** The audit details for a lookup that couldn't be run at all. */
    public static Map<String, Object> auditDetails(DigOptions options, String display, Throwable error) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display);
        details.put("name", options.name());
        details.put("outcome", "error");
        details.put("error", errorText(error));
        return details;
    }

    /** The options last run, as saved by {@link #save}; the defaults if nothing was saved. */
    public static DigOptions restore(Preferences p) {
        Set<DigOptions.Flag> flags = EnumSet.noneOf(DigOptions.Flag.class);
        for (DigOptions.Flag flag : DigOptions.Flag.values()) {
            if (p.getBoolean("flag." + flag.name(), false)) {
                flags.add(flag);
            }
        }
        int timeout = Math.max(1, p.getInt("timeout", DigOptions.DEFAULT_TIMEOUT));
        return new DigOptions(p.get("name", ""), p.get("type", "A"), p.get("server", ""), flags, timeout);
    }

    /** Remembers {@code options} for next time. */
    public static void save(Preferences p, DigOptions options) {
        p.put("name", options.name());
        p.put("type", options.type());
        p.put("server", options.server());
        p.putInt("timeout", options.timeoutSeconds());
        for (DigOptions.Flag flag : DigOptions.Flag.values()) {
            p.putBoolean("flag." + flag.name(), options.has(flag));
        }
    }
}
