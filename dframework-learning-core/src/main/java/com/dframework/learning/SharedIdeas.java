package com.dframework.learning;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The ideas that more than one part of the Learning System uses, for "Same idea elsewhere". Each is listed once, in {@code ideas.txt},
 * with every part that shares it.
 */
public final class SharedIdeas {

    /** What to ask a lesson for, to open it at a part: {@code Map.of(PART, "2")}. */
    public static final String PART = "part";

    /**
     * A part of a lesson.
     *
     * @param lesson     the lesson's id
     * @param lessonName what it's called
     * @param part       which part, from 1
     * @param partName   what that's called
     */
    public record Place(String lesson, String lessonName, int part, String partName) {

        /** Such as "Sets and Numbers: part 2, Venn diagrams". */
        public String label() {
            return lessonName + ": part " + part + ", " + partName;
        }

        public boolean is(String which, int number) {
            return lesson.equals(which) && part == number;
        }
    }

    /** An idea, and everywhere it is. */
    public record Idea(String name, List<Place> places) {
    }

    private static final SharedIdeas ALL = new SharedIdeas(LessonFile.read(SharedIdeas.class.getResourceAsStream("ideas.txt")));

    private final List<Idea> ideas = new ArrayList<>();

    SharedIdeas(String text) {
        Map<String, String> lessons = new HashMap<>();
        for (String line : text.lines().toList()) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            int colon = line.indexOf(": ");
            String[] what = line.substring(0, Math.max(0, colon)).split(" ");
            String value = line.substring(colon + 2).strip();
            switch (what[0]) {
                case "lesson" -> lessons.put(what[1], value);
                case "idea" -> {
                    if (ideas.stream().anyMatch(each -> each.name().equals(value))) {
                        throw new IllegalArgumentException("Twice: " + line);
                    }
                    ideas.add(new Idea(value, new ArrayList<>()));
                }
                case "in" -> {
                    if (!lessons.containsKey(what[1])) {
                        throw new IllegalArgumentException("No such lesson: " + line);
                    }
                    ideas.get(ideas.size() - 1).places().add(new Place(what[1], lessons.get(what[1]), Integer.parseInt(what[2]), value));
                }
                default -> throw new IllegalArgumentException(line);
            }
        }
    }

    public static SharedIdeas all() {
        return ALL;
    }

    public List<Idea> ideas() {
        return List.copyOf(ideas);
    }

    /**
     * The ideas in this lesson that another shares, leaving out every lesson that isn't there to go to. It's empty if there's nowhere else.
     *
     * @param there whether a lesson, by its id, is in this App Deck
     */
    public List<Idea> from(String lesson, Predicate<String> there) {
        return ideas.stream()
                .map(each -> new Idea(each.name(), each.places().stream().filter(place -> place.lesson().equals(lesson) || there.test(place.lesson())).toList()))
                .filter(each -> each.places().stream().anyMatch(place -> place.lesson().equals(lesson))
                        && each.places().stream().anyMatch(place -> !place.lesson().equals(lesson)))
                .toList();
    }
}
