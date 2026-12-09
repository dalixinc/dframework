package com.dframework.time;

import java.io.File;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What Time in Java says and records, shared by its Swing and JavaFX views
 * so they read and audit alike: the lesson's headings, how a result is
 * shown, the audit details of each run, and the javac command that matches
 * what runs in memory.
 */
public final class TimeReport {

    /** The caption above the command in "Under the hood". */
    public static final String COMMAND_CAPTION = "Each example is compiled in memory by the JDK's own compiler"
            + " (javax.tools), then its run(out) method is called. The equivalent command:";

    /** Why Run is unavailable without a compiler. */
    public static final String NO_COMPILER = "No Java compiler: run on a JDK, not a JRE, to run the examples";

    /** Shown when Explain is asked for before anything has run. */
    public static final String RUN_FIRST = "Run an example first, then ask for an explanation.";

    private TimeReport() {
    }

    /** "1996  ·  java.util.Date  ·  JDK 1.0: one class for every kind of time". */
    public static String eraLine(Lesson.Era era) {
        return era.year() + "  ·  " + era.label() + "  ·  " + era.summary();
    }

    /** "3.  Months start at zero", counting lessons from 1. */
    public static String title(int index, Lesson lesson) {
        return (index + 1) + ".  " + lesson.title();
    }

    /** "3 of 34". */
    public static String position(int index, int count) {
        return (index + 1) + " of " + count;
    }

    /** Whether lesson {@code index} is the first of its era, so a list shows the era above it. */
    public static boolean startsEra(List<Lesson> lessons, int index) {
        return index == 0 || lessons.get(index - 1).era() != lessons.get(index).era();
    }

    /** The first lesson of {@code era}, or -1. */
    public static int firstOf(List<Lesson> lessons, Lesson.Era era) {
        for (int i = 0; i < lessons.size(); i++) {
            if (lessons.get(i).era() == era) {
                return i;
            }
        }
        return -1;
    }

    /** "compile error, " before an error line, by how the run ended. */
    public static String errorLabel(SnippetRunner.Status status) {
        return switch (status) {
            case THREW -> "threw ";
            case COMPILE_ERROR -> "compile error, ";
            default -> "";
        };
    }

    /** "compiled in 412 ms, ran in 3 ms", or "" when there was no compiler. */
    public static String timing(SnippetRunner.Result result) {
        NumberFormat n = NumberFormat.getIntegerInstance();
        return result.status() == SnippetRunner.Status.NO_COMPILER ? ""
                : "compiled in " + n.format(result.compileMs()) + " ms"
                        + (result.status() == SnippetRunner.Status.COMPILE_ERROR ? ""
                                : ", ran in " + n.format(result.runMs()) + " ms");
    }

    /** The command a terminal user would type to do what the runner does in memory. */
    public static String javacCommand(String classPath) {
        StringBuilder names = new StringBuilder();
        for (String entry : classPath.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                Path p = Path.of(entry);
                names.append(names.isEmpty() ? "" : File.pathSeparator)
                        .append(p.getFileName() != null ? p.getFileName() : p);
            }
        }
        return "javac " + String.join(" ", SnippetRunner.OPTIONS) + " -classpath " + names + " Snippet.java";
    }

    /** The whole source file compiled for {@code code}, headed by how it's compiled and run. */
    public static String wholeFile(String code, String javacCommand) {
        return "// " + javacCommand + "\n// then Snippet.run(out), where out prints to the panel\n\n"
                + SnippetRunner.compilationUnit("Snippet", code);
    }

    /** What one run did, for the audit log. */
    public static Map<String, Object> auditDetails(int lessonIndex, Lesson lesson, Lesson.Snippet snippet,
            boolean edited, SnippetRunner.Result r) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", (lessonIndex + 1) + ". " + lesson.title() + " › " + snippet.heading());
        details.put("lesson", lesson.title());
        details.put("example", snippet.heading());
        details.put("edited", edited);
        details.put("outcome", switch (r.status()) {
            case OK -> "ok";
            case THREW -> "threw";
            case COMPILE_ERROR -> "compile error";
            case TIMED_OUT -> "timed out";
            case NO_COMPILER -> "no compiler";
        });
        details.put("durationMs", r.compileMs() + r.runMs());
        details.put("compileMs", r.compileMs());
        details.put("runMs", r.runMs());
        details.put("outputLines", r.output().size());
        if (!r.errors().isEmpty()) {
            details.put("error", r.errors().get(0));
        }
        return details;
    }
}
