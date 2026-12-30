package com.dframework.learning;

import java.util.Map;

/**
 * Something to try.
 *
 * @param part   which part of the lesson it's in, from 1
 * @param level  how hard it is
 * @param setup  what to get ready first, or empty
 * @param ask    what to do
 * @param answer what's right, as the lesson writes it, such as {@code number 8}
 * @param yes    what to say when it's right
 * @param hint   what to say the first time it's wrong
 * @param why    the answer, and why
 * @param wrong  why some wrong answers are wrong, by what was typed
 */
public record Exercise(int part, Level level, String setup, String ask, String answer, String yes, String hint, String why, Map<String, String> wrong) {

    /** The three buttons. */
    public enum Level {
        START("Start"), STRETCH("Stretch"), CHALLENGE("Challenge");

        private final String label;

        Level(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** The kind of answer, such as {@code number}. */
    public String kind() {
        return answer.split(" ", 2)[0];
    }

    /** The answer itself, without its kind. */
    public String wanted() {
        return answer.contains(" ") ? answer.split(" ", 2)[1].strip() : "";
    }

    /** Whether it's answered by typing, rather than with the picture. */
    public boolean typed() {
        return kind().equals("number") || kind().equals("word");
    }
}
