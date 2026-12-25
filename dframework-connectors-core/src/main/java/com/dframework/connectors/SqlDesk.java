package com.dframework.connectors;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dframework.core.plugin.PluginServices;

/**
 * The SQL tab's work, the same in Swing and JavaFX: it checks a statement, connects (keeping the connection while
 * the details stay the same), runs it, and records each step in the audit log, never with the password. Call
 * {@link #run} on a background thread; {@link #stop} and {@link #close} may be called from any.
 */
public final class SqlDesk implements AutoCloseable {

    private final PluginServices services;
    private SqlSession session;
    private char[] sessionPassword = new char[0];

    public SqlDesk(PluginServices services) {
        this.services = services;
    }

    /**
     * Runs {@code sql} on {@code target}, connecting first if it isn't connected with these details.
     *
     * @throws SqlProblem saying why it was refused, couldn't connect, failed or was stopped
     */
    public QueryResult run(DbTarget target, char[] password, boolean allowChanges, String sql) throws SqlProblem {
        return run(target, password, allowChanges, sql, List.of());
    }

    /**
     * The same, with a value for each {@code ?} in {@code sql}, sent to the database as values. The audit log shows
     * the statement with the values in their places, as {@link ConnectorsReport#withValues} writes it.
     */
    public QueryResult run(DbTarget target, char[] password, boolean allowChanges, String sql, List<String> values)
            throws SqlProblem {
        char[] pw = password == null ? new char[0] : password;
        String oneLine = ConnectorsReport.oneLine(ConnectorsReport.withValues(sql, values));
        Optional<String> refused = StatementGuard.refusal(sql, allowChanges);
        if (refused.isPresent()) {
            audit(ConnectorsDemoInfo.QUERY_ACTION, query(target, allowChanges, Secrets.scrub(oneLine, pw), "refused",
                    0, -1, refused.get()));
            throw new SqlProblem(SqlProblem.Kind.REFUSED, refused.get());
        }
        SqlSession s = sessionFor(target, pw, allowChanges);
        try {
            QueryResult r = s.run(sql, values);
            audit(ConnectorsDemoInfo.QUERY_ACTION, query(target, allowChanges, s.scrub(oneLine), "ok",
                    r.durationMs(), r.updateCount() >= 0 ? r.updateCount() : r.rows().size(), null));
            return r;
        } catch (SqlProblem p) {
            String outcome = p.kind() == SqlProblem.Kind.STOPPED ? "stopped" : "failed";
            audit(ConnectorsDemoInfo.QUERY_ACTION, query(target, allowChanges, s.scrub(oneLine), outcome, 0, -1,
                    p.getMessage()));
            if (p.kind() == SqlProblem.Kind.STOPPED) {
                disconnect();   // a stopped statement can leave the connection unusable; the next run reconnects
            }
            throw p;
        }
    }

    private synchronized SqlSession sessionFor(DbTarget target, char[] password, boolean allowChanges)
            throws SqlProblem {
        if (session != null && session.target().equals(target) && session.allowsChanges() == allowChanges
                && Arrays.equals(sessionPassword, password)) {
            return session;
        }
        disconnect();
        long start = System.nanoTime();
        Map<String, Object> d = new LinkedHashMap<>(target.details());
        d.put("read-only", !allowChanges);
        d.put("command", target.jdbcUrl());
        try {
            session = SqlSession.open(target, password, allowChanges);
            sessionPassword = password.clone();
            d.put("outcome", "connected");
            d.put("durationMs", (System.nanoTime() - start) / 1_000_000);
            audit(ConnectorsDemoInfo.CONNECT_ACTION, d);
            return session;
        } catch (SqlProblem p) {
            d.put("outcome", p.kind() == SqlProblem.Kind.REFUSED ? "refused" : "failed");
            d.put("durationMs", (System.nanoTime() - start) / 1_000_000);
            d.put("reason", p.getMessage());
            audit(ConnectorsDemoInfo.CONNECT_ACTION, d);
            throw p;
        }
    }

    private static Map<String, Object> query(DbTarget target, boolean allowChanges, String sql, String outcome,
            long ms, long rows, String reason) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("command", sql);
        d.put("database", target.describe());
        d.put("read-only", !allowChanges);
        d.put("outcome", outcome);
        d.put("refused", outcome.equals("refused"));
        if (rows >= 0) {
            d.put("rows", rows);
        }
        d.put("durationMs", ms);
        if (reason != null) {
            d.put("reason", reason);
        }
        return d;
    }

    private void audit(String action, Map<String, ?> details) {
        services.audit(action, details);
    }

    /** What it's connected to, such as "PostgreSQL at localhost:5432", if it is. */
    public synchronized Optional<String> connectedTo() {
        return session == null ? Optional.empty() : Optional.of(session.target().describe());
    }

    /** Asks the database to stop the statement that's running. */
    public void stop() {
        SqlSession s;
        synchronized (this) {
            s = session;
        }
        if (s != null) {
            s.stop();
        }
    }

    /** Closes the connection, if there is one, and forgets the password. */
    public synchronized void disconnect() {
        if (session != null) {
            session.close();
            session = null;
        }
        Arrays.fill(sessionPassword, '\0');
        sessionPassword = new char[0];
    }

    @Override
    public void close() {
        stop();
        disconnect();
    }
}
