package com.dframework.tracker.page;

import java.sql.SQLException;
import java.util.List;

/**
 * A table on a page.
 *
 * @param key     where its chosen row's id is kept in {@link Values}
 * @param title   its heading, or {@code ""}
 * @param columns its columns
 * @param rows    its rows, read again each time the page is refreshed
 * @param empty   what it says when it has no rows
 * @param opens   the key of the action that a double-click or Enter on a row runs, or {@code ""}
 */
public record Table(String key, String title, List<Column> columns, Rows rows, String empty, String opens) {

    /** Where a table's rows come from. */
    @FunctionalInterface
    public interface Rows {
        List<Row> rows(Values values) throws SQLException;
    }

    public Table {
        columns = List.copyOf(columns);
    }
}
