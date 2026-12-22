package com.dframework.connectors;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StatementGuardTest {

    private static String refused(String sql) {
        return StatementGuard.refusal(sql, false).orElse("");
    }

    @Test
    void letsReadsThrough() {
        for (String sql : new String[] {
            "SELECT * FROM books",
            "  select title from books;  ",
            "WITH t AS (SELECT 1 AS x) SELECT x FROM t",
            "EXPLAIN SELECT * FROM books",
            "PRAGMA table_info(books)",
            "SELECT replace(title, 'The ', '') FROM books",
            "SELECT 'DROP TABLE books; DELETE' AS words",
            "SELECT \"update\" FROM t -- DELETE FROM books\n",
            "SELECT 1 /* INSERT INTO x */",
            "SHOW TABLES",
        }) {
            assertThat(StatementGuard.refusal(sql, false)).as(sql).isEmpty();
        }
    }

    @Test
    void refusesWhatChangesDataOrStructureAndSaysWhy() {
        assertThat(refused("INSERT INTO books VALUES (1)")).startsWith("Read-only: INSERT changes data")
                .contains("Allow changes");
        assertThat(refused("update books set price = 0")).startsWith("Read-only: UPDATE changes data");
        assertThat(refused("DELETE FROM books")).startsWith("Read-only: DELETE changes data");
        assertThat(refused("DROP TABLE books")).startsWith("Read-only: DROP can change the database's structure");
        assertThat(refused("ALTER TABLE books ADD x INT")).contains("ALTER");
        assertThat(refused("CREATE TABLE x (a INT)")).contains("CREATE");
        assertThat(refused("ATTACH DATABASE 'x.db' AS x")).contains("ATTACH");
        assertThat(refused("WITH gone AS (DELETE FROM books RETURNING *) SELECT * FROM gone")).contains("DELETE");
        assertThat(refused("SELECT * INTO copy FROM books")).contains("INTO can write");
        assertThat(refused("EXPLAIN ANALYZE DELETE FROM books")).contains("Read-only");
        assertThat(refused("PRAGMA journal_mode = WAL")).contains("changes a setting");
        assertThat(refused("PRAGMA writable_schema")).contains("can change a setting");
    }

    @Test
    void takesOneStatementAtATimeEvenWithChangesAllowed() {
        assertThat(refused("SELECT 1; DROP TABLE books")).startsWith("One statement at a time");
        assertThat(StatementGuard.refusal("DELETE FROM a; DELETE FROM b", true)).hasValueSatisfying(r ->
                assertThat(r).startsWith("One statement at a time"));
        assertThat(StatementGuard.refusal("DELETE FROM books WHERE id = 1;", true)).isEmpty();
    }

    @Test
    void saysWhatsWrongWithAnEmptyOrUnclosedStatement() {
        assertThat(refused("  ")).startsWith("Type a query first");
        assertThat(refused("-- only a comment")).startsWith("Type a query first");
        assertThat(refused("SELECT 'unclosed")).contains("isn't closed");
        assertThat(refused("SELECT 1 /* unclosed")).contains("isn't closed");
    }
}
