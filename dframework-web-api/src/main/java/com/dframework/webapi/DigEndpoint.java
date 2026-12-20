package com.dframework.webapi;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.dig.DigCommand;
import com.dframework.dig.DigInfo;
import com.dframework.dig.DigInput;
import com.dframework.dig.DigOptions;
import com.dframework.dig.DigOutput;
import com.dframework.dig.DigReport;

/**
 * Local dig for DFramework Web: runs this computer's {@code dig} for the browser, with DNS Dig's own engine.
 *
 * <p>Everything the browser sends is checked here again, whatever the page checked first, by the desktop's
 * rules: {@link DigInput} for the name and server, {@link DigOptions#TYPES} for the type, and the fixed list of
 * {@link DigOptions.Flag}s. Anything else is refused, never passed on, so there are no free flags. The
 * argument list comes from {@link DigCommand} and runs through {@link CommandRunner}, with no shell. The
 * answer carries {@link DigOutput}'s records and {@link DigReport}'s status line, so the page needs no parser
 * of its own for dig's text.
 *
 * <p>Each lookup is written to the audit log as the desktop DNS Dig writes it, with {@code "via": "DFramework
 * Web"} added. Refused requests aren't recorded.
 *
 * <p>{@link WebApi} decides who may ask at all; this class decides what may be asked.
 */
public final class DigEndpoint {

    /** How many lookups may run at once. More are refused until one finishes. */
    public static final int AT_ONCE = 2;

    /** Output lines kept from one lookup. dig prints far fewer; a trace prints a few hundred. */
    public static final int MAX_LINES = 5_000;

    /** The longest any lookup may run, in seconds, whatever its timeout, before it is stopped. */
    public static final int LONGEST = 60;

    /** The longest timeout the form offers, as on the desktop. */
    public static final int MAX_TIMEOUT = 30;

    /** What the browser may send. Anything else is refused. */
    private static final Set<String> PARAMETERS = Set.of("name", "type", "server", "flags", "timeout", "run");

    /** A lookup's id, chosen by the page so that Stop can name it: letters, digits and hyphens. */
    private static final String RUN_ID = "[A-Za-z0-9-]{1,64}";

    /** An answer: the HTTP status and the JSON object to send. */
    public record Answer(int status, Map<String, Object> body) {
    }

    /** A request turned into options, or the reason it was refused. Exactly one of the two is set. */
    public record Parsed(DigOptions options, String run, String refusal) {

        static Parsed refused(String why) {
            return new Parsed(null, null, why);
        }
    }

    private final AuditLog audit;
    private final Supplier<Optional<Path>> findDig;
    private final Semaphore slots = new Semaphore(AT_ONCE);
    private final Map<String, CommandRunner> running = new ConcurrentHashMap<>();

    /** Local dig with this computer's {@code dig}, recorded in {@code audit}. */
    public DigEndpoint(AuditLog audit) {
        this(audit, () -> CommandRunner.locate(DigCommand.EXECUTABLE));
    }

    /** For tests: {@code findDig} says where dig is, or that it isn't installed. */
    DigEndpoint(AuditLog audit, Supplier<Optional<Path>> findDig) {
        this.audit = audit;
        this.findDig = findDig;
    }

    /** The word the browser uses for a flag: {@code answer-only} for {@link DigOptions.Flag#ANSWER_ONLY}. */
    public static String key(DigOptions.Flag flag) {
        return flag.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Whether dig is installed, and if not, what to do about it. Part of {@code /dframework-api/status}. */
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        boolean found = findDig.get().isPresent();
        body.put("digFound", found);
        if (!found) {
            body.put("missingDig", DigReport.MISSING_DIG);
        }
        return body;
    }

