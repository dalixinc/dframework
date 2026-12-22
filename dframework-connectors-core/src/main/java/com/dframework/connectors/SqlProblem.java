package com.dframework.connectors;

/** A query or a connection that didn't work, said plainly, with any password hidden. */
public final class SqlProblem extends Exception {

    private static final long serialVersionUID = 1L;

    /** What went wrong. */
    public enum Kind {
        /** The details aren't right, or the statement was refused: nothing was sent. */
        REFUSED,
        /** The server couldn't be reached, or refused the user or password. */
        CONNECT,
        /** The database ran the query and said it was wrong, or it failed. */
        QUERY,
        /** Stopped by the person. */
        STOPPED
    }

    private final Kind kind;

    public SqlProblem(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Couldn't connect: the brief's plain sentence, then what the driver said, with secrets hidden. */
    static SqlProblem connect(DbTarget target, Throwable cause, char[] password) {
        String said = firstLine(cause);
        String plain = target.kind().isServer()
                ? "Couldn't connect to " + target.describe() + ". Is the server running, and are the host, port, "
                        + "database, user and password right?"
                : "Couldn't open " + target.describe() + ".";
        return new SqlProblem(Kind.CONNECT, said.isEmpty() ? plain : plain + "\n" + target.kind().shortName()
                + " said: " + Secrets.scrub(said, password));
    }

    /** The query failed: what the database said. */
    static SqlProblem query(DbTarget target, Throwable cause, char[] password) {
        return new SqlProblem(Kind.QUERY, target.kind().shortName() + " said: "
                + Secrets.scrub(firstLine(cause), password));
    }

    private static String firstLine(Throwable t) {
        String m = t.getMessage();
        if (m == null || m.isBlank()) {
            return t.getClass().getSimpleName();
        }
        m = m.strip();
        int nl = m.indexOf('\n');
        return nl < 0 ? m : m.substring(0, nl).strip();
    }
}
