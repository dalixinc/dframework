package com.dframework.tracker.page;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * What a page's fields hold, by key, as {@link Kind} describes: the page reads and writes them, and the Swing or
 * JavaFX view shows them. A table's chosen row's id is kept under the table's key.
 */
public final class Values {

    private final Map<String, Object> values = new HashMap<>();

    /** Empty. */
    public Values() {
    }

    public Object get(String key) {
        return values.get(key);
    }

    public Values put(String key, Object value) {
        Object old = values.put(key, value);
        if (old instanceof char[] password && old != value) {
            Arrays.fill(password, '\0');
        }
        return this;
    }

    public String text(String key) {
        Object value = values.get(key);
        return value == null ? "" : value instanceof String s ? s.strip() : Formats.show(value);
    }

    /** A choice's id, a number, or a table's chosen row's id; 0 if none. */
    public int id(String key) {
        return values.get(key) instanceof Integer id ? id : 0;
    }

    /** A number, or {@code null}. */
    public Integer number(String key) {
        return values.get(key) instanceof Integer id ? id : null;
    }

    public boolean yes(String key) {
        return Boolean.TRUE.equals(values.get(key));
    }

    public LocalDate date(String key) {
        return values.get(key) instanceof LocalDate date ? date : null;
    }

    public LocalTime time(String key) {
        return values.get(key) instanceof LocalTime time ? time : null;
    }

    public LocalDateTime dateTime(String key) {
        return values.get(key) instanceof LocalDateTime time ? time : null;
    }

    /** A password as typed; the caller clears it when done. */
    public char[] password(String key) {
        return values.get(key) instanceof char[] password ? password.clone() : new char[0];
    }

    /** Empties a field: blank text, no choice, no date, unticked, no password. */
    public Values clear(String... keys) {
        for (String key : keys) {
            put(key, null);
        }
        return this;
    }
}