    /**
     * Reads a query string, such as {@code name=example.com&type=MX&flags=short,dnssec&timeout=5}, by DNS Dig's
     * rules. A parameter that isn't known, or comes twice, is refused.
     */
    public static Parsed parse(String rawQuery) {
        Map<String, String> query = new LinkedHashMap<>();
        if (rawQuery != null && !rawQuery.isEmpty()) {
            for (String pair : rawQuery.split("&")) {
                int equals = pair.indexOf('=');
                String key;
                String value;
                try {
                    key = URLDecoder.decode(equals < 0 ? pair : pair.substring(0, equals), StandardCharsets.UTF_8);
                    value = equals < 0 ? "" : URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8);
                } catch (IllegalArgumentException badEscape) {
                    return Parsed.refused("The request couldn't be read.");
                }
                if (!PARAMETERS.contains(key)) {
                    return Parsed.refused("Unknown parameter: " + key);
                }
                if (query.put(key, value) != null) {
                    return Parsed.refused("Given twice: " + key);
                }
            }
        }

        Set<DigOptions.Flag> flags = EnumSet.noneOf(DigOptions.Flag.class);
        String flagList = query.getOrDefault("flags", "");
        if (!flagList.isEmpty()) {
            for (String word : flagList.split(",", -1)) {
                Optional<DigOptions.Flag> flag = List.of(DigOptions.Flag.values()).stream()
                        .filter(f -> key(f).equals(word)).findFirst();
                if (flag.isEmpty()) {
                    return Parsed.refused("Unknown flag: " + word);
                }
                flags.add(flag.get());
            }
        }
        boolean reverse = flags.contains(DigOptions.Flag.REVERSE);

