package com.dframework.connectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The SQLite sample database, in a temporary folder, never the real ~/.dframework. */
class SampleDatabaseTest {

    @TempDir
    Path temp;

    private QueryResult query(Path db, String sql) throws SqlProblem {
        try (SqlSession s = SqlSession.open(DbTarget.sqlite(db), new char[0], false)) {
            return s.run(sql);
        }
    }

    @Test
    void isMadeOnFirstUseWithTheBookshop() throws Exception {
        Path db = temp.resolve("a").resolve("sample.db");
        assertThat(db).doesNotExist();
        QueryResult books = query(db, "SELECT COUNT(*) FROM books");
        assertThat(db).isRegularFile();
        assertThat(books.rows()).containsExactly(List.of(String.valueOf(Bookshop.BOOKS.size())));
        assertThat(query(db, "SELECT COUNT(*) FROM authors").rows().get(0).get(0)).isEqualTo("10");
        assertThat(SampleDatabase.ensure(db)).as("made once").isFalse();
    }

    @Test
    void everyExampleRunsAndGivesRows() throws Exception {
        Path db = temp.resolve("sample.db");
        for (SampleDatabase.Example e : SampleDatabase.EXAMPLES) {
            QueryResult r = query(db, e.sql());
            assertThat(r.rows()).as(e.name()).isNotEmpty();
            assertThat(StatementGuard.refusal(e.sql(), false)).as(e.name()).isEmpty();
        }
    }

    @Test
    void examplesGiveTheExpectedAnswers() throws Exception {
        Path db = temp.resolve("sample.db");
        QueryResult perAuthor = query(db, SampleDatabase.EXAMPLES.get(1).sql());
        assertThat(perAuthor.columns()).containsExactly("author", "books", "first", "last");
        assertThat(perAuthor.rows().get(0)).containsExactly("Charles Dickens", "3", "1843", "1861");
        QueryResult best = query(db, SampleDatabase.EXAMPLES.get(2).sql());
        assertThat(best.rows().get(0)).containsExactly("A Christmas Carol", "Charles Dickens", "83");
        assertThat(query(db, SampleDatabase.EXAMPLES.get(3).sql()).rows()).extracting(r -> r.get(0))
                .containsExactly("The Brothers Karamazov", "The Invisible Man");
    }

    @Test
    void resetMakesItAgainAfterChanges() throws Exception {
        Path db = temp.resolve("sample.db");
        try (SqlSession s = SqlSession.open(DbTarget.sqlite(db), new char[0], true)) {
            assertThat(s.run("DELETE FROM books WHERE stock = 0").updateCount()).isEqualTo(2);
        }
        assertThat(query(db, "SELECT COUNT(*) FROM books").rows().get(0).get(0)).isEqualTo("19");
        SampleDatabase.reset(db);
        assertThat(query(db, "SELECT COUNT(*) FROM books").rows().get(0).get(0)).isEqualTo("21");
        assertThat(Files.list(temp)).extracting(p -> p.getFileName().toString()).containsExactly("sample.db");
    }

    @Test
    void readOnlyIsTheDatabasesOwnRuleTooNotOnlyTheGuards() throws Exception {
        Path db = temp.resolve("sample.db");
        SampleDatabase.ensure(db);
        // The guard is passed by, as if it had a gap: SQLite itself still refuses, as the file is open read-only.
        try (var c = java.sql.DriverManager.getConnection(DbTarget.sqlite(db).jdbcUrl(),
                DbTarget.sqlite(db).properties(new char[0], true)); var st = c.createStatement()) {
            assertThatThrownBy(() -> st.executeUpdate("DELETE FROM books")).hasMessageContaining("readonly");
        }
    }

    @Test
    void limitsRowsAndSaysSo() throws Exception {
        Path db = temp.resolve("sample.db");
        QueryResult r = query(db, "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 600) "
                + "SELECT i FROM n");
        assertThat(r.rows()).hasSize(SqlSession.ROW_LIMIT);
        assertThat(r.limitReached()).isTrue();
        assertThat(r.summary()).startsWith("The first 500 rows").contains("There are more");
    }
}
