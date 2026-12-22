package com.dframework.connectors;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Which database to query, without its password, which is never part of it. The password is passed to the driver
 * on its own, never in the JDBC URL, so the URL can be shown and recorded as it is.
 *
 * @param sqliteFile for SQLite, the database file; ignored for a server
 */
public record DbTarget(DatabaseKind kind, String host, int port, String database, String user, Path sqliteFile) {

    /** Seconds to wait for a server to answer before saying it didn't. */
    public static final int CONNECT_SECONDS = 5;

    /** The sample SQLite database at {@code file}. */
    public static DbTarget sqlite(Path file) {
        return new DbTarget(DatabaseKind.SQLITE, "", 0, "", "", file);
    }

    /** A server. */
    public static DbTarget server(DatabaseKind kind, String host, int port, String database, String user) {
        return new DbTarget(kind, host.strip(), port, database.strip(), user.strip(), null);
    }

    /** What's wrong with the server's details, in a sentence, or null when they'll do. */
    public String problem() {
        if (!kind.isServer()) {
            return null;
        }
        if (host.isEmpty()) {
            return "Type the server's host, such as localhost.";
        }
        if (!host.matches("[A-Za-z0-9.\\-:\\[\\]]+")) {
            return "The host should be a name or an address, such as localhost or 192.168.1.20.";
        }
        if (port < 1 || port > 65535) {
            return "The port should be a number from 1 to 65535. " + kind.shortName() + " usually uses "
                    + kind.defaultPort() + ".";
        }
        if (database.isEmpty()) {
            return "Type the database's name.";
        }
        if (!database.matches("[A-Za-z0-9_\\-$.]+")) {
            return "The database's name may have letters, digits, and _ - $ or . only.";
        }
        if (user.isEmpty()) {
            return "Type the user name.";
        }
        return null;
    }

    /** The JDBC URL: never with the password in it. */
    public String jdbcUrl() {
        return switch (kind) {
            case SQLITE -> "jdbc:sqlite:" + sqliteFile.toAbsolutePath();
            case POSTGRESQL -> "jdbc:postgresql://" + hostPort() + "/" + database;
            case MYSQL -> "jdbc:mysql://" + hostPort() + "/" + database;
        };
    }

    /** "PostgreSQL at localhost:5432", or "the SQLite sample database". */
    public String describe() {
        return kind.isServer() ? kind.shortName() + " at " + hostPort() : "the SQLite sample database";
    }

    private String hostPort() {
        return (host.contains(":") && !host.startsWith("[") ? "[" + host + "]" : host) + ":" + port;
    }

    /**
     * What the driver is given besides the URL. The password goes only here. Read-only is asked for at the
     * driver's own level too, so the database itself refuses changes.
     */
    public Properties properties(char[] password, boolean readOnly) {
        Properties p = new Properties();
        switch (kind) {
            case SQLITE -> p.setProperty("open_mode", readOnly ? "1" : "6");   // SQLITE_OPEN_READONLY, or READWRITE|CREATE
            case POSTGRESQL -> {
                p.setProperty("user", user);
                p.setProperty("password", new String(password));
                p.setProperty("connectTimeout", String.valueOf(CONNECT_SECONDS));
                p.setProperty("loginTimeout", String.valueOf(CONNECT_SECONDS));
                p.setProperty("ApplicationName", ConnectorsDemoInfo.NAME);
                if (readOnly) {
                    p.setProperty("readOnly", "true");
                    p.setProperty("readOnlyMode", "always");   // read-only with auto-commit too
                }
            }
            case MYSQL -> {
                p.setProperty("user", user);
                p.setProperty("password", new String(password));
                p.setProperty("connectTimeout", String.valueOf(CONNECT_SECONDS * 1000));
                p.setProperty("allowPublicKeyRetrieval", "false");
            }
        }
        return p;
    }

    /** What's shown and recorded of it: everything but the password. */
    public Map<String, Object> details() {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("database kind", kind.shortName());
        if (kind.isServer()) {
            d.put("host", host);
            d.put("port", port);
            d.put("database", database);
            d.put("user", user);
        } else {
            d.put("file", sqliteFile.toAbsolutePath().toString());
        }
        return d;
    }
}
