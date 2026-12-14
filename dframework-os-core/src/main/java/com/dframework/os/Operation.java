package com.dframework.os;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.PowerShell;

/**
 * Something OS Commander can do: a command, in plain words, with the switches
 * and typed values that go with it. They come from data files, read by
 * {@link OperationLibrary}; none is written in Java.
 *
 * @param id            unique among all operations, such as "linux.processes.memory"
 * @param plain         what it does, for someone who doesn't know the command
 * @param distributions on Linux, the families it's for ("debian", "arch"); empty for all
 * @param script        whether {@code command} is PowerShell statements rather than a program and its arguments
 * @param command       the words of the command, or the statements; {@code {{name}}} marks where a choice goes
 * @param needs         programs it uses besides the first word, or "systemd"
 * @param install       the package holding its program, by package manager ("apt", "pacman"), to suggest if it's missing
 * @param okExitCodes   exit codes, besides 0, that don't mean it failed
 * @param maxLines      lines of output to keep, or 0 for the usual limit
 * @param tryThis       what to suggest if it fails, or {@code ""}
 * @param aiHint        something that helps explain the result, or {@code ""}
 * @param related       the id of a plugin that shows more, or {@code ""}
 * @param origin        where it came from: OS Commander itself, or a file of the user's
 */
public record Operation(String id, String title, String category, String plain, Set<OperatingSystem.Family> os,
        List<String> distributions, boolean script, List<String> command, List<Option> options, List<Input> inputs,
        Risk risk, List<String> needs, Map<String, String> install, Output output, Set<Integer> okExitCodes,
        Nothing nothing, int maxLines, String tryThis, String aiHint, String related, Origin origin) {

    /**
     * Where an operation came from.
     *
     * @param file     the user's file it's in, or {@code ""} for one that comes with OS Commander
     * @param replaces the title of the bundled operation it takes the place of, or {@code ""}
     */
    public record Origin(String file, String replaces) {

        static final Origin BUNDLED = new Origin("", "");
    }

    /** What running it could do to the computer. */
    public enum Risk {
        /** It only looks. */
        READ_ONLY("read-only"),
        /** It changes something. */
        CHANGES_SYSTEM("changes-system"),
        /** It only works with administrator rights, which OS Commander never asks for. */
        NEEDS_ELEVATION("needs-elevation");

        private final String word;

        Risk(String word) {
            this.word = word;
        }

        /** As written in the data files. */
        public String word() {
            return word;
        }
    }

    /**
     * A switch.
     *
     * @param on  the words it adds to the command when it's on
     * @param off the words it adds when it's off
     */
    public record Option(String id, String label, String plain, boolean byDefault, List<String> on, List<String> off) {
    }

    /** A value to type or pick. Its {@link InputRule} decides what's allowed. */
    public record Input(String id, String label, String plain, InputRule rule, String byDefault) {
    }

    /** How to show the output. */
    public sealed interface Output {

        /** As it comes. */
        record Text() implements Output {
        }

        /**
         * As a table.
         *
         * @param columns    one for each field in a line, in order; {@code null} for a field not worth showing
         * @param pattern    for {@link Split#PATTERN}: a line's fields are its groups
         * @param after      the table starts after the last line matching this, or {@code null} for the first line
         * @param skip       heading lines to leave out
         * @param sort       the column to sort by to begin with, or {@code ""} to keep the command's order
         * @param descending whether to sort biggest first
         */
        record Table(List<Column> columns, Split split, Pattern pattern, Pattern after, int skip, String sort,
                boolean descending) implements Output {
        }
    }

    /** How a line of output is divided into fields. */
    public enum Split {
        /** At spaces; the last field takes the rest of the line. */
        WORDS,
        TABS,
        COLONS,
        /** Comma-separated with a heading line, as PowerShell writes. */
        CSV,
        /** {@code NAME="value"}, as lsblk and findmnt write with {@code -P}. */
        PAIRS,
        PATTERN
    }

    /** A column's title, and what its values are, which decides how they're sorted and shown. */
    public record Column(String title, Kind kind) {

        public enum Kind { TEXT, NUMBER, BYTES, KILOBYTES }
    }

    /**
     * How to recognise that there was simply nothing to show. If both
     * {@code exitCodes} and {@code says} are given, both must fit.
     *
     * @param text      what to say then, in plain words
     * @param exitCodes exit codes that mean so; without {@code says}, only if nothing was printed
     * @param says      words in the output that mean so
     */
    public record Nothing(String text, Set<Integer> exitCodes, List<String> says) {
    }

    /**
     * A command ready to run.
     *
     * @param command what is run: a program and its arguments, with no shell
     * @param typed   the same thing as a person would type it, in a terminal or in PowerShell
     */
    public record Prepared(List<String> command, String typed) {

        /** Precisely what is run, for the audit log. */
        public String exactly() {
            return CommandLines.display(command);
        }
    }

    static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([^{}]*)}}");

    /** Run first in every script: stop at the first error, so a failure is seen to be one; and no progress bars. */
    private static final List<String> BEFORE_SCRIPT =
            List.of("$ErrorActionPreference = 'Stop'", "$ProgressPreference = 'SilentlyContinue'");
    private static final String AS_CSV = " | ConvertTo-Csv -NoTypeInformation";

    public Operation {
        os = Set.copyOf(os);
        distributions = List.copyOf(distributions);
        command = List.copyOf(command);
        options = List.copyOf(options);
        inputs = List.copyOf(inputs);
        needs = List.copyOf(needs);
        install = Map.copyOf(install);
        okExitCodes = Set.copyOf(okExitCodes);
    }

    /** Whether it came from the user's own folder. */
    public boolean yours() {
        return !origin.file().isEmpty();
    }

    /** What's wrong with a typed value, in plain words, or empty if it's fine. */
    public Optional<String> problem(Choices choices) {
        return inputs.stream().flatMap(input -> input.rule().problem(choices.value(input)).stream()
                .map(problem -> input.label() + ": " + problem)).findFirst();
    }

    /**
     * The command these choices make.
     *
     * @throws IllegalArgumentException if a typed value isn't allowed, with the reason in plain words
     */
    public Prepared prepare(Choices choices) {
        problem(choices).ifPresent(problem -> {
            throw new IllegalArgumentException(problem);
        });
        return script ? prepareScript(choices) : prepareProgram(choices);
    }

    /**
     * Changes whenever anything does that decides what's run, or what someone was told when they allowed it.
     * Each part is written with its length, so no two operations can come out the same.
     */
    String fingerprint() {
        StringBuilder all = new StringBuilder();
        List<String> about = List.of(id, title, category, plain, risk.word(), String.valueOf(script), origin.replaces());
        for (List<String> parts : List.of(about, command)) {
            write(all, parts);
        }
        for (Option option : options) {
            write(all, List.of(option.id(), option.label(), option.plain(), String.valueOf(option.byDefault())));
            write(all, option.on());
            write(all, option.off());
        }
        for (Input input : inputs) {
            write(all, List.of(input.id(), input.label(), input.plain(), input.rule().toString(), input.byDefault()));
        }
        write(all, List.of(String.valueOf(output instanceof Output.Table table && table.split() == Split.CSV)));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(all.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every Java has it
        }
    }

    private static void write(StringBuilder all, List<String> parts) {
        all.append(parts.size()).append('[');
        parts.forEach(part -> all.append(part.length()).append(':').append(part));
        all.append(']');
    }

    private Prepared prepareProgram(Choices choices) {
        List<String> words = new ArrayList<>();
        for (String word : command) {
            Matcher whole = PLACEHOLDER.matcher(word);
            Optional<Option> option = whole.matches() ? option(whole.group(1)) : Optional.empty();
            if (option.isPresent()) {
                words.addAll(words(option.get(), choices));   // none, one or several words
            } else {
                words.add(fill(word, choices, false));
            }
        }
        return new Prepared(words, CommandLines.display(words));
    }

    private Prepared prepareScript(Choices choices) {
        String all = fill(String.join("\n", statements()), choices, true);
        boolean csv = output instanceof Output.Table table && table.split() == Split.CSV;
        List<String> run = new ArrayList<>(BEFORE_SCRIPT);
        run.addAll(List.of((csv ? all + AS_CSV : all).split("\n")));
        // On one line, since that's what a command box holds, and PowerShell reads it the same.
        return new Prepared(PowerShell.script(run), all.replace("\n", "; "));
    }

    /** The statements, with lines that begin with a | joined to the one before. */
    private List<String> statements() {
        List<String> statements = new ArrayList<>();
        for (String line : command) {
            if (line.startsWith("|") && !statements.isEmpty()) {
                statements.set(statements.size() - 1, statements.getLast() + " " + line);
            } else {
                statements.add(line);
            }
        }
        return statements;
    }

    private String fill(String text, Choices choices, boolean quoted) {
        return PLACEHOLDER.matcher(text).replaceAll(match -> {
            String name = match.group(1);
            String with = option(name).map(option -> String.join(" ", words(option, choices))).orElseGet(() -> {
                Input input = inputs.stream().filter(i -> i.id().equals(name)).findFirst().orElseThrow();
                String value = input.rule().clean(choices.value(input));
                return quoted ? PowerShell.quote(value) : value;
            });
            return Matcher.quoteReplacement(with);
        });
    }

    private static List<String> words(Option option, Choices choices) {
        return choices.isOn(option) ? option.on() : option.off();
    }

    private Optional<Option> option(String name) {
        return options.stream().filter(option -> option.id().equals(name)).findFirst();
    }

    /** The program it starts. */
    public String program() {
        return script ? PowerShell.PROGRAM : command.get(0);
    }

    /** Its title, so it reads well in a menu. */
    @Override
    public String toString() {
        return title;
    }
}
