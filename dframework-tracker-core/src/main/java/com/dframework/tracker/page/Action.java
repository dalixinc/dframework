package com.dframework.tracker.page;

/**
 * A button on a page.
 *
 * @param key     what a table's {@link Table#opens} names it by
 * @param label   its words
 * @param style   how it looks
 * @param confirm a question to ask first, such as "Delete this line?", or {@code ""} to ask nothing
 * @param run     what it does
 */
public record Action(String key, String label, Style style, String confirm, Run run) {

    /** How a button looks. */
    public enum Style {
        /** The main thing to do here, which Enter does too. */
        PRIMARY,
        NORMAL,
        /** Deletes something. */
        DANGER
    }

    /** What a button does. */
    @FunctionalInterface
    public interface Run {
        Outcome run(Values values) throws Exception;
    }

    public static Action primary(String key, String label, Run run) {
        return new Action(key, label, Style.PRIMARY, "", run);
    }

    public static Action normal(String key, String label, Run run) {
        return new Action(key, label, Style.NORMAL, "", run);
    }

    public static Action danger(String key, String label, String confirm, Run run) {
        return new Action(key, label, Style.DANGER, confirm, run);
    }
}
