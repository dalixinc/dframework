package com.dframework.tracker.page;

import java.util.Map;

/**
 * A row in a table.
 *
 * @param id     what choosing it puts in {@link Values}, under the table's key
 * @param values its cells, by column key
 * @param colour its text colour as {@code #RRGGBB}, or {@code ""} for the usual one
 * @param bold   whether it stands out, as an unseen call does
 */
public record Row(int id, Map<String, Object> values, String colour, boolean bold) {

    public Row {
        values = Map.copyOf(values.entrySet().stream().filter(e -> e.getValue() != null)
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    public static Row of(int id, Map<String, Object> values) {
        return new Row(id, values, "", false);
    }

    public Object get(String key) {
        return values.get(key);
    }
}
