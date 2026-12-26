package com.dframework.tracker.page;

import java.util.List;

/**
 * A group of fields under a heading, laid out in one or two columns.
 *
 * @param title   its heading, or {@code ""} for none
 * @param columns 1 or 2
 */
public record Section(String title, int columns, List<Field> fields) {

    public Section {
        fields = List.copyOf(fields);
        if (columns < 1 || columns > 2) {
            throw new IllegalArgumentException("A section has one or two columns");
        }
    }

    public static Section of(String title, Field... fields) {
        return new Section(title, 1, List.of(fields));
    }

    public static Section twoColumns(String title, Field... fields) {
        return new Section(title, 2, List.of(fields));
    }
}
