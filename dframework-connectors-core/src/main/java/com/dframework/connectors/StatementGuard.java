package com.dframework.connectors;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Connectors Demo's check of a statement before it's run: one statement at a time and, while read-only, only those
 * that read. It's a guard for a demo, so that a slip doesn't change anything, and not a security boundary: the
 * connection is opened read-only too, and a real connector would rely on the database's own permissions.
 */
public final class StatementGuard {

    /** What reads, while read-only: the statement's first word. */
    private static final Set<String> READS = Set.of("SELECT", "WITH", "EXPLAIN", "PRAGMA", "SHOW", "DESCRIBE", "DESC",
            "VALUES", "TABLE");

    /** Words that change data, wherever they appear outside quotes. */
    private static final Set<String> CHANGES_DATA = Set.of("INSERT", "UPDATE", "DELETE", "REPLACE", "MERGE",
            "UPSERT", "TRUNCATE", "COPY", "LOAD", "CALL", "INTO", "LOCK");

    /** Words that change structure, settings or permissions. */
    private static final Set<String> CHANGES_STRUCTURE = Set.of("CREATE", "DROP", "ALTER", "ATTACH", "DETACH",
            "RENAME", "GRANT", "REVOKE", "VACUUM", "REINDEX", "ANALYZE", "SET", "RESET", "COMMENT", "CLUSTER",
            "REFRESH", "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT", "RELEASE", "DO", "EXECUTE", "PREPARE");

    /** SQLite pragmas that only read, given a table or index name or nothing. */
    private static final Set<String> READ_PRAGMAS = Set.of("table_info", "table_xinfo", "table_list", "index_list",
            "index_info", "index_xinfo", "foreign_key_list", "database_list", "collation_list", "function_list",
            "module_list", "pragma_list", "compile_options", "integrity_check", "quick_check", "foreign_key_check",
            "user_version", "schema_version", "application_id", "page_count", "page_size", "freelist_count",
            "encoding", "data_version");

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_$]*");

    private StatementGuard() {
    }

    /** Why {@code sql} won't be run, or empty when it may be. */
    public static Optional<String> refusal(String sql, boolean allowChanges) {
        String bare;
        try {
            bare = withoutQuotesAndComments(sql);
        } catch (IllegalArgumentException e) {
            return Optional.of(e.getMessage());
        }
        String body = bare.strip();
        while (body.endsWith(";")) {
            body = body.substring(0, body.length() - 1).strip();
        }
        if (body.isEmpty()) {
            return Optional.of("Type a query first, such as SELECT * FROM books.");
        }
        if (body.contains(";")) {
            return Optional.of("One statement at a time: there's a ; in the middle. Run each statement on its own.");
        }
        if (allowChanges) {
            return Optional.empty();
        }
        Matcher words = WORD.matcher(body);
        if (!words.find()) {
            return Optional.of("That doesn't start with a SQL keyword, such as SELECT.");
        }
        String first = words.group().toUpperCase(Locale.ROOT);
        if (!READS.contains(first)) {
            return Optional.of(changes(first) + " Only statements that read (SELECT, WITH, EXPLAIN and read-only "
                    + "PRAGMA) run while read-only. Turn on Allow changes to run it.");
        }
        if (first.equals("PRAGMA")) {
            return pragma(body);
        }
        do {
            String word = words.group().toUpperCase(Locale.ROOT);
            if (isFunctionCall(body, words.end())) {
                continue;   // replace(…) and MySQL's insert(…) are functions, not statements
            }
            if (CHANGES_DATA.contains(word) || CHANGES_STRUCTURE.contains(word)) {
                return Optional.of(changes(word) + " Read-only queries can't include it. Turn on Allow changes to "
                        + "run it.");
            }
        } while (words.find());
        return Optional.empty();
    }

    private static boolean isFunctionCall(String body, int after) {
        int i = after;
        while (i < body.length() && Character.isWhitespace(body.charAt(i))) {
            i++;
        }
        return i < body.length() && body.charAt(i) == '(';
    }

    private static String changes(String word) {
        if (CHANGES_STRUCTURE.contains(word)) {
            return "Read-only: " + word + " can change the database's structure or settings, so it isn't run.";
        }
        if (CHANGES_DATA.contains(word)) {
            return "Read-only: " + word + (word.equals("INTO") ? " can write into a table or a file" : " changes data")
                    + ", so it isn't run.";
        }
        return "Read-only: " + word + " isn't a statement that only reads, so it isn't run.";
    }

    private static Optional<String> pragma(String body) {
        Matcher m = Pattern.compile("(?i)^PRAGMA\\s+(?:[A-Za-z_][A-Za-z0-9_]*\\s*\\.\\s*)?([A-Za-z_][A-Za-z0-9_]*)\\s*(.*)$",
                Pattern.DOTALL).matcher(body);
        if (!m.matches()) {
            return Optional.of("That PRAGMA isn't one Connectors Demo can read. Try PRAGMA table_info(books).");
        }
        String name = m.group(1).toLowerCase(Locale.ROOT);
        String rest = m.group(2).strip();
        if (rest.startsWith("=")) {
            return Optional.of("Read-only: PRAGMA " + name + " = … changes a setting, so it isn't run.");
        }
        if (!READ_PRAGMAS.contains(name)) {
            return Optional.of("Read-only: PRAGMA " + name + " can change a setting, so it isn't run. Pragmas that "
                    + "only read, such as table_info, index_list and database_list, are fine.");
        }
        return Optional.empty();
    }

    /**
     * The statement with each quoted string or name and each comment made blank, so that only SQL's own words and
     * punctuation are left to check.
     */
    static String withoutQuotesAndComments(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                int end = sql.indexOf('\n', i);
                i = end < 0 ? n : end;
                out.append(' ');
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int end = sql.indexOf("*/", i + 2);
                if (end < 0) {
                    throw new IllegalArgumentException("A /* comment isn't closed with */.");
                }
                i = end + 2;
                out.append(' ');
            } else if (c == '\'' || c == '"' || c == '`') {
                int j = i + 1;
                while (true) {
                    if (j >= n) {
                        throw new IllegalArgumentException("A " + c + " isn't closed: check the quotes.");
                    }
                    if (sql.charAt(j) == c) {
                        if (j + 1 < n && sql.charAt(j + 1) == c) {
                            j += 2;   // a doubled quote is one quote inside
                            continue;
                        }
                        break;
                    }
                    if (sql.charAt(j) == '\\' && c != '"' && j + 1 < n) {
                        j += 2;   // MySQL's backslash escapes
                        continue;
                    }
                    j++;
                }
                out.append(c == '\'' ? "''" : "x");
                i = j + 1;
            } else if (c == '$') {
                Matcher tag = Pattern.compile("\\$([A-Za-z_][A-Za-z0-9_]*)?\\$").matcher(sql).region(i, n);
                if (tag.lookingAt()) {
                    int end = sql.indexOf(tag.group(), tag.end());
                    if (end < 0) {
                        throw new IllegalArgumentException("A " + tag.group() + " quote isn't closed.");
                    }
                    out.append("''");
                    i = end + tag.group().length();
                } else {
                    out.append(c);
                    i++;
                }
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }
}
