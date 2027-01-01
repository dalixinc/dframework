package com.dframework.learning;

import com.dframework.learning.Exercise.Level;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A lesson's words and exercises, from one file that Swing, JavaFX and the web all read.
 *
 * <p>Each line is {@code name: words}. A line that starts with # is a remark. {@code exercise: 1 start} begins an exercise of part 1,
 * which goes on with its {@code ask}, {@code answer}, {@code yes}, {@code hint} and {@code why}, and may have a {@code setup}, and
 * lines such as {@code wrong 7: why it isn't 7}. It ends where the next one begins, or at a line of {@code ---}.
 */
public final class LessonFile {

    private final Map<String, String> words = new HashMap<>();
    private final List<Exercise> exercises = new ArrayList<>();

    private LessonFile() {
    }

    /** A lesson's own file, which it opens as {@link #read} says, along with the words that every lesson's screen uses. */
    public static LessonFile of(InputStream file) {
        return parse(read(LessonFile.class.getResourceAsStream("common.txt")) + "\n" + read(file));
    }

    public static LessonFile parse(String text) {
        LessonFile file = new LessonFile();
        Map<String, String> exercise = null;
        for (String line : text.lines().toList()) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            if (line.equals("---")) {
                file.add(exercise);
                exercise = null;
                continue;
            }
            int colon = line.indexOf(": ");
            if (colon < 0) {
                throw new IllegalArgumentException("No name: " + line);
            }
            String name = line.substring(0, colon);
            String value = line.substring(colon + 2).strip();
            if (name.equals("exercise")) {
                file.add(exercise);
                exercise = new LinkedHashMap<>();
            }
            if ((exercise != null ? exercise : file.words).put(name, value) != null) {
                throw new IllegalArgumentException("Twice: " + line);
            }
        }
        file.add(exercise);
        return file;
    }

    /**
     * All of a lesson's file, which the lesson must open itself, with its own class's {@code getResourceAsStream}. A module's files are
     * hidden from code in other modules, and this is another module.
     */
    public static String read(InputStream file) {
        try (InputStream in = file) {
            if (in == null) {
                throw new IllegalStateException("A lesson's file is missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void add(Map<String, String> lines) {
        if (lines == null) {
            return;
        }
        String[] which = lines.get("exercise").split(" ");
        Map<String, String> wrong = new LinkedHashMap<>();
        lines.forEach((name, value) -> {
            if (name.startsWith("wrong ")) {
                wrong.put(name.substring(6), value);
            }
        });
        for (String needed : List.of("ask", "answer", "yes", "hint", "why")) {
            if (!lines.containsKey(needed)) {
                throw new IllegalArgumentException("An exercise has no " + needed + ": " + lines);
            }
        }
        exercises.add(new Exercise(Integer.parseInt(which[0]), Level.valueOf(which[1].toUpperCase(Locale.ROOT)), lines.getOrDefault("setup", ""), lines.get("ask"),
                lines.get("answer"), lines.get("yes"), lines.get("hint"), lines.get("why"), Collections.unmodifiableMap(wrong)));
    }

    /** Whether there are any words with this name. */
    public boolean has(String name) {
        return words.containsKey(name);
    }

    /** The words with this name, with {0}, {1} and so on filled in. */
    public String say(String name, Object... with) {
        String text = words.get(name);
        if (text == null) {
            throw new IllegalArgumentException("No words called " + name);
        }
        for (int i = 0; i < with.length; i++) {
            text = text.replace("{" + i + "}", String.valueOf(with[i]));
        }
        return text;
    }

    public List<Exercise> exercises(int part) {
        return exercises.stream().filter(each -> each.part() == part).toList();
    }
}
