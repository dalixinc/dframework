package com.dframework.connectors;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * What Connectors Demo's Under the hood says, the same in Swing and JavaFX: the connection a query uses, and the
 * request the REST tab sends, with the password and secret headers hidden.
 */
public final class ConnectorsReport {

    public static final String SQL_CAPTION = "This is the statement that runs when you press Run:";
    /** The REST API tab's Clear request: what it clears and what it keeps. */
    public static final String CLEAR_REQUEST_TIP = "Clear the request's headers and body. The method, the address and "
            + "the response stay as they are.";

    /** The REST API tab's Clear response. */
    public static final String CLEAR_RESPONSE_TIP = "Clear the response. The request stays as it is.";

    /** The REST API tab's Clear all. */
    public static final String CLEAR_ALL_TIP = "Clear the request's headers and body, and the response. The method "
            + "and the address stay as they are.";

    public static final String REST_CAPTION = "This is the request that's sent when you press Send:";

    private ConnectorsReport() {
    }

    /** A statement on one line, for the command line and the history. */
    /**
     * {@code sql} with each {@code ?} outside quotes replaced by its value as a quoted SQL literal, for showing what
     * ran. It's only for people to read: the values themselves are sent to the database separately.
     */
    public static String withValues(String sql, List<String> values) {
        if (values.isEmpty()) {
            return sql;
        }
        StringBuilder out = new StringBuilder();
        int next = 0;
        char quote = 0;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
                out.append(c);
            } else if (c == '\'' || c == '"') {
                quote = c;
                out.append(c);
            } else if (c == '?' && next < values.size()) {
                out.append('\'').append(values.get(next++).replace("'", "''")).append('\'');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static String oneLine(String sql) {
        return sql.strip().replaceAll("\\s+", " ");
    }

    /**
     * How the query connects: the JDBC URL and each property the driver is given, the password hidden, then
     * whether it's read-only.
     */
    public static String connection(DbTarget target, boolean passwordTyped, boolean allowChanges) {
        StringBuilder b = new StringBuilder();
        String problem = target.problem();
        b.append("Driver: ").append(target.kind().shortName()).append(" JDBC driver, through java.sql.DriverManager\n");
        b.append("URL:    ").append(problem == null ? target.jdbcUrl() : "(" + problem + ")").append('\n');
        Properties p = target.properties(passwordTyped ? new char[] {'x'} : new char[0], !allowChanges);
        Map<String, String> sorted = new TreeMap<>();
        p.stringPropertyNames().forEach(k -> sorted.put(k, p.getProperty(k)));
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            String value = e.getKey().equals("password")
                    ? (passwordTyped ? Secrets.HIDDEN + "   (given to the driver on its own, never in the URL)" : "(none typed)")
                    : e.getValue();
            b.append("        ").append(e.getKey()).append(" = ").append(value).append('\n');
        }
        b.append(allowChanges
                ? "Changes: allowed, for this session only. Every statement runs as typed, one at a time."
                : "Read-only: " + (target.kind().isServer() ? "Connection.setReadOnly(true)" : "the file is opened "
                        + "read-only") + ", and each statement is checked before it runs (SELECT, WITH, EXPLAIN and "
                        + "read-only PRAGMA).");
        b.append("\nRows:   ").append(SqlSession.ROW_LIMIT).append(" at most; ")
                .append(target.kind().isServer() ? DbTarget.CONNECT_SECONDS + " seconds to connect" : "a local file")
                .append(", ").append(SqlSession.QUERY_SECONDS).append(" seconds for a query.");
        return b.toString();
    }
}
