package com.dframework.os;

import java.util.Locale;
import java.util.Set;

/**
 * What someone allows OS Commander to do. {@link Commander} asks it every time,
 * so a change counts from the next run. {@link OsSettings} is the one that's
 * saved.
 */
public interface Safety {

    /** How far operations may go. At either level, one that needs administrator rights is never run. */
    enum Level {
        /** Only operations that look. */
        LOOK("look", "Only look"),
        /** Also those that change the system, each confirmed every time. */
        ASK("ask", "Ask before each change");

        private final String word;
        private final String label;

        Level(String word, String label) {
            this.word = word;
            this.label = label;
        }

        /** As saved. */
        String word() {
            return word;
        }

        /** Its label, so it reads well in a list. */
        @Override
        public String toString() {
            return label;
        }
    }

    /** Only looks, and has approved nothing: what a {@link Commander} does unless told otherwise. */
    Safety ONLY_LOOK = new Safety() {

        @Override
        public Level level() {
            return Level.LOOK;
        }

        @Override
        public Set<String> never() {
            return Set.of();
        }

        @Override
        public boolean isApproved(Operation operation) {
            return false;
        }

        @Override
        public void approve(Operation operation) {
            // nowhere to keep it, so it asks every time
        }
    };

    Level level();

    /** Whether the application keeps the level as it is, so that nobody is told they can change it. */
    default boolean isLevelFixed() {
        return false;
    }

    /** The categories and operation ids never to run, whatever the level, in small letters. */
    Set<String> never();

    /** Whether someone has said yes to this one of their own, exactly as it is now. */
    boolean isApproved(Operation operation);

    /** Remembers that they did. */
    void approve(Operation operation);

    /** Whether {@code operation} is one never to run. */
    default boolean isNever(Operation operation) {
        Set<String> never = never();
        return never.contains(operation.id()) || never.contains(operation.category().strip().toLowerCase(Locale.ROOT));
    }
}