        String name = query.getOrDefault("name", "");
        Optional<String> wrongName = DigInput.nameValidator(() -> reverse).validate(name);
        if (wrongName.isPresent()) {
            return Parsed.refused(wrongName.get());
        }
        String server = query.getOrDefault("server", "");
        Optional<String> wrongServer = DigInput.serverValidator().validate(server);
        if (wrongServer.isPresent()) {
            return Parsed.refused(wrongServer.get());
        }
        String type = query.getOrDefault("type", "A");
        if (!DigOptions.TYPES.contains(type)) {
            return Parsed.refused("Unknown record type: " + type);
        }
        int timeout;
        try {
            timeout = Integer.parseInt(query.getOrDefault("timeout", String.valueOf(DigOptions.DEFAULT_TIMEOUT)));
        } catch (NumberFormatException notANumber) {
            return Parsed.refused("The timeout must be a whole number of seconds");
        }
        if (timeout < 1 || timeout > MAX_TIMEOUT) {
            return Parsed.refused("The timeout must be 1 to " + MAX_TIMEOUT + " seconds");
        }
        String run = query.get("run");
        if (run != null && !run.matches(RUN_ID)) {
            return Parsed.refused("A run id is letters, digits and hyphens");
        }
        return new Parsed(new DigOptions(name, type, server, flags, timeout), run, null);
    }

    /**
     * Runs one lookup and waits for it, then answers with the command as displayed, the exit code, the output
     * lines, whether it was cancelled or stopped for taking too long, and how long it took. Blocks: the server
     * calls it on a thread of its own.
     */
    public Answer lookup(String rawQuery) {
        Parsed parsed = parse(rawQuery);
        if (parsed.refusal() != null) {
            return refused(400, parsed.refusal());
        }
        if (findDig.get().isEmpty()) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", false);
            body.put("digFound", false);
            body.put("error", DigReport.MISSING_DIG);
            return new Answer(200, body);
        }
        if (!slots.tryAcquire()) {
            return refused(429, AT_ONCE + " lookups are running already. Try again when one has finished.");
        }
        CommandRunner runner = new CommandRunner(MAX_LINES);
        try {
            if (parsed.run() != null && running.putIfAbsent(parsed.run(), runner) != null) {
                return refused(409, "A lookup with that run id is running already.");
            }
            return run(parsed.options(), runner);
        } finally {
            if (parsed.run() != null) {
                running.remove(parsed.run(), runner);
            }
            slots.release();
        }
    }

    private Answer run(DigOptions options, CommandRunner runner) {
        List<String> arguments = DigCommand.arguments(options);
        String display = DigCommand.display(arguments);
        // dig waits up to its timeout for each of its three tries; a trace asks many servers in turn.
        int limit = options.has(DigOptions.Flag.TRACE) ? LONGEST : Math.min(LONGEST, options.timeoutSeconds() * 3 + 5);
        AtomicBoolean tooLong = new AtomicBoolean();
        AtomicBoolean finished = new AtomicBoolean();
        CompletableFuture.delayedExecutor(limit, TimeUnit.SECONDS).execute(() -> {
            if (!finished.get()) {
                tooLong.set(true);
                runner.cancel();
            }
        });
        try {
            CommandRunner.Outcome outcome = runner.run(arguments, line -> { });
            finished.set(true);
            DigOutput.Result result = DigOutput.parse(outcome.lines(), options);
            Map<String, Object> details = new LinkedHashMap<>(DigReport.auditDetails(options, display, outcome, result));
            details.put("via", "DFramework Web");
            audit.record(DigInfo.ID, DigInfo.RUN_ACTION, details);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", true);
            body.put("command", display);
            body.put("exitCode", outcome.exitCode());
            body.put("cancelled", outcome.cancelled() && !tooLong.get());
            body.put("tooLong", tooLong.get());
            body.put("truncated", outcome.truncated());
            body.put("durationMs", outcome.durationMs());
            body.put("lines", outcome.lines());
            // DNS Dig's own reading of the output, so the page shows what the desktop shows, in its words.
            DigReport.Status line = tooLong.get()
                    ? new DigReport.Status(DigReport.Tone.WARNING, "Stopped after " + limit + " s: dig took too long.")
                    : DigReport.finished(outcome, result.summary());
            body.put("statusTone", line.tone().name().toLowerCase(Locale.ROOT));
            body.put("statusText", line.text());
            List<Map<String, Object>> records = new ArrayList<>();
            for (DigOutput.DnsRecord record : result.records()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("section", record.section());
                row.put("name", record.name());
                row.put("ttl", record.ttl());
                row.put("dnsClass", record.dnsClass());
                row.put("type", record.type());
                row.put("data", record.data());
                records.add(row);
            }
            body.put("records", records);
            return new Answer(200, body);
        } catch (IOException e) {
            finished.set(true);
            Map<String, Object> details = new LinkedHashMap<>(DigReport.auditDetails(options, display, e));
            details.put("via", "DFramework Web");
            audit.record(DigInfo.ID, DigInfo.RUN_ACTION, details);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", false);
            body.put("command", display);
            body.put("error", DigReport.couldNotRun(e));
            return new Answer(200, body);
        } catch (InterruptedException e) {
            finished.set(true);
            runner.cancel();
            Thread.currentThread().interrupt();
            return refused(503, "DFramework Web is stopping.");
        }
    }

    /**
     * Stops the lookup the page named, such as {@code run=3f2a-9}: the dig process itself, not only the
     * browser's wait. Answers whether one was running.
     */
    public Answer stop(String rawQuery) {
        String run = rawQuery != null && rawQuery.startsWith("run=") ? rawQuery.substring(4) : "";
        if (!run.matches(RUN_ID)) {
            return refused(400, "Stop needs the run id of a lookup.");
        }
        CommandRunner runner = running.get(run);
        if (runner != null) {
            runner.cancel();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("stopped", runner != null);
        return new Answer(200, body);
    }

    /** Stops every lookup still running, when DFramework Web stops being served. */
    public void stopAll() {
        running.values().forEach(CommandRunner::cancel);
    }

    private static Answer refused(int status, String why) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("refused", true);
        body.put("error", why);
        return new Answer(status, body);
    }
}
