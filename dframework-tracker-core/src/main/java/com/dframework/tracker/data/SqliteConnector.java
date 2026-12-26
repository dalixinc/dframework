package com.dframework.tracker.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/** Tracker Three's data in one SQLite file, with no server. */
public final class SqliteConnector implements TrackerConnector {

    /** Dates are kept as text that sorts in time order, such as "2026-12-26 09:30:00". */
    static final DateTimeFormatter STORED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Dialect DIALECT = new Dialect() {
        @Override
        public String name() {
            return "SQLite";
        }

        @Override
        public String schemaResource() {
            return "sqlite-schema.sql";
        }

        @Override
        public void setDateTime(PreparedStatement statement, int index, LocalDateTime value) throws SQLException {
            statement.setString(index, value == null ? null : STORED.format(value));
        }

        @Override
        public LocalDateTime getDateTime(ResultSet row, String column) throws SQLException {
            String value = row.getString(column);
            return value == null || value.isBlank() ? null : LocalDateTime.parse(value, STORED);
        }

        @Override
        public void setDate(PreparedStatement statement, int index, LocalDate value) throws SQLException {
            statement.setString(index, value == null ? null : value.toString());
        }

        @Override
        public LocalDate getDate(ResultSet row, String column) throws SQLException {
            String value = row.getString(column);
            return value == null || value.isBlank() ? null : LocalDate.parse(value);
        }

        @Override
        public void setTime(PreparedStatement statement, int index, LocalTime value) throws SQLException {
            statement.setString(index, value == null ? null : value.withNano(0).toString());
        }

        @Override
        public LocalTime getTime(ResultSet row, String column) throws SQLException {
            String value = row.getString(column);
            return value == null || value.isBlank() ? null : LocalTime.parse(value);
        }
    };

    private final Path file;

    public SqliteConnector(Path file) {
        this.file = Objects.requireNonNull(file).toAbsolutePath();
    }

    public Path file() {
        return file;
    }

    @Override
    public Connection connect() throws SQLException {
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            throw new SQLException("Can't make the folder for " + file + ": " + e.getMessage(), e);
        }
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    @Override
    public Dialect dialect() {
        return DIALECT;
    }

    @Override
    public String describe() {
        return file.getFileName().toString();
    }

    @Override
    public boolean isNew() throws SQLException {
        if (!Files.exists(file)) {
            return true;
        }
        try (Connection connection = connect();
             ResultSet tables = connection.getMetaData().getTables(null, null, "Reference", null)) {
            return !tables.next();
        }
    }
}
