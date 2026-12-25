package com.dframework.connectors;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * One open connection to a database, read-only unless asked otherwise, and the queries run on it. The password is
 * held only while the session is open, and cleared when it closes. Use it from one background thread; {@link #stop}
 * may be called from any.
 */
public final class SqlSession implements AutoCloseable {

    /** Rows shown at most; a query with more says so. */
    public static final int ROW_LIMIT = 500;

    /** Seconds a query may run before the database is asked to stop it. */
    public static final int QUERY_SECONDS = 60;

    private final DbTarget target;
    private final boolean allowChanges;
    private final char[] password;
    private final Connection connection;
    private volatile Statement running;
    private volatile boolean stopped;

    private SqlSession(DbTarget target, boolean allowChanges, char[] password, Connection connection) {
        this.target = target;
        this.allowChanges = allowChanges;
        this.password = password;
        this.connection = connection;
    }

    /**
     * Connects. For SQLite, the sample database is made first if it isn't there. The password is copied, and the
     * copy cleared when the session closes.
     *
     * @throws SqlProblem with the plain reason if the details are wrong or nothing answered
     */
    public static SqlSession open(DbTarget target, char[] password, boolean allowChanges) throws SqlProblem {
        String problem = target.problem();
        if (problem != null) {
            throw new SqlProblem(SqlProblem.Kind.REFUSED, problem);
        }
        char[] kept = password == null ? new char[0] : password.clone();
        try {
            if (!target.kind().isServer()) {
                SampleDatabase.ensure(target.sqliteFile());
            }
            Connection c = DriverManager.getConnection(target.jdbcUrl(), target.properties(kept, !allowChanges));
            try {
                if (!allowChanges && target.kind() != DatabaseKind.SQLITE) {
                    c.setReadOnly(true);   // SQLite's is fixed when it opens
                }
            } catch (SQLException e) {
                c.close();
                throw e;
            }
            return new SqlSession(target, allowChanges, kept, c);
        } catch (SQLException | IOException | RuntimeException e) {
            SqlProblem p = SqlProblem.connect(target, e, kept);
            Arrays.fill(kept, '\0');
            throw p;
        }
    }

    public DbTarget target() {
        return target;
    }

    public boolean allowsChanges() {
        return allowChanges;
    }

    /** Why {@code sql} won't be run here, or empty. */
    public Optional<String> refusal(String sql) {
        return StatementGuard.refusal(sql, allowChanges);
    }

    /**
     * Runs one statement. Rows are read as text, {@link #ROW_LIMIT} at most.
     *
     * @throws SqlProblem if it's refused, fails or is stopped
     */
    public QueryResult run(String sql) throws SqlProblem {
        return run(sql, List.of());
    }

    /**
     * Runs one statement with a value for each {@code ?} in it, in order. The values are sent to the database as
     * values, never written into the statement, so nothing typed into them can change what it does.
     *
     * @throws SqlProblem if it's refused, fails or is stopped
     */
    public QueryResult run(String sql, List<String> values) throws SqlProblem {
        Optional<String> refused = refusal(sql);
        if (refused.isPresent()) {
            throw new SqlProblem(SqlProblem.Kind.REFUSED, refused.get());
        }
        stopped = false;
        long start = System.nanoTime();
        try (Statement s = values.isEmpty() ? connection.createStatement() : prepare(sql, values)) {
            running = s;
            s.setMaxRows(ROW_LIMIT + 1);
            s.setQueryTimeout(QUERY_SECONDS);
            boolean hasRows = s instanceof PreparedStatement p ? p.execute() : s.execute(sql);
            if (!hasRows) {
                long changed = s.getUpdateCount();
                return new QueryResult(List.of(), List.of(), false, Math.max(changed, 0), millis(start));
            }
            try (ResultSet r = s.getResultSet()) {
                ResultSetMetaData meta = r.getMetaData();
                int n = meta.getColumnCount();
                List<String> columns = new ArrayList<>(n);
                for (int i = 1; i <= n; i++) {
                    columns.add(meta.getColumnLabel(i));
                }
                List<List<String>> rows = new ArrayList<>();
                boolean more = false;
                while (r.next()) {
                    if (rows.size() == ROW_LIMIT) {
                        more = true;
                        break;
                    }
                    List<String> row = new ArrayList<>(n);
                    for (int i = 1; i <= n; i++) {
                        String v = r.getString(i);
                        row.add(v == null ? "NULL" : v);
                    }
                    rows.add(row);
                }
                return new QueryResult(columns, rows, more, -1, millis(start));
            }
        } catch (SQLException | RuntimeException e) {
            if (stopped) {
                throw new SqlProblem(SqlProblem.Kind.STOPPED, "Stopped before it finished.");
            }
            throw SqlProblem.query(target, e, password);
        } finally {
            running = null;
        }
    }

    private PreparedStatement prepare(String sql, List<String> values) throws SQLException {
        PreparedStatement p = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < values.size(); i++) {
                p.setString(i + 1, values.get(i));
            }
            return p;
        } catch (SQLException | RuntimeException e) {
            p.close();
            throw e;
        }
    }

    /** Asks the database to stop the query that's running, if one is. */
    public void stop() {
        Statement s = running;
        if (s != null) {
            stopped = true;
            try {
                s.cancel();
            } catch (SQLException | RuntimeException e) {
                // It may have finished already; closing the session stops it anyway.
            }
        }
    }

    /** Hides the password in {@code text}, for anything shown about this session. */
    public String scrub(String text) {
        return Secrets.scrub(text, password);
    }

    @Override
    public void close() {
        stop();
        try {
            connection.close();
        } catch (SQLException e) {
            // closed as far as it can be
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static long millis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
