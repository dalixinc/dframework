package com.dframework.learning;

/**
 * Where a lesson comes in the Learning System.
 *
 * @param subject what it's about
 * @param place   its place in that subject's series, from 1
 */
public record Lesson(Subject subject, int place) {

    /** The Outlook bar group that every lesson is in. */
    public static final String GROUP = "Learning System";

    /** The subjects, in the order they're learnt. */
    public enum Subject {
        MATHEMATICS("Mathematics"), PHYSICS("Physics"), COMPUTER_SCIENCE("Computer science");

        private final String label;

        Subject(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static final int MOST = 1000;

    public Lesson {
        if (subject == null || place < 1 || place >= MOST) {
            throw new IllegalArgumentException("A lesson has a subject, and a place from 1 to " + (MOST - 1));
        }
    }

    /** Such as "Mathematics, lesson 1". */
    public String label() {
        return subject.label() + ", lesson " + place;
    }

    /** Puts lessons in order on the Outlook bar: by subject, then by place. */
    public int order() {
        return subject.ordinal() * MOST + place;
    }
}
