package com.dframework.tracker.page;

import com.dframework.tracker.data.Choice;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * A field on a page.
 *
 * @param key      where its value is kept in {@link Values}
 * @param label    its label, in plain words
 * @param kind     what it holds
 * @param mandatory whether it must be filled in
 * @param choices  for a {@link Kind#CHOICE}, what to choose from
 * @param hint     a few words shown in or beside it, or {@code ""}
 */
public record Field(String key, String label, Kind kind, boolean mandatory, Choices choices, String hint) {

    /** What a choice field offers, which may depend on other fields. */
    @FunctionalInterface
    public interface Choices {
        List<Choice> choices(Values values) throws SQLException;
    }

    public Field {
        Objects.requireNonNull(key);
        Objects.requireNonNull(kind);
        if (kind == Kind.CHOICE) {
            Objects.requireNonNull(choices, "A choice field needs its choices");
        }
    }

    public static Field text(String key, String label) {
        return new Field(key, label, Kind.TEXT, false, null, "");
    }

    public static Field longText(String key, String label) {
        return new Field(key, label, Kind.LONG_TEXT, false, null, "");
    }

    public static Field password(String key, String label) {
        return new Field(key, label, Kind.PASSWORD, false, null, "");
    }

    public static Field choice(String key, String label, Choices choices) {
        return new Field(key, label, Kind.CHOICE, false, choices, "");
    }

    public static Field date(String key, String label) {
        return new Field(key, label, Kind.DATE, false, null, "such as 26 Dec 2026");
    }

    public static Field time(String key, String label) {
        return new Field(key, label, Kind.TIME, false, null, "such as 09:30");
    }

    public static Field dateTime(String key, String label) {
        return new Field(key, label, Kind.DATE_TIME, false, null, "such as 26 Dec 2026 09:30");
    }

    public static Field check(String key, String label) {
        return new Field(key, label, Kind.CHECK, false, null, "");
    }

    public static Field number(String key, String label) {
        return new Field(key, label, Kind.NUMBER, false, null, "");
    }

    public static Field shown(String key, String label) {
        return new Field(key, label, Kind.SHOWN, false, null, "");
    }

    /** An empty place in a section's grid, so the next field starts a new row. The views draw nothing there. */
    public static Field space(String key) {
        return new Field(key, "", Kind.SHOWN, false, null, "");
    }

    /** Whether this is an empty place, from {@link #space}. */
    public boolean isSpace() {
        return kind == Kind.SHOWN && label.isEmpty();
    }

    public Field required() {
        return new Field(key, label, kind, true, choices, hint);
    }

    public Field hint(String newHint) {
        return new Field(key, label, kind, mandatory, choices, newHint);
    }
}
