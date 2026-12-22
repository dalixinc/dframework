package com.dframework.connectors;

/** The databases Connectors Demo can query. */
public enum DatabaseKind {

    SQLITE("SQLite (sample database)", "SQLite", 0),
    POSTGRESQL("PostgreSQL", "PostgreSQL", 5432),
    MYSQL("MySQL", "MySQL", 3306);

    private final String label;
    private final String shortName;
    private final int defaultPort;

    DatabaseKind(String label, String shortName, int defaultPort) {
        this.label = label;
        this.shortName = shortName;
        this.defaultPort = defaultPort;
    }

    /** As the choice shows it, such as "SQLite (sample database)". */
    public String label() {
        return label;
    }

    /** As sentences say it, such as "PostgreSQL". */
    public String shortName() {
        return shortName;
    }

    /** Its usual port; 0 for SQLite, which is a file. */
    public int defaultPort() {
        return defaultPort;
    }

    /** Whether it's a server, with a host, port, database, user and password. */
    public boolean isServer() {
        return this != SQLITE;
    }

    @Override
    public String toString() {
        return label;
    }
}
