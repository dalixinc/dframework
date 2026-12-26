package com.dframework.tracker.page;

/** What a field holds, and so how it's drawn and what it gives back. */
public enum Kind {
    /** One line of text: a {@code String}. */
    TEXT,
    /** Several lines: a {@code String}. */
    LONG_TEXT,
    /** A password: a {@code char[]}, never shown, and cleared after use. */
    PASSWORD,
    /** One of a list: the chosen {@link com.dframework.tracker.data.Choice}'s id, an {@code Integer}, 0 for none. */
    CHOICE,
    /** A date: a {@code LocalDate}, or {@code null}. */
    DATE,
    /** A time of day: a {@code LocalTime}, or {@code null}. */
    TIME,
    /** A date and time: a {@code LocalDateTime}, or {@code null}. */
    DATE_TIME,
    /** Yes or no: a {@code Boolean}. */
    CHECK,
    /** A whole number: an {@code Integer}, or {@code null}. */
    NUMBER,
    /** Shown, never typed in: anything, shown as {@link Formats#show} shows it. */
    SHOWN
}
