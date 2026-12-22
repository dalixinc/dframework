package com.dframework.connectors;

import java.util.List;

/**
 * What a query gave: its columns and rows as text, or how many rows it changed.
 *
 * @param limitReached whether there were more rows than {@link SqlSession#ROW_LIMIT}, which weren't read
 * @param updateCount  rows changed, for a statement that changes data; -1 for one that gave rows
 */
public record QueryResult(List<String> columns, List<List<String>> rows, boolean limitReached, long updateCount,
        long durationMs) {

    public QueryResult {
        columns = List.copyOf(columns);
        rows = rows.stream().map(List::copyOf).toList();
    }

    /** "21 rows, in 4 ms", "500 rows shown, the first 500; there are more", "3 rows changed, in 2 ms". */
    public String summary() {
        if (updateCount >= 0) {
            return updateCount + (updateCount == 1 ? " row" : " rows") + " changed, in " + durationMs + " ms.";
        }
        if (limitReached) {
            return "The first " + rows.size() + " rows, in " + durationMs + " ms. There are more: only the first "
                    + SqlSession.ROW_LIMIT + " are shown. Add a WHERE or a LIMIT to see others.";
        }
        return rows.size() + (rows.size() == 1 ? " row" : " rows") + ", in " + durationMs + " ms.";
    }
}
